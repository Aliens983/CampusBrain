#!/usr/bin/env bash
# ============================================================
# 服务器持续部署脚本（Jenkins / 手动一键发版共用）
#
# 前提：在 /opt/campusbrain 的 git 仓库内执行（代码已是最新），
#       且在 /opt/campusbrain/backend 目录下运行（compose 项目名/卷才正确）。
# 用法：  cd /opt/campusbrain/backend && bash scripts/deploy-server.sh
#
# 职责（幂等，HEAD 未变则直接退出）：
#   1. 判定相对上次部署的改动，得出要重建的镜像集合（仅影响镜像构建，省时间）
#   2. mvn clean 全量打包 backend（clean 防 stale 产物：删类/删资源/删迁移时旧文件会残留 target/classes 被打进 jar；
#      并避免 cas-server 嵌套模块 -pl 漏编的坑，2026-09-07 起加 clean）
#   3. 只 docker build 改动服务的镜像（frontend 仅当其源码改动才构建，需联网拉 npm）
#   4. compose down -v 清空全部数据卷（新机部署语义，2026-09-27 起），再全量 up -d
#      （执行 down 前先检查宿主机 IK 插件目录，缺失则自动调用 install-ik.sh 安装，失败直接中止不清卷）
#   5. 冒烟：容器无 Restarting / 前端与网关链路 200 / Nacos 三服务注册
#   6. 记录本次部署的 commit 到 .last-deploy-commit（gitignore）
#   7. 部署成功后清理 >24h 的悬空镜像与停止容器，防止磁盘逐次部署膨胀
# ============================================================
set -euo pipefail

# ---------- 定位与状态文件 ----------
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND="$(cd "${SCRIPT_DIR}/.." && pwd)"           # /opt/campusbrain/backend
REPO="$(cd "${BACKEND}/.." && pwd)"                 # /opt/campusbrain
LAST_FILE="${BACKEND}/.last-deploy-commit"
cd "${BACKEND}"

HEAD=$(git -C "${REPO}" rev-parse HEAD)
PREV=$(cat "${LAST_FILE}" 2>/dev/null || echo "")

echo "═══ deploy-server ═══"
echo "repo HEAD : ${HEAD}"
echo "上次部署  : ${PREV:-<首次/无>}"

# 幂等：HEAD 未变且已有部署记录 → 无事可做
if [ -n "${PREV}" ] && [ "${PREV}" = "${HEAD}" ]; then
  echo "✅ HEAD 未变（已部署此 commit），跳过。"
  exit 0
fi

# ---------- 判定改动 → 服务集合 ----------
CHANGED=""
if [ -n "${PREV}" ] && git -C "${REPO}" rev-parse --verify --quiet "${PREV}" >/dev/null 2>&1; then
  CHANGED=$(git -C "${REPO}" diff --name-only "${PREV}" "${HEAD}" || true)
else
  CHANGED="<全量>"   # 首次：全量部署
fi
echo "改动文件数: ${CHANGED}"

svc() { # svc <set_name> <path_pattern>
  local name="$1" pat="$2"
  if [ "${CHANGED}" = "<全量>" ] || printf '%s\n' "${CHANGED}" | grep -qE "${pat}"; then
    echo "${name}"
  fi
}

TO_BUILD=""
[ -n "$(svc gateway   '^backend/(gateway|common-auth)/')" ]    && TO_BUILD="${TO_BUILD} gateway"
[ -n "$(svc cas       '^backend/(cas-service|common-auth)/')" ] && TO_BUILD="${TO_BUILD} cas"
[ -n "$(svc kb        '^backend/(kb-service|common-auth)/')" ]  && TO_BUILD="${TO_BUILD} kb"
[ -n "$(svc frontend  '^frontend/')" ]                          && TO_BUILD="${TO_BUILD} frontend"
INFRA_CHANGED="no"
[ -n "$(svc infra     '^(Jenkinsfile|backend/docker-compose[^/]*\.ya?ml|backend/scripts/|\.github/)')" ] && INFRA_CHANGED="yes"
# 只改 docs / 无关文件 → 什么都不用重建
if [ -z "${TO_BUILD}" ] && [ "${INFRA_CHANGED}" = "no" ]; then
  echo "⚠️  本次无 backend/frontend/infra 实质改动，仅记录部署点。"
  echo "${HEAD}" > "${LAST_FILE}"
  exit 0
fi
echo "将重建:${TO_BUILD:-（仅 infra）}  infra=${INFRA_CHANGED}"

# ---------- 1) mvn clean 全量打包 ----------
# 必须 clean：deploy 常见"删除类/资源/迁移"改动，非 clean 时旧文件残留在 target/classes 会被重新打
# 进（嵌套）jar → 镜像里 MyBatis/ClassNotFound 崩（2026-09-07 事故，详见 docs/服务器发布排障全记录-2026-09-07.md）
echo "═══ mvn clean package（-DskipTests）═══"
if ! mvn -B -DskipTests clean package > /tmp/deploy-mvn.log 2>&1; then
  tail -40 /tmp/deploy-mvn.log >&2
  echo "❌ mvn 打包失败，终止（详见 /tmp/deploy-mvn.log）" >&2
  exit 1
fi
grep -E "BUILD (SUCCESS|FAILURE)" /tmp/deploy-mvn.log | tail -1

# ---------- 2) 构建改动服务的镜像 ----------
for s in ${TO_BUILD}; do
  case "${s}" in
    gateway)  echo "── docker build gateway ──";  docker build -q -t gateway:deploy     -f gateway/Dockerfile      gateway/      ;;
    cas)      echo "── docker build cas-service ──"; docker build -q -t cas-service:deploy -f cas-service/Dockerfile . ;;
    kb)       echo "── docker build kb-service ──";  docker build -q -t kb-service:deploy  -f kb-service/Dockerfile  kb-service/   ;;
    frontend) echo "── docker build frontend（多阶段，较慢）──"; docker build -q -t frontend:deploy "${REPO}/frontend" ;;
  esac
done

# ---------- 3) 清空全部数据卷（新机部署语义）+ 全量拉起 ----------
# 约定（2026-09-27 起）：本服务器是演示/开发环境，每次部署都等效"在一台新机器上部署"——
# down -v 删除 compose 项目的所有命名卷（两个 MySQL / 两个 Redis / ES / Qdrant / RabbitMQ /
# Prometheus 数据），随后全量 up：
#   - MySQL 空实例靠 MYSQL_DATABASE 自动建库（cas_db / knowledge_base），
#     再由 Flyway 以最新 V1 基线全新迁移，彻底避免增量迁移折叠带来的 checksum 冲突；
#   - 其余中间件空启动自初始化。
# 镜像构建在 down 之前完成：构建失败时不触碰在跑的环境。
COMPOSE_FILES=(-f docker-compose.yml -f docker-compose.business.yml -f docker-compose.observability.yml)
# 前置检查：IK 插件不入 git，必须在容器重建前保证宿主机挂载目录非空（含上次被 Docker 建成空目录的情况）
# 放在 down -v 之前：下载/解压失败会因 set -e 直接退出，避免数据卷已清空而新环境起不来
if [ ! -f docker/es-plugins/ik/plugin-descriptor.properties ]; then
  echo "═══ 未检测到 IK 插件（docker/es-plugins/ik/plugin-descriptor.properties），先自动安装 ═══"
  bash "${SCRIPT_DIR}/install-ik.sh"
fi
echo "═══ compose down -v（清空全部数据卷，等效新机部署）═══"
TAG=deploy docker compose -p backend "${COMPOSE_FILES[@]}" down -v --remove-orphans
echo "═══ compose up -d（全量拉起，TAG=deploy）═══"
TAG=deploy docker compose -p backend "${COMPOSE_FILES[@]}" up -d

# ---------- 4) 冒烟 ----------
echo "═══ 冒烟测试 ═══"
fail=0

# 等服务起来：cas/kb 冷启动 + clean→migrate 重建库可能 >2 分钟，耐心多等几轮（每 10s，最多 ~4 分钟）
echo "  等待全链路就绪（最多约 4 分钟）..."
for i in $(seq 1 24); do
  ok=1
  curl -sf -o /dev/null -m 5 http://localhost/                     || ok=0
  curl -sf -o /dev/null -m 5 http://localhost:8888/api/v1/captcha  || ok=0
  curl -sf -o /dev/null -m 5 http://localhost:8888/api/v1/kb/health || ok=0
  [ "${ok}" = "1" ] && break
  echo "  等待全链路就绪... ${i}"
  sleep 10
done

# 最终 HTTP 判定：只在真正通过时打印 ✓（之前"均 200 ✓"是无条件打印，会误导）
http_ok=1
curl -sf -o /dev/null -m 8 http://localhost/                     || { echo "❌ 前端 200 不通";        http_ok=0; }
curl -sf -o /dev/null -m 8 http://localhost:8888/api/v1/captcha  || { echo "❌ 网关→CAS 不通";       http_ok=0; }
curl -sf -o /dev/null -m 8 http://localhost:8888/api/v1/kb/health || { echo "❌ 网关→KB 不通";        http_ok=0; }
[ "${http_ok}" = "1" ] && echo "  前端 / 网关→CAS / 网关→KB 均 200 ✓"
[ "${http_ok}" = "0" ] && fail=1

# Nacos 注册：服务可能已 200 但还没注册完，逐个再等一会（每 8s，最多 ~2.5 分钟）
echo "  等待 Nacos 注册..."
for s in gateway cas-service kb-service; do
  n=0
  for i in $(seq 1 19); do
    n=$(curl -sf -m 6 "http://localhost:8848/nacos/v1/ns/instance/list?serviceName=${s}" 2>/dev/null \
        | grep -o '"instanceId"' | wc -l | tr -d ' ' || echo 0)
    [ "${n}" -ge 1 ] && break
    sleep 8
  done
  if [ "${n}" -ge 1 ]; then echo "  Nacos ${s}: ${n} 实例 ✓"; else echo "❌ Nacos 缺实例: ${s}=${n}"; fail=1; fi
done

# 收尾复查：等待期间是否有容器掉入重启循环
RC=$(docker ps --format "{{.Status}}" | grep -c "Restarting" || true)
if [ "${RC}" -gt 0 ]; then echo "❌ 有容器在重启 (${RC})"; fail=1; fi

if [ "${fail}" = "0" ]; then
  echo "✅ 部署成功，记录部署点 ${HEAD}"
  echo "${HEAD}" > "${LAST_FILE}"

  # ---------- 5) 清理构建垃圾，防止磁盘逐次部署膨胀 ----------
  # 经典 docker build 每次构建会留下一批 <none> 悬空中间镜像（曾累积 124 个 / 11GB）。
  # 只清 24h 之前的：保留本次构建的中间层作为下次构建的缓存（避免 npm/maven 全量重下），
  # 更早的历史中间层一律回收。容器/卷已由上面的 down -v 处理，这里只兜底停止容器。
  echo "═══ 清理悬空镜像(>24h)与停止容器 ═══"
  docker image prune -f --filter "until=24h" | tail -1 || true
  docker container prune -f | tail -1 || true
else
  echo "❌ 冒烟未通过（服务已尝试拉起，见上）。未记录部署点，可手动重跑。" >&2
  exit 1
fi
