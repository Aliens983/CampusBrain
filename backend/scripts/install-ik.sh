#!/usr/bin/env bash
# 下载并解压与 kb-es 同版本（8.12.0）的 IK 中文分词插件到 docker/es-plugins/ik
# 用法：
#   bash scripts/install-ik.sh
#   docker compose up -d kb-es
# 注意：docker/es-plugins/ 已加入 .gitignore，插件 jar 与词典不会提交进仓库
set -euo pipefail

ES_VERSION="${ES_VERSION:-8.12.0}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
TARGET_DIR="${BACKEND_DIR}/docker/es-plugins/ik"

if [[ -f "${TARGET_DIR}/plugin-descriptor.properties" ]]; then
  echo "IK 插件已存在于 ${TARGET_DIR}，如需重装请先删除该目录"
  exit 0
fi

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "${TMP_DIR}"' EXIT

URL_PRIMARY="https://get.infini.cloud/elasticsearch/analysis-ik/${ES_VERSION}"
URL_FALLBACK="https://github.com/infinilabs/analysis-ik/releases/download/v${ES_VERSION}/elasticsearch-analysis-ik-${ES_VERSION}.zip"

echo "正在下载 IK ${ES_VERSION} ..."
if ! curl -fL --connect-timeout 15 -m 300 -o "${TMP_DIR}/ik.zip" "${URL_PRIMARY}"; then
  echo "主下载地址失败，尝试备用地址 ..."
  curl -fL --connect-timeout 15 -m 300 -o "${TMP_DIR}/ik.zip" "${URL_FALLBACK}"
fi

mkdir -p "${TARGET_DIR}"
unzip -oq "${TMP_DIR}/ik.zip" -d "${TARGET_DIR}"
chmod -R a+rX "${TARGET_DIR}"

if [[ ! -f "${TARGET_DIR}/plugin-descriptor.properties" ]]; then
  echo "解压后未找到 plugin-descriptor.properties，请检查压缩包结构" >&2
  exit 1
fi

echo "IK 插件已安装到 ${TARGET_DIR}"
echo "请执行：cd ${BACKEND_DIR} && docker compose up -d kb-es"
