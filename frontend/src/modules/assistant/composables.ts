import { ref, computed, onMounted, onUnmounted, nextTick, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/common/stores/user'
import { API_SUCCESS_CODE } from '@/common/utils/request'
import { campusLabel, categoryLabel, loadCategoryDictionary } from '@/common/dictionary'
import { parseSseFrames } from './utils/sse'

/** 知识库文档条目 */
export interface DocumentItem { id: number; title: string; fileType?: string; status?: string; visibility?: 'PUBLIC' | 'PRIVATE' }
/** 文档上传可见范围 */
export type UploadVisibility = 'PUBLIC' | 'PRIVATE'
/** 会话列表条目（存 localStorage） */
export interface SessionMeta { id: string; title: string; updatedAt: string }
/** 多轮对话中 AI 记住的预约条件（槽位） */
export interface SlotsView { campus?: string; category?: string; date?: string; startTime?: string; endTime?: string; serviceId?: number; keyword?: string }
/** 待用户确认的动作：BOOK 预约 / CANCEL 取消 */
export interface PendingView { action: 'BOOK' | 'CANCEL'; draftId?: string; orderId?: number; summary?: string; needAudit?: boolean }
/** 动作执行回执 */
export interface ActionView { status?: string; statusText?: string; message?: string; orderId?: number }
/** 引用来源（后端 citations 事件） */
export interface CitationRef {
  documentId?: number
  documentTitle?: string
  chunkId?: string
  chunkIndex?: number
  snippet?: string
  score?: number
}
/** 一条对话消息 */
export interface ChatMsg { id?: number; role: 'user' | 'assistant'; content: string; confirm?: PendingView; action?: ActionView; citations?: CitationRef[] }

const BASE = '/api/v1/kb'
/** 看门狗阈值：略大于后端 LLM 流式超时（90s），给正常长回答留足余量 */
const SSE_WATCHDOG_MS = 120_000

/**
 * AI 助手页的全部逻辑.
 * <p>
 * 原集中在 QaPortal.vue（401 行）内，页面既管布局又管 SSE、会话持久化与文档管理，
 * 难以定位问题.这里按职责收敛为单一 composable，页面只负责组装组件.
 */
export function useQaPortal(chatOnly = false) {
  const userStore = useUserStore()
  const isAdmin = computed(() => ['admin', 'super_admin'].includes(userStore.userInfo?.role || ''))

  const query = ref('')
  const messages = ref<ChatMsg[]>([])
  const streaming = ref(false)

  // ===== 多轮上下文 =====
  const slots = ref<SlotsView>({})
  const pending = ref<PendingView | null>(null)
  const pendingIndex = ref<number | null>(null)

  // ===== 会话列表（以服务端 conversation 表为唯一数据源；localStorage 仅记住当前会话 ID） =====
  const sessions = ref<SessionMeta[]>([])
  const currentSessionId = ref('')

  // ===== 知识库文档（仅管理员） =====
  const documents = ref<DocumentItem[]>([])
  const documentsVisible = ref(false)
  const uploading = ref(false)
  /** 新上传文档的可见范围：校园知识默认公开，只有明确选择私有时才限制为 owner */
  const uploadVisibility = ref<UploadVisibility>('PUBLIC')

  // ===== 聊天区自动滚动 =====
  const chatBodyRef = ref<HTMLElement | null>(null)
  // 用户上滑查看历史时暂停自动跟随，回到底部后恢复
  const stickToBottom = ref(true)
  let scrollFrame = 0

  // ===== SSE 流式问答 =====
  /** 保存引用是为了在组件卸载 / 超时 / 出错时能主动关闭，否则切路由后连接仍在跑 */
  let streamAbort: AbortController | null = null
  let streamWatchdog = 0

  const uid = computed(() => String(userStore.userInfo?.id ?? 'anon'))

  const slotChips = computed(() => {
    const s = slots.value
    const chips: Array<{ key: string; text: string }> = []
    if (s.campus) chips.push({ key: 'campus', text: campusLabel(s.campus) })
    if (s.category) chips.push({ key: 'category', text: categoryLabel(s.category) })
    if (s.date) chips.push({ key: 'date', text: s.date })
    if (s.startTime && s.endTime) chips.push({ key: 'time', text: `${s.startTime}-${s.endTime}` })
    else if (s.startTime) chips.push({ key: 'time', text: `${s.startTime} 起` })
    if (s.keyword) chips.push({ key: 'keyword', text: s.keyword })
    return chips
  })

  const lastAssistantMsgId = computed(() => {
    for (let i = messages.value.length - 1; i >= 0; i--) {
      if (messages.value[i].role === 'assistant') return messages.value[i].id ?? null
    }
    return null
  })
  const canFeedback = computed(() => !streaming.value && lastAssistantMsgId.value != null)

  // ==================== 滚动 ====================

  function doScrollToBottom() {
    const el = chatBodyRef.value
    if (el) el.scrollTop = el.scrollHeight
  }
  /** 立即滚到底部（发消息 / 切换会话 / 流结束时用） */
  function scrollToBottom() {
    stickToBottom.value = true
    if (scrollFrame) {
      cancelAnimationFrame(scrollFrame)
      scrollFrame = 0
    }
    void nextTick(doScrollToBottom)
  }
  /** 高频增量时按帧合并滚动，同一帧最多滚一次 */
  function scheduleScroll() {
    if (!stickToBottom.value || scrollFrame) return
    scrollFrame = requestAnimationFrame(() => {
      scrollFrame = 0
      doScrollToBottom()
    })
  }
  function onBodyScroll() {
    const el = chatBodyRef.value
    if (!el) return
    // 距底 60px 内视为"贴着底部"
    stickToBottom.value = el.scrollHeight - el.scrollTop - el.clientHeight < 60
  }

  // ==================== 请求与会话持久化 ====================

  function authHeaders(): Record<string, string> {
    return { Authorization: `Bearer ${userStore.token}` }
  }

  async function fetchRaw(path: string, init?: RequestInit) {
    // headers 必须合并而不是被 init 覆盖：此前 `...init` 在 headers 之后展开，
    // 调用方传的 { 'Content-Type': ... } 会整体顶掉 authHeaders()，请求不带
    // Authorization，网关返回 401——点赞/点踩 100% 失败.
    const resp = await fetch(`${BASE}${path}`, {
      ...init,
      headers: { ...authHeaders(), ...(init?.headers ?? {}) }
    })
    const result = await resp.json()
    if (result.code === API_SUCCESS_CODE) return result.data
    throw new Error(result.message || '请求失败')
  }

  /** 仅持久化"上次打开的会话 ID"这类 UI 偏好；会话列表本身存服务端，清库/换设备后不会残留 */
  function currentKey() { return `campusbrain:kb_current:${uid.value}` }
  /** 旧版本把会话元数据存在 localStorage（campusbrain:kb_sessions:<uid>），
   *  数据库清空后侧边栏仍显示死链；进入页面时一次性清除 */
  function legacySessionsKey() { return `campusbrain:kb_sessions:${uid.value}` }
  function uuid() {
    return crypto.randomUUID ? crypto.randomUUID() : `s-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
  }

  /** 从服务端拉取会话摘要列表（标题=首条提问，按最后活跃时间倒序） */
  async function refreshSessions() {
    try {
      const rows = await fetchRaw('/qa/conversations') as Array<{ sessionId?: string; title?: string; updatedAt?: string }>
      const serverIds = new Set((rows || []).map(r => r.sessionId))
      // 本次运行期内新建、首条消息尚未落库的当前会话予以保留，避免侧边栏闪烁丢失；
      // 清库场景进入页面时内存为空，不会有乐观项可保留
      const optimistic = currentSessionId.value && !serverIds.has(currentSessionId.value)
        ? sessions.value.filter(s => s.id === currentSessionId.value)
        : []
      sessions.value = [
        ...optimistic,
        ...(rows || []).map(r => ({ id: r.sessionId || '', title: r.title || '未命名对话', updatedAt: r.updatedAt || '' }))
      ]
    } catch (e) { console.error('获取会话列表失败', e) }
  }

  /** 提问瞬间乐观插入列表（服务端列表要到消息落库后才能看到），不做本地持久化 */
  function registerActive(title: string) {
    const found = sessions.value.find(s => s.id === currentSessionId.value)
    if (!found) {
      sessions.value = [{ id: currentSessionId.value, title: title.slice(0, 30), updatedAt: new Date().toISOString() }, ...sessions.value]
    }
  }
  /** 流式进行中仅更新内存展示；最终标题/时间以服务端刷新结果为准 */
  function touchSessionTitle(title: string) {
    const found = sessions.value.find(s => s.id === currentSessionId.value)
    if (found) {
      found.title = found.title || title.slice(0, 30)
      found.updatedAt = new Date().toISOString()
    }
  }
  function formatSessionDate(value: string) {
    if (!value) return ''
    // 后端 Jackson 输出 "yyyy-MM-dd HH:mm:ss"，补 T 后各浏览器均可稳定解析
    const date = new Date(value.includes('T') ? value : value.replace(' ', 'T'))
    if (Number.isNaN(date.getTime())) return '刚刚'
    const now = new Date()
    return date.toDateString() === now.toDateString()
      ? date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
      : date.toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' })
  }
  function sessionLabel(s: SessionMeta) {
    return `${s.title || '未命名对话'} · ${formatSessionDate(s.updatedAt)}`
  }

  /** 服务端已无该会话（清库/换设备/过期）：移除选中态、刷新列表并提示 */
  async function handleMissingSession(id: string) {
    if (currentSessionId.value === id) {
      currentSessionId.value = ''
      localStorage.setItem(currentKey(), '')
    }
    messages.value = []
    ElMessage.info('该会话历史已不存在')
    await refreshSessions()
  }

  async function loadHistory(id: string) {
    messages.value = []
    if (!id) return
    try {
      const rows = await fetchRaw(`/qa/conversation/${id}`) as Array<{ id?: number; role?: string; content?: string }>
      // 归属隔离下他人/已删除会话也返回空：本地列表项是死链，必须自愈而不是留白屏
      if (!rows || rows.length === 0) {
        await handleMissingSession(id)
        return
      }
      for (const row of rows) {
        if (row.role === 'user' || row.role === 'assistant') {
          messages.value.push({ id: row.id, role: row.role, content: row.content || '' })
        }
      }
    } catch (e) { console.error('加载会话历史失败', e) }
    scrollToBottom()
  }

  function onSwitchSession(id: string) {
    if (streaming.value || id === '__empty__') return
    currentSessionId.value = id
    localStorage.setItem(currentKey(), id)
    clearContext()
    loadHistory(id)
  }
  function startNewSession() {
    if (streaming.value) return
    currentSessionId.value = ''
    messages.value = []
    query.value = ''
    localStorage.setItem(currentKey(), '')
    clearContext()
  }
  /** 仅清本地上下文展示，不请求后端（切换/新建会话时后端会以新 sessionId 重新开始） */
  function clearContext() { slots.value = {}; pending.value = null; pendingIndex.value = null }
  async function resetContext() {
    clearContext()
    if (!currentSessionId.value) return
    try {
      await fetchRaw(`/qa/session/${currentSessionId.value}/reset`, { method: 'POST' })
      ElMessage.success('已清空本次对话记住的预约条件')
    } catch (e) { console.error('清空会话上下文失败', e) }
  }

  /** 软删除历史会话：服务端标记 deleted_at，本地同步移除列表与选中态 */
  async function deleteSession(id: string) {
    if (!id || streaming.value) return
    await fetchRaw(`/qa/session/${encodeURIComponent(id)}`, { method: 'DELETE' })
    sessions.value = sessions.value.filter(s => s.id !== id)
    if (currentSessionId.value === id) {
      currentSessionId.value = ''
      messages.value = []
      query.value = ''
      localStorage.setItem(currentKey(), '')
      clearContext()
    }
    ElMessage.success('已删除该对话')
  }

  async function recordFeedback(type: 'like' | 'dislike') {
    const id = lastAssistantMsgId.value
    if (id == null) return
    try {
      await fetchRaw('/qa/feedback', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sessionId: currentSessionId.value, messageId: id, feedback: type })
      })
      ElMessage.success(type === 'like' ? '感谢你的点赞' : '已记录反馈')
    } catch (e) {
      ElMessage.error((e as Error).message || '反馈提交失败，请重试')
    }
  }

  // ==================== 流式问答 ====================

  /** 结束流式：关连接、清看门狗、复位状态.正常结束 / 出错 / 超时 / 卸载共用一条收尾路径 */
  function stopStream(aiMsg?: ChatMsg, title?: string, hint?: string) {
    if (streamWatchdog) { clearTimeout(streamWatchdog); streamWatchdog = 0 }
    streamAbort?.abort(); streamAbort = null
    streaming.value = false
    // 只有正常收尾才刷新会话标题：异常或超时时答案不完整，
    // 让会话停留在旧标题反而更利于用户回看
    if (title) {
      touchSessionTitle(title)
      // 以后端聚合结果为准校正标题/时间（乐观插入的标题可能被截断）
      void refreshSessions()
    }
    if (aiMsg) {
      if (hint) aiMsg.content += (aiMsg.content ? '\n\n' : '') + hint
      else if (!aiMsg.content) aiMsg.content = '（连接已中断，请重试）'
    }
    scrollToBottom()
  }

  /** 用户主动点击「停止生成」：保留已生成内容或标记已停止，避免留下空白气泡壳 */
  function stopUserStream() {
    if (!streaming.value) return
    const lastAi = [...messages.value].reverse().find(m => m.role === 'assistant')
    if (lastAi) {
      if (!lastAi.content || !lastAi.content.trim()) {
        lastAi.content = '（已停止生成）'
      } else if (!lastAi.content.includes('（已停止生成）')) {
        lastAi.content += '\n\n*（已停止生成）*'
      }
    }
    stopStream()
  }

  function askQuestion() {
    const q = query.value.trim()
    if (!q || streaming.value) return
    if (!currentSessionId.value) currentSessionId.value = uuid()
    localStorage.setItem(currentKey(), currentSessionId.value)
    registerActive(q)
    streaming.value = true
    // 新一轮提问即作废上一张确认卡片（后端也会丢弃过期草稿）
    pendingIndex.value = null
    messages.value.push({ role: 'user', content: q })
    // 必须用 reactive 包裹：ref 数组 push 进去的若是普通对象，Vue 的响应式代理只在
    // "读取元素"时才套一层，直接改这个原始对象不会触发依赖——逐个 token 的追加就不会
    // 重渲染，表现是转圈半天后整段答案突然蹦出来（常被误报为"流式卡死"）.
    const aiMsg: ChatMsg = reactive({ role: 'assistant', content: '' })
    messages.value.push(aiMsg)
    query.value = ''
    scrollToBottom()

    // token 走 Authorization 头而非 URL query：query 会被 nginx access_log、
    // 浏览器历史与链路追踪完整记录，令牌明文落盘后可直接冒充任意用户.
    // （EventSource 无法设置请求头，故改用 fetch + ReadableStream 自行解析 SSE）
    const params = new URLSearchParams({
      query: q,
      sessionId: currentSessionId.value,
      requestId: uuid(),
    })
    const controller = new AbortController()
    streamAbort = controller
    // 看门狗：服务端既不返回也不关闭连接时（LLM 挂起、网关丢连接），
    // streaming 会永远为 true，输入框被永久锁死，只能刷新页面.
    streamWatchdog = window.setTimeout(() => {
      ElMessage.warning('响应超时，已中断本次生成，请重试')
      stopStream(aiMsg, q, '（响应超时（120 秒无数据），已中断，请重试）')
    }, SSE_WATCHDOG_MS)

    void (async () => {
      let resp: Response
      try {
        resp = await fetch(`${BASE}/qa/ask/stream?${params.toString()}`, {
          method: 'GET',
          headers: authHeaders(),
          signal: controller.signal,
        })
      } catch (err) {
        // 连接失败（含主动 abort）：abort 是收尾路径的一部分，不再提示
        if ((err as Error)?.name !== 'AbortError') {
          if (!aiMsg.content) aiMsg.content = '连接失败，请确认后端服务已启动。'
          stopStream(aiMsg, q)
        }
        return
      }
      if (!resp.ok || !resp.body) {
        // 401 未登录 / 429 限流 / 503 并发已满：网关会返回 JSON 错误体
        let detail = ''
        try {
          const body = (await resp.json()) as { message?: string }
          if (body?.message) detail = body.message
        } catch { /* 非 JSON 错误体时用通用文案 */ }
        aiMsg.content += (aiMsg.content ? '\n\n' : '')
          + `（${detail || (resp.status === 401 ? '登录已过期，请重新登录' : '请求失败，请稍后再试')}）`
        stopStream(aiMsg, q)
        return
      }

      const reader = resp.body.getReader()
      const decoder = new TextDecoder('utf-8')
      let buffer = ''
      try {
        for (;;) {
          const { value, done } = await reader.read()
          if (done) break
          buffer += decoder.decode(value, { stream: true })
          // 缓冲区里可能有半帧：只消费到最后一个空行，其余留待下次
          const lastBreak = buffer.lastIndexOf('\n\n')
          if (lastBreak === -1) continue
          const chunkText = buffer.slice(0, lastBreak)
          buffer = buffer.slice(lastBreak + 2)
          for (const frame of parseSseFrames(chunkText)) {
            if (handleSseFrame(frame.event, frame.data, aiMsg, q)) return
          }
        }
      } catch (err) {
        if ((err as Error)?.name !== 'AbortError') {
          if (!aiMsg.content) aiMsg.content = '连接中断，请重试。'
          stopStream(aiMsg, q)
        }
        return
      }
      // 服务端未发 [DONE] 就断开：按中断收尾，不让输入框卡在 loading
      if (streaming.value) stopStream(aiMsg, q)
    })()
  }

  /** 处理单个 SSE 分帧；返回 true 表示本轮已收尾，读取循环应停止 */
  function handleSseFrame(event: string, data: string, aiMsg: ChatMsg, q: string): boolean {
    if (event === 'messageId') {
      const id = Number(data)
      if (id) aiMsg.id = id
      return false
    }
    // 槽位更新：展示 AI 当前记住的预约条件
    if (event === 'slots') {
      try { slots.value = JSON.parse(data) as SlotsView } catch { /* 忽略解析失败 */ }
      return false
    }
    // 待确认动作：渲染确认卡片
    if (event === 'confirm') {
      try {
        pending.value = JSON.parse(data) as PendingView
        aiMsg.confirm = pending.value
        pendingIndex.value = messages.value.length - 1
        scheduleScroll()
      } catch { /* 忽略解析失败 */ }
      return false
    }
    // 引用来源：存到消息上供 ChatMessage 渲染，不能落到默认分支追加到正文
    if (event === 'citations') {
      try {
        const parsed = JSON.parse(data) as CitationRef[]
        aiMsg.citations = Array.isArray(parsed) ? parsed : []
      } catch { /* 忽略解析失败 */ }
      return false
    }
    // 动作回执：确认/取消执行完成，收起卡片
    if (event === 'action') {
      try { aiMsg.action = JSON.parse(data) as ActionView } catch { /* 忽略解析失败 */ }
      pending.value = null
      pendingIndex.value = null
      slots.value = {}
      return false
    }
    // 服务端业务终态错误（HTTP 200 的 SSE 流内 error 事件）：按终态收尾，
    // 不重发本轮请求（EventSource 时代会自动重连把同一轮问答原样重跑）
    if (event === 'error') {
      let msg = '服务处理本次问答时出错，请稍后再试'
      try {
        const payload = JSON.parse(data) as { message?: string }
        if (payload?.message) msg = payload.message
      } catch { /* 非 JSON 错误体时使用通用文案 */ }
      aiMsg.content += (aiMsg.content ? '\n\n' : '') + `（${msg}）`
      stopStream(aiMsg, q)
      return true
    }
    // 默认 message 事件：答案 token 与终止信号
    if (event === 'message' && data === '[DONE]') {
      if (!aiMsg.content) aiMsg.content = '（本次未生成内容，请换个问法试试）'
      stopStream(aiMsg, q)
      return true
    }
    if (event === 'message' && data.startsWith('[ERROR]')) {
      aiMsg.content += `\n\n${data.replace('[ERROR] ', '')}`
      stopStream(aiMsg, q)
      return true
    }
    // 只把默认 message 事件当正文；未知命名事件（协议扩展/心跳）必须忽略，
    // 否则 citations 等结构化事件的 JSON 会被拼进回答
    if (event === 'message') {
      aiMsg.content += data
      scheduleScroll()
    }
    return false
  }

  /** 点确认卡片按钮 = 以对应话术发起新一轮提问，让后端走确定性确认分支 */
  function reply(text: string) {
    if (streaming.value) return
    query.value = text
    askQuestion()
  }

  // ==================== 知识库文档（管理员） ====================

  async function refreshDocuments() {
    try { documents.value = await fetchRaw('/documents?page=0&size=100') }
    catch (e) { console.error('获取文档失败', e) }
  }
  async function deleteDocument(doc: DocumentItem) {
    try {
      await fetchRaw(`/documents/${doc.id}`, { method: 'DELETE' })
      ElMessage.success('已删除')
      await refreshDocuments()
    } catch (e) { ElMessage.error((e as Error).message || '删除失败') }
  }
  function statusType(status?: string): 'success' | 'warning' | 'danger' | 'info' {
    const map: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
      READY: 'success', UPLOADED: 'info', PARSING: 'warning', CHUNKING: 'warning', EMBEDDING: 'warning', FAILED: 'danger'
    }
    return map[status || ''] || 'info'
  }
  function statusLabel(status?: string): string {
    const map: Record<string, string> = {
      READY: '就绪', UPLOADED: '已上传', PARSING: '解析中', CHUNKING: '分块中', EMBEDDING: '向量化中', FAILED: '失败'
    }
    return map[status || ''] || status || '未知'
  }
  /** 由 KnowledgeStrip 选中文件后调用；隐藏的 file input 由该组件自己持有 */
  async function uploadFile(file: File) {
    uploading.value = true
    try {
      const formData = new FormData()
      formData.append('file', file)
      formData.append('visibility', uploadVisibility.value)
      const resp = await fetch(`${BASE}/documents/upload`, {
        method: 'POST', headers: authHeaders(), body: formData
      })
      const result = await resp.json()
      if (result.code === API_SUCCESS_CODE) {
        ElMessage.success('上传成功')
        setTimeout(refreshDocuments, 800)
      } else {
        ElMessage.error(result.message || '上传失败')
      }
    } catch { ElMessage.error('上传失败，请重试') }
    finally { uploading.value = false }
  }

  // ==================== 生命周期 ====================

  onMounted(async () => {
    // 分类中文名以后端字典为准（全局只拉一次，失败用兜底）
    void loadCategoryDictionary()
    if (isAdmin.value && !chatOnly) refreshDocuments()
    // 旧版本地会话列表是死链来源，清库后也不消失：进入页面一次性清除
    localStorage.removeItem(legacySessionsKey())
    // 会话列表以服务端为准，再决定恢复哪个上次打开的会话
    await refreshSessions()
    const saved = localStorage.getItem(currentKey())
    currentSessionId.value = saved && sessions.value.some(s => s.id === saved) ? saved : ''
    localStorage.setItem(currentKey(), currentSessionId.value)
    if (currentSessionId.value) await loadHistory(currentSessionId.value)
  })
  onUnmounted(() => {
    if (scrollFrame) cancelAnimationFrame(scrollFrame)
    // 关闭仍在进行的 SSE：否则后端会为已离开的用户继续生成完整回答（白耗 token），
    // 且连接一直挂着占用服务端线程与浏览器连接数
    stopStream()
  })

  return {
    // 状态
    isAdmin, query, messages, streaming,
    slots, pending, pendingIndex, slotChips,
    sessions, currentSessionId,
    documents, documentsVisible, uploading, uploadVisibility,
    chatBodyRef, canFeedback,
    // 会话
    onSwitchSession, startNewSession, sessionLabel, formatSessionDate, resetContext, deleteSession,
    // 问答
    askQuestion, reply, onBodyScroll, recordFeedback, stopStream, stopUserStream,
    // 文档
    refreshDocuments, deleteDocument, statusType, statusLabel, uploadFile
  }
}
