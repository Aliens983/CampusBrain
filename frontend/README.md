# 前端 — CampusBrain 统一前端

面向 **校园预约（CAS）+ 知识库 AI 助手（KB）** 的统一单页应用。Vue 3 `<script setup>` + TypeScript + Vite + Element Plus + Pinia。主题参考杭州师范大学 2026 新版官网，采用 **师大蓝 `#075AA6` + 深蓝 `#064A88` + 金色点缀 `#EEBB7C`** 的学术门户视觉。

## 技术栈
Vue 3.4 · TypeScript 5.6 · Vite 5 · Element Plus 2.8 · Pinia（+ persistedstate）· Vue Router 4 · SCSS（sass-embedded）· Tailwind CSS 3.4 · ECharts · dayjs · Axios

> `package.json` 另声明了 `vue-i18n`，但当前代码未实际使用（无 `useI18n` 引用），属预留依赖。

## 路由 / 页面（对应 `src/router/index.ts` + 各模块 router）

**用户端**（布局 `src/layout/UserLayoutShell.vue`，需登录）

| 路径 | 页面 | 说明 |
|---|---|---|
| `/dashboard` | 工作台 | 两栏：标题 + **首页轮播图**（鼠标按住左右拖动切图）/ 今日安排 + 预约入口；按校区展示 |
| `/services` | 服务中心 | **校区切换** + 分类筛选（空闲教室/咨询/设备/活动），服务卡片（封面图） |
| `/service/:id` | 服务详情 | 按服务类型进入不同预约表单：咨询选人+时段 / 教室选房+时段 / 设备选数量+借用窗口 / 活动申请 |
| `/bookings` | 我的预约 | 预约列表（校区标签 + 资源×数量明细 + 状态） |
| `/bookings/:id` | 预约详情 | 单条详情 / 取消；咨询类提供「联系咨询老师」在线留言 |
| `/chat` | 咨询消息 | 企业微信风双栏，支持全部 / 未读分组筛选与搜索、未读徽标；也可从选咨询师卡片/预约详情发起 |
| `/chat/:id` | 咨询沟通 | 单条会话，气泡消息，~3s 轮询接收新消息 |
| `/assistant` | AI 助手 | 浅色蓝白双栏 AI 对话（QaPortal + SessionSidebar 左栏会话列表，支持右键「打开对话 / 删除对话」二次确认软删除 + ChatComposer 输入框/停止生成 + ChatMessage 与预约确认卡）；引用来源卡片在刷新/重进历史会话后仍保留；文档管理统一在管理端 `/admin/documents` |
| `/profile` | 个人中心 | 资料展示、**更改邮箱**（原邮箱 + 新邮箱双验证码）、**修改密码**（旧密码校验）、邮件通知偏好 |

**教师端**（布局 `src/layout/TeacherLayoutShell.vue`，需教师角色，`/teacher/*`，登录即咨询师本人）

| 路径 | 页面 | 说明 |
|---|---|---|
| `/teacher/review` | 待我审核 | 学生申请我名下咨询档期列表，通过/拒绝（拒绝填原因） |
| `/teacher/consultations` | 我的咨询 | 名下档期被约情况，按状态筛选 |
| `/teacher/messages` | 咨询消息 | 会话列表（未读徽标）；待我审核/我的咨询每行可「回复」学生 |
| `/teacher/messages/:id` | 咨询沟通 | 单条会话，气泡消息，~3s 轮询接收 |
| `/teacher/assistant` | AI 助手 | 复用 AI 对话页（可检索全员公开 + 仅教师 + 本人私有文档） |
| `/teacher/documents` | 我的文档 | 仅教师角色可访问（`meta.teacherOnly` 守卫，管理员误入跳 `/admin/documents` 且导航不显示该项）；教师上传私有文档（固定 PRIVATE），查看本人记录、下载与删除；上传成功自动清筛选回第 1 页，取消清空待传列表，部分失败保留失败项 |
| `/teacher/profile` | 个人中心 | 复用用户个人中心 |

**管理端**（布局 `src/layout/AdminLayoutShell.vue`，需管理员，`/admin/*`）

| 路径 | 页面 | 说明 |
|---|---|---|
| `/admin` | 管理概览 | 驾驶舱：平台用户数、服务模块数等指标卡片 |
| `/admin/services` | 服务治理 | 服务上下架、编辑 / 新增、封面上传 |
| `/admin/bookings` | 预约审核 | 逐条通过 / 拒绝（拒绝必填原因），按校区查看 |
| `/admin/users` | 用户与权限 | 用户搜索、角色管理、编辑用户资料（含登录邮箱代改，超管不可改） |
| `/admin/system` | 系统设置 | **轮播图管理**（上传/删除/拖拽排序，≤6 张）、**通知策略** |
| `/admin/tools` | 工具箱 | 天气查询、二维码生成 |
| `/admin/documents` | 文档管理 | 知识库文档独立管理页：上传可选全员公开(PUBLIC)/仅学生(STUDENT)/仅教师(TEACHER)，支持可见范围筛选、分页、下载与删除 |
| `/admin/assistant` | AI 助手 | 复用 KB QaPortal（仅对话；文档管理统一在 `/admin/documents`） |

**公共**：`/login` 登录（图形验证码）、`/register` 邮箱注册、404。

## 目录结构（活跃代码）
```
frontend/
├── src/
│   ├── router/index.ts        # 根路由：/ /login /register /404 + userRoutes + adminRoutes + teacherRoutes
│   ├── modules/
│   │   ├── user/              # 用户端：router + views/{dashboard,services,bookings,profile}
│   │   ├── admin/             # 管理端：router（视图在 src/views/admin/*）
│   │   ├── teacher/           # 教师端：router + views/{Review,Consultations} + composables
│   │   ├── chat/              # 咨询消息：ConversationList（企业微信风双栏外壳，接管 /chat 与 /chat/:id）+ ChatThread（右侧内嵌聊天面板，两角色共用）
│   │   └── assistant/views/QaPortal.vue   # AI 助手（/assistant、/admin/assistant 与 /teacher/assistant 共用）
│   ├── views/
│   │   ├── auth/              # LoginPage.vue / RegisterPage.vue（旧版 Login.vue、Register.vue 已于 2026-09-12 删除）
│   │   ├── errors/NotFound.vue
│   │   └── admin/             # 管理概览/服务治理/预约审核/用户权限/系统设置/工具箱
│   ├── layout/                # UserLayoutShell / AdminLayoutShell / TeacherLayoutShell / index
│   ├── common/                # 唯一数据/类型层：types、dictionary、campus、consultChat、serviceIcon、stores/user、utils/{request,auth,date,asset}、directives/spotlight
│   ├── components/            # 通用组件：RouteLoading、CampusStory（校园风光实景拼图）
│   ├── mock/                  # 前端 mock 数据
│   └── assets/styles/         # global.css（Tailwind 指令 + 主题变量）+ variables.scss（自动注入）
├── vite.config.ts
└── package.json
```
> **目录收敛（2026-09-12）**：原 `src/types/`（类型定义）与 `src/utils/auth.ts`（角色/用户归一化）已并入 `common/`，
> 两套重复实现消除，`normalizeRole` / `normalizeUserInfo` 只保留一份实现。
> `src/views/` 下的早期遗留页面（`bookings/ services/ dashboard/ profile/ consultation/ rooms/ equipment/`）
> 及旧 `auth/Login.vue`、`Register.vue` 已全部删除。
> 现在仍在路由中使用的 `src/views` 只有 `auth/*Page.vue`、`errors/*`、`admin/*`。

## 快速开始

### 环境
Node.js ≥ 18、npm ≥ 9。开发时后端需按 `backend/README.md` 起好 gateway/cas/kb 与基础设施。

```bash
npm install
npm run dev          # http://localhost:3000（vite 自动打开）
```

### 构建 / 检查
```bash
npm run build        # 生产构建（产物 dist/）
npm run type-check   # vue-tsc --noEmit
npm test             # vitest run（单元测试）
npm run lint         # eslint . --fix
```

## 代理（vite.config.ts）
所有请求统一打到网关 `localhost:8888`：

| 路径 | 目标 | 说明 |
|---|---|---|
| `/api/v1/kb` | `http://localhost:8888` | KB 路径已带 `/v1`，直接透传 |
| `/api` | `http://localhost:8888` | CAS 路径补 `/v1` 前缀后转发（rewrite `/api` → `/api/v1`） |
| `/uploads` | `http://localhost:18080` | 图片等上传静态资源直接走 CAS 文件服务，与生产 Nginx 一致 |

网关按 `/api/v1/kb/**` → kb-service、其余 → cas-service 路由。上传静态资源统一使用 `/uploads/**`，开发环境由 Vite 直接代理到 CAS；生产由 `frontend/nginx.conf` 直接代理到 CAS 文件服务，不经过 API 网关。

## 登录与账号
- 统一走 CAS 认证（`/api/v1/auth/login`，图形验证码）；token 由 Pinia persistedstate 持久化到 localStorage，路由守卫按角色决定首页/管理端准入。
- 初始种子账号（Flyway V2）：管理员 `admin@campus.com`、普通用户 `user@campus.com`，密码均 `123456`。

## 关键说明
- **主题**：师大蓝 `#075AA6` / 深蓝 `#064A88` / 金色点缀 `#EEBB7C` 收敛在 `src/assets/styles/global.css` 的 `:root` 变量与 `variables.scss`（作为 vite scss `additionalData` 自动注入），改一处全局生效；页面视觉与杭州师范大学 2026 新版官网对齐（深蓝门户页头、满幅校园摄影首屏、宋体标题与直角卡片）。
- **AI 助手可用性**：依赖后端配置 LLM Key（KB `OPENAI_API_KEY`/`EMBEDDING_API_KEY`，见 `backend/README.md`）；未配置时登录 / 预约等主流程不受影响，仅问答不可用。
- **AI 对话持久化与多轮上下文**：/assistant 的问答按会话写入 KB `conversation` 表；会话列表以服务端 `GET /qa/conversations` 为唯一数据源，localStorage 只记住当前会话 ID（旧版本地会话索引会清理），进入页面从 `GET /qa/conversation/{sessionId}` 载入历史，支持切换历史会话 / 新建 / 重置。KB 支持多轮上下文：规则槽位抽取 + 上下文改写（追问补全、槽位继承），拼装提示词时携带最近 8 条历史（`kb.qa.history-limit=8`）；AI 预约采用「草稿 → 用户确认」两段式，确认卡片/动作回执展示在前端，未确认不会真正下单。另：CAS 侧旧的那套孤儿 Qwen `/api/v1/ai/chat` 及其 `ai_chat_history` 表（cas-thirdparty CallTheModel*/AiChatHistory* 链）已于 2026-09-07 整体下线删除——KB `conversation` 表现是唯一的 AI 聊天存储，勿再混淆两套。
- **上传**：封面上传走 `/admin/files`（后端本地 `uploads/`，按子目录存放）；轮播图管理在 `/admin/system` 独立上传并落 `carousel` 目录。
- **服务分类字典**：业务分类（教师咨询/设备借用/教室空间/活动报名）来自后端 `service_category` 表（`GET /app/service-categories`），服务卡片与筛选（业务类别/校区）文案均为库驱动（`categoryName`/校区），新增服务下拉与提交 `categoryId` 同源；已移除前端硬编码的“服务范围=校园统一预约中心 / 使用说明 / 当前可申请”等占位文案，代之以真实服务描述、校区与状态。
