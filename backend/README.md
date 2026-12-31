# 后端 — CampusBrain 微服务

统一后端仓库，聚合 **gateway（网关）**、**cas-service（校园预约）**、**kb-service（知识库问答）** 三个可运行服务 + **common-auth** 共享认证库。Maven 多模块，单仓 `mvn` 构建；既可本地 IDE / `java -jar` 开发调试，也可 Docker Compose 全栈部署。

## 一、架构与端口

```
frontend(统一前端) → gateway :8888  ← 唯一入口，统一 JWT 鉴权
                       ├─ /api/v1/**       → cas-service :18080（自身 context-path=/api/v1）
                       └─ /api/v1/kb/**    → kb-service  :8081（自身 context-path=/api/v1/kb，网关不剥前缀）
                    Nacos :8848/9848   注册中心 + 配置中心（cas-service.yaml 热更新）
                    Sentinel           限流（Nacos 动态规则 cas-sentinel-flow-rules）
```

| 模块 | 说明 | 端口 |
|---|---|---|
| `common-auth` | 共享认证：JWT 工具 + 内网签名（时间戳防重放） | — |
| `gateway` | Spring Cloud Gateway：JWT 验签、路由、身份头透传 | 8888 |
| `cas-service` | 校园预约系统（DDD 多模块，Maven 子模块见下） | 18080 |
| `kb-service` | 知识库问答 / RAG 平台 | 8081 |

> 端口均为本地宿主；业务容器内部端口见 `docker-compose.business.yml`（gateway 容器内为 :80，宿主映射 8888；cas/kb 与本地一致），中间件端口见 `docker-compose.yml`。

### cas-service 内部模块（Maven 结构）
```
cas-dependencies         依赖 BOM（版本统一管理）
cas-framework            框架聚合：cas-common + 各 spring-boot-starter-*（web/security/mybatis/redis/test…）
cas-module-system-api    零实现契约 artifact：用户信息/通知设置跨模块接口
cas-module-infra-api     零实现契约 artifact：文件/邮件跨模块接口
cas-module-infra         文件上传(本地/OSS/删除)、二维码、邮件（实现 infra-api 契约）
cas-module-system        用户/注册登录/验证码/角色/通知策略（实现 system-api 契约）
cas-module-appointment   预约核心：服务目录、咨询/教室/设备/活动、审核、轮播图（编译期仅依赖两个契约 artifact）
cas-thirdparty           天气、阿里云短信/OSS（旧 Qwen AI 对话已下线删除）
cas-server               启动入口(application.yml/@MapperScan)，含 Flyway 迁移脚本
```

## 二、依赖中间件

**开发模式**（宿主运行，`docker-compose.yml` 只起中间件，不启业务容器）：

| 组件 | 地址 | 归属 / 说明 |
|---|---|---|
| Nacos | localhost:8848 / 9848 | 注册中心 + 配置中心（compose `nacos`） |
| MySQL | localhost:13306 | CAS，库 `cas_db`（compose `cas-mysql`，127.0.0.1:13306） |
| Redis | localhost:16379 | CAS（compose `cas-redis`，127.0.0.1:16379） |
| MySQL | localhost:3307 | KB，库 `knowledge_base`（compose `kb-mysql`） |
| Redis | localhost:6380 | KB（compose `kb-redis`） |
| Elasticsearch | localhost:9200 | KB 关键词检索（`kb-es`） |
| Elasticvue | localhost:8085 | ES 可视化控制台（`elasticvue`），已预置 `CampusBrain ES` 集群 |
| Qdrant | localhost:6334 / 6333 | KB 向量检索（`kb-qdrant`）；6333 自带 Dashboard |
| RabbitMQ | localhost:5672 | 事件总线，admin/admin123（`kb-rabbitmq`） |

> KB 上传文档存本地磁盘（`FILE_STORAGE_PATH`，容器部署为命名卷 `kb-file-data:/file`），项目不部署 MinIO。

## 三、环境变量（backend/.env）

> 密钥全部环境变量化并 gitignore；从 `.env.example` 复制 `.env` 填写。下列为**必填 / 常用**项。

| 变量 | 用途 | 默认 |
|---|---|---|
| `MYSQL_ROOT_PASSWORD` | CAS 数据库（root）密码，**必填** | 无 |
| `JWT_SECRET` / `INTERNAL_SIGN_SECRET` | JWT / 内网签名密钥，生产必改 | 内置示例 |
| `KB_MYSQL_ROOT_PASSWORD` | KB MySQL 密码 | root123 |
| `RABBITMQ_PASSWORD` | RabbitMQ | admin123 |
| `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` | SMTP 发信（可选） | smtp.163.com / 465 |
| `WEATHER_API_ID` / `WEATHER_API_KEY` | 天气 API（可选） | — |
| `DEEPSEEK_API_KEY` | 预留：CAS 侧旧 Qwen `/ai/chat` 已下线（2026-09-07），当前无消费方 | — |
| `OPENAI_API_KEY` | KB Chat（DeepSeek 兼容接口） | — |
| `EMBEDDING_API_KEY` | KB Embedding（硅基流动 Qwen3-Embedding-0.6B） | — |
| `ALIYUN_OSS_ACCESS_KEY_ID` / `_SECRET` | 阿里云 OSS（可选） | — |

## 四、本地启动

### 1. 起中间件（Nacos + CAS / KB 中间件，不含业务服务容器）
```bash
cd backend
cp .env.example .env      # 填 MYSQL_ROOT_PASSWORD 等
bash scripts/install-ik.sh  # 新机器首次先安装 IK 8.12.0 中文分词插件到 docker/es-plugins/ik（幂等，不入 git）
docker compose up -d      # nacos + cas-mysql/redis + kb-mysql/redis/es/qdrant/rabbitmq
```
> **IK 必须先装再启动 `kb-es`**：`kb-es` 挂载 `./docker/es-plugins/ik`，不运行 `install-ik.sh` 时 Docker 会挂入空目录导致 ES 无 IK 插件、IK 索引创建失败。只想起某一组中间件可指定服务名：`docker compose up -d cas-mysql cas-redis` 或 `docker compose up -d kb-mysql kb-redis kb-es kb-qdrant kb-rabbitmq`（业务服务需要 Nacos，通常一并启动 `docker compose up -d` 即可）。库 `cas_db` 无需手工建表，**Flyway 会在 CAS 首次启动时自动建表并灌种子**。

### 2. 起三个服务（推荐一键脚本）
```bash
./scripts/run-local.sh gateway    # 先起网关，:8888
./scripts/run-local.sh cas        # :18080  —— 自动执行 Flyway（V1~V3：全量基线表结构与种子 + 初始账号 + 教师账号回填）
./scripts/run-local.sh kb         # :8081
```
脚本行为：加载 `.env` → `mvn -DskipTests -pl <模块> -am package` → `java -jar`；`--fast` 跳过打包。

等价手动命令：
```bash
mvn clean package -DskipTests
java -jar cas-service/cas-server/target/cas-server-1.0.0.jar   # CAS
java -jar kb-service/target/kb-service-1.0.0.jar                # KB
java -jar gateway/target/gateway-1.0.0.jar                      # 网关
```

### 3. 种子账号（V2）
`admin@campus.com / 123456`（管理员） · `user@campus.com / 123456`（普通用户）。

### 4. 冒烟验证
```bash
# Nacos 服务列表应含 gateway / cas-service / kb-service
curl "http://localhost:8848/nacos/v1/ns/service/list?pageNo=1&pageSize=10"
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8888/api/v1/captcha   # →200（图形验证码）
curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8888/api/v1/kb/health # →200（KB）
```

## 五、数据库与 Flyway 约定

- CAS 迁移位于 `cas-service/cas-server/src/main/resources/db/migration/`：`V1__init_schema.sql`（**全量基线**：全部表结构——含 `service_category` 分类字典与 4 类种子、`consult_chat_*` 咨询沟通两表、`services.end_date`、item 生成列唯一索引 `uk_item_active_general`、`user.email` 唯一索引——+ 两校区服务/咨询师/教室/设备/轮播图种子）、`V2__seed_initial_users.sql`（初始账号 admin@/user@campus.com，密码 123456）、`V3__seed_teacher_users.sql`（教师账号 + 咨询师 user_id 回填）。
- **迁移约定（开发期）**：项目尚未上线、数据库均为测试库无存量数据，因此表结构变更**直接改 `V1__init_schema.sql` 建表语句，不写 ALTER 增量脚本**；改完执行 `scripts/reset-dev-env.sh` 清空开发环境（MySQL DROP/CREATE、Redis FLUSHALL、Qdrant collection、ES kb_* 索引），重启服务后 Flyway 重放 V1~V3，等同全新机器。KB 同理：只有 `V1__init_document_and_conversation.sql` 一个全量基线文件（文档 `document` 建表即含 `visibility` 四档列与 `idx_document_visibility` 索引、`owner_id` + 分块/会话含 `conversation.user_id` + `index_delete_failure` 对账表），无增量 ALTER 脚本，改表直接改 V1。将来上线、存在不可丢弃的存量数据后，再恢复「Vn 只追加、不改写历史文件（Flyway checksum）」规范。
- **新机器 / 清库重建**：首次启动 CAS/KB 自动执行全部迁移，零手工 SQL；Qdrant collection、ES 索引由应用启动时自动创建（ES `kb_documents` 采用 IK mapping，须先 `bash scripts/install-ik.sh` 安装 IK；旧 `standard` 索引不会自动改 analyzer，需重建索引或清库重传）。容器不挂载 initdb 初始化脚本（避免与 Flyway 双源漂移）。

## 六、核心能力（对应当前代码）

### CAS 预约
- **按校区分流**：仓前(cq)/下沙(xs) 各自服务目录（`services.campus`），咨询师（`consultant`）、教室（`room`）、设备（`equipment`）挂各自校区服务，用户端按校区隔离。
- **服务分类字典**：`service_category` 表固定 4 类（教师咨询/设备借用/教室空间/活动报名），`services.category_id` 代码级外键（不建 DB FK），读写时后端按 id 回填编码与中文名；只读接口 `GET /app/service-categories` 供前端下拉/展示，新增服务必须指定存在的 `categoryId`，分类不可在管理端增删改。
- **咨询时段预约**：咨询师在 `time_slot` 维护可约日期时段；选人 + 时段占位，同人同时段冲突被拒，审核/取消释放。
- **咨询沟通（学生⇄教师）**：仅「教师咨询」场景开放 1:1 在线留言，一条会话 = 一位学生 + 一位教师（`consult_chat_conversation` 唯一对）；学生可从选咨询师卡片/我的咨询预约发起，教师在待我审核/我的咨询里回复，或走消息中心；消息按 `afterId` 增量轮询拉取 + 未读/已读管理。REST 见 `ConsultChatAppController`（`/app/chat/consult/**`，参与者鉴权，代码级外键）。
- **教室时段预约**：`room` 一间教室 + `slot_date/start_time/end_time` 唯一，重复窗口拒绝。
- **设备窗口借用**：`equipment.total_stock/available_stock` + 时段窗口 + 数量，库存原子扣减，到点自动归还。
- **活动容量**：`capacity`（-1 不限）+ `booked_count` 原子扣减，超额拒绝。
- **预约状态机**：`manage_status` 0待审/1通过/2拒绝/3取消/4完成；`BookingAutoCompleteTask`（`@EnableScheduling`，60s 轮询）把已过窗口的预约自动置为完成。
- **通知**：`notification_policy`（全局）+ `user.email_notify`（用户偏好）双开关，审核结果邮件按开关发送。
- **轮播图**：`carousel` 表 + 管理端上传/删除（同步删除物理文件）/拖拽排序，数量上限配置项 `carousel.max-count`（默认 6）+ 用户端列表。
- **僵尸单管理员兜底**：管理端可强制取消/完结任意待审核/已通过预约（`PATCH /admin/bookings/{id}/cancel|complete`），原子释放名额与咨询时段。
- **账号**：图形验证码登录、邮箱验证码注册、忘记密码、改密（旧密码校验）、`@RequireRole` 四级 RBAC（普通用户/教师/管理员/超管；教师审「自己名下咨询档期」）。

### KB 知识库
- 文档上传（PDF/Excel/Markdown/TXT，仅管理员）→ 解析 → 分块（sliding_window 512/50）→ Embedding（硅基流动 Qwen3-Embedding-0.6B，1024 维）
- 检索：罗马数字查询归一化（`II类`↔`Ⅱ类`↔`二类`）→ ES IK 关键词（`match` + `content.verbatim` 短语加权，top20）+ Qdrant 向量（阈值 0.45，top20）→ RRF（候选池 30）→ 硅基流动 `bge-reranker-v2-m3` 精排取 top10（超时 5s/异常/key 缺失降级回 RRF）→ 相邻块（±1）上下文扩展 → DeepSeek（`deepseek-chat`）生成（Resilience4j 熔断）。**有召回资料时不因「无法回答」词切无文档直答**，仅本地真无召回走直答兜底（同样提示杭师大身份、不编造本校政策数字）。
- 存储：KB 元数据在 `knowledge_base`(MySQL)，文档正文在本地磁盘卷，关键词索引 ES（IK `ik_max_word`/`ik_smart` mapping），向量 Qdrant。
- **归属隔离**：文档/ES/Qdrant/相邻块扩展/语义缓存均按「本人 PRIVATE 或共享 PUBLIC」过滤（ES 可见性放 `filter` 上下文不打分；取不到登录身份 fail-closed）；历史会话支持软删除（`DELETE /qa/session/{sessionId}`）；文档 READY/FAILED/删除事件经合并窗口统一淘汰问答缓存，写入缓存前由 `CacheGuard`/`NoAnswerMarkers` 拦截资料不足与拒答类回答。
- **可靠性**：文档处理走 MQ 异步消费 + Redis 处理锁（本机在途登记双判据、Watchdog 续约、僵尸文档重投前探锁）；混合检索单侧超时/异常降级为空结果；限流、SSE 并发、线程池容量均可配置。

### KB × CAS 预约集成（AI 助手）
- **多轮上下文**：`ChatSession`（槽位 + 待确认动作）存 Redis（TTL 6h）；
  `BookingSlotExtractor` 规则抽取校区/分类/日期/时段，`ContextualQueryRewriter` 做追问补全与 LLM 指代消解兜底。
  示例：首轮「仓前校区上午9-10点能预约教师吗」→ 次轮「换成下沙校区呢？」自动沿用分类与时段。
- **Function Calling 工具集**（`AppointmentTool`）：
  查询类 `searchAvailableServices` / `searchConsultants` / `searchConsultantTimeSlots` / `searchRooms` / `searchEquipment` / `searchMyBookings`；
  动作类 `prepareBooking` / `requestCancelBooking`（**只登记意向，不写数据**）。
- **两段式预约闭环**：草稿由 CAS 存 Redis（TTL 10min，按用户隔离）；前端 SSE 收到 `confirm` 事件后渲染确认卡片，
  用户点「确认预约」→ KB 调 `confirmBookingDraft` → CAS 二次校验后复用既有下单服务。
  SSE 事件：`message`(token) / `citations` / `messageId` / `slots` / `confirm` / `action`。
- **CAS 侧配套接口**：`/api/v1/appointments/assistant/**`（`cas-module-appointment` 的 `assistant` 子包），
  查询按校区/分类/时段过滤并回填余量；预约草稿/确认/取消三段式。

## 七、测试与 CI

```bash
cd backend && mvn -B test
```
- 后端按模块 `@Test` 合计 **495 个**（2026-12-27 核对）：CAS 系 228（appointment 116 · system 59 · infra 13 · thirdparty 6 · cas-server 26 · framework 8）+ common-auth 6 + gateway 17 + KB **244**。KB 测试为**纯 JUnit5 + Mockito 单元测试**（无 `@SpringBootTest`/`@MockBean`，无需 Docker 或 Spring 上下文）；cas-server 含一个 MySQL 集成测试（`BookingGuardDbTest`，默认 Testcontainers，也可用 `IT_MYSQL_*` 环境变量指向外部 MySQL）。
- GitHub Actions `.github/workflows/ci.yml`：push/PR 自动跑 `mvn -B test` + 前端 type-check/build。

## 八、Docker 部署（服务器）

| 文件 | 用途 |
|---|---|
| `docker-compose.yml` | 中间件编排（非服务容器，默认文件）：`nacos` + CAS 的 `cas-mysql`(cas_db)/`cas-redis` + KB 的 `kb-mysql`/`kb-redis`/`kb-es`/`kb-qdrant`/`kb-rabbitmq`；可单独用于本地开发（`docker compose up -d`）；全栈部署时作为第一个 `-f` 叠加，**同一服务只在一个文件定义**，不重复维护 |
| `docker-compose.business.yml` | 业务服务编排（仅服务容器，须与上一个叠加）：`gateway`/`cas-service`/`kb-service`/`frontend`；镜像 tag 由 `${TAG:-latest}` 注入，`pull_policy: never` 保证用本地刚构建的镜像；库表由 Flyway 自动初始化，无 initdb 脚本 |
| `docker-compose.observability.yml` | 可观测性层（可选叠加）：Prometheus（:9090），抓取 gateway/cas/kb 的 `/actuator/prometheus`；配置见 `prometheus/prometheus.yml` |

全栈启动：`docker compose -f docker-compose.yml -f docker-compose.business.yml -f docker-compose.observability.yml up -d`（`scripts/deploy-server.sh` 已按此叠加）。

部署约束：**必须在 `/opt/campusbrain/backend` 目录内执行 compose**（卷/网络按目录项目名关联，错位会建空 MySQL 卷）。IK 插件方面：`deploy-server.sh` 在 `down -v` 清卷前会自动检查 `docker/es-plugins/ik/plugin-descriptor.properties`，缺失时自动调用 `scripts/install-ik.sh` 安装（下载失败直接中止、不会清空现有数据卷）；手动 `docker compose` 全栈启动时仍建议先执行 `bash scripts/install-ik.sh`。若服务器上存在旧 `standard` 分词的 `kb_documents` 索引，也需重建为 IK mapping。

常用脚本（`backend/scripts/`）：
- `load-env.sh`：source 加载 `.env`
- `run-local.sh`：本地一键起单服务
- `install-ik.sh`：安装 ES IK 8.12.0 中文分词插件到 `docker/es-plugins/ik`（幂等）
- `deploy-server.sh`：服务器按改动增量构建镜像并 compose up（幂等：HEAD 未变直接退出；`down -v` 前自动检查并按需安装 IK）
- `publish.sh`：一行发版（推 GitHub + 服务器镜像，触发 CI/Jenkins）

## 九、代码约定
- Controller 统一返回 `CommonResult<T>`；业务异常抛 `BusinessException(ErrorCode)` 由全局处理器兜底。
- **HTTP 状态语义（2026-09-12 起）**：业务异常 400 / 未授权 401 / 禁权 403 / 未找到 404 / 系统异常 500。此前业务错误也返回 200（仅靠 body 的 code 区分），现已补齐 `@ResponseStatus`；catch-all 仅返回通用文案，堆栈只进日志。
- 跨模块调用只依赖零实现契约 artifact（`cas-module-system-api` / `cas-module-infra-api`），运行时由 `cas-server` 装配实现；模块间不直接依赖彼此实现或 Mapper。
- `domain/` 纯净实体，无 Spring 注解；应用层编排、基础设施层落实现。
- 新增密钥不入库，一律经环境变量注入。
