#!/usr/bin/env bash
# verify-web-entry.sh — 部署后前端入口硬检查
#
# 背景（lessons-learned #28）：nginx 镜像的 COPY frontend /usr/share/nginx/html
# 只覆盖目录里存在的文件。一旦前端产物缺 index.html（构建因挂载/文件名瞬时故障
# 漏生成），nginx:alpine 自带的默认欢迎页会原样留在容器里：/ 返回 200 且体积很小，
# API 正常，只有登录页看不见——只看 main.dart.js 的 md5 完全发现不了。
#
# 用法：./scripts/verify-web-entry.sh <dev|test> [port]
#   第二个参数仅用于自测（指向别的端口验证失败路径），正常部署不要传。
#   环境变量 REMOTE 可覆盖目标主机；SSH 不可达时自动改为本机执行（便于在服务器上自测）。
#
# 退出码：0 = 入口正常；1 = 入口异常（详细信息在 stderr）
set -uo pipefail

ENV="${1:-}"
PORT_OVERRIDE="${2:-}"
REMOTE="${REMOTE-agentic@172.22.1.123}"

case "$ENV" in
  dev)  PROJECT="sl-dev"; PORT=19080; HTTPS_PORT=19443 ;;
  test) PROJECT="smart-livestock-server"; PORT=18080; HTTPS_PORT=18443 ;;
  *) echo "Usage: $0 <dev|test> [port]" >&2; exit 2 ;;
esac
[ -n "$PORT_OVERRIDE" ] && PORT="$PORT_OVERRIDE"
# Issue #81: port 80 only 308-redirects now — probe the HTTPS listener instead.
[ -z "$PORT_OVERRIDE" ] || HTTPS_PORT="$PORT_OVERRIDE"
CONTAINER="${PROJECT}-nginx-1"
# nginx:alpine 默认欢迎页 896 字节；真实 Flutter 入口 17KB 左右。
# 取 10KB 作下限，既能挡住默认页，也不会因模板微调误报。
MIN_INDEX_BYTES=10000

MODE="remote"
if [ -z "$REMOTE" ] || ! ssh -o BatchMode=yes -o ConnectTimeout=5 "$REMOTE" true >/dev/null 2>&1; then
  MODE="local"
  echo "ℹ️  SSH 不可达，改为本机执行检查（$ENV / :${PORT}）" >&2
fi

# 在目标环境执行一条命令（远端或本机）
run_target() {
  if [ "$MODE" = "remote" ]; then
    ssh -o BatchMode=yes -o ConnectTimeout=10 "$REMOTE" "$1"
  else
    bash -c "$1"
  fi
}

fail() {
  echo "❌ 前端入口检查失败（$ENV / :${PORT}）" >&2
  echo "   $*" >&2
  echo "   排查：docker exec $CONTAINER ls -la /usr/share/nginx/html" >&2
  echo "   修复：重新执行 build_web.sh（确认 build/web/index.html 存在）后" >&2
  echo "         rsync frontend/ 到部署目录，再 docker compose build --no-cache nginx" >&2
  exit 1
}

warn() { echo "⚠️  $*" >&2; }

# 1) 页面上必须出现 Flutter 启动脚本；默认欢迎页没有它。
ROOT_HTML=$(run_target "curl -kfsS --max-time 10 https://127.0.0.1:${HTTPS_PORT}/ 2>/dev/null" || true)
[ -n "$ROOT_HTML" ] || fail "/ 无响应或无内容"
printf '%s' "$ROOT_HTML" | grep -q "flutter_bootstrap.js" \
  || fail "/ 未包含 flutter_bootstrap.js（很可能返回了 nginx 默认页）"

# 2) 明确排除 nginx 默认欢迎页。
if printf '%s' "$ROOT_HTML" | grep -qi "Welcome to nginx"; then
  fail "/ 返回的是 nginx 默认欢迎页"
fi

# 3) 容器内 index.html 必须是真实入口（体积下限），main.dart.js 必须存在。
INDEX_BYTES=$(run_target "docker exec ${CONTAINER} sh -c 'wc -c < /usr/share/nginx/html/index.html' 2>/dev/null | tr -d ' '" || echo 0)
[ -n "$INDEX_BYTES" ] || INDEX_BYTES=0
[ "$INDEX_BYTES" -ge "$MIN_INDEX_BYTES" ] \
  || fail "容器内 index.html 仅 ${INDEX_BYTES} 字节（< ${MIN_INDEX_BYTES}），疑似 nginx 默认页"

BUNDLE_BYTES=$(run_target "docker exec ${CONTAINER} sh -c 'wc -c < /usr/share/nginx/html/main.dart.js' 2>/dev/null | tr -d ' '" || echo 0)
[ -n "$BUNDLE_BYTES" ] || BUNDLE_BYTES=0
[ "$BUNDLE_BYTES" -gt 0 ] || fail "容器内缺少 main.dart.js"

# 4) 参考信息：线上 bundle 与本地 frontend/ 是否一致（不一致多为未重新构建部署）。
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
LOCAL_BUNDLE="${SCRIPT_DIR}/../frontend/main.dart.js"
if [ -f "$LOCAL_BUNDLE" ]; then
  LOCAL_MD5=$(md5sum "$LOCAL_BUNDLE" | cut -d' ' -f1)
  REMOTE_MD5=$(run_target "docker exec ${CONTAINER} md5sum /usr/share/nginx/html/main.dart.js 2>/dev/null | cut -d' ' -f1" || true)
  if [ -n "$REMOTE_MD5" ] && [ "$LOCAL_MD5" != "$REMOTE_MD5" ]; then
    warn "线上 main.dart.js (${REMOTE_MD5}) 与本地 frontend/ (${LOCAL_MD5}) 不一致，确认本次是否已同步前端"
  fi
fi

# 4.5) https 端口登录探针必须带 Origin（CORS 敏感）——浏览器真实行为是
#    携带 Origin 的，后端 CORS 白名单缺该源时返回 403 "Invalid CORS request"；
#    不带 Origin 的 curl 探测永远 401/200，抓不到这类回归（#81 后续踩过的坑）。
HTTPS_LOGIN_CODE=$(run_target "curl -sk -o /dev/null -w '%{http_code}' --max-time 10 \
  -X POST -H 'Content-Type: application/json' -H 'Origin: https://172.22.1.123:${HTTPS_PORT}' \
  -d '{\"identifier\":\"__probe__\",\"password\":\"__probe__\"}' \
  https://127.0.0.1:${HTTPS_PORT}/api/v1/auth/login 2>/dev/null" || echo "000")
case "$HTTPS_LOGIN_CODE" in
  401|200) : ;;
  403) fail "https 登录探针返回 403——CORS 白名单缺 https://172.22.1.123:${HTTPS_PORT} 源（浏览器登录会被拒）" ;;
  *) fail "https 登录探针异常（HTTP ${HTTPS_LOGIN_CODE}，预期 401/200）" ;;
esac

# 5) http 端口必须 308，且 Location 必须带 https 端口（#81 回归修复的断言——
#    曾因 Location 缺端口把内网 http 入口弹到死链 443）。
HTTP_PROBE=$(run_target "curl -si --max-time 10 http://127.0.0.1:${PORT}/api/v1/auth/login 2>/dev/null" || true)
printf '%s' "$HTTP_PROBE" | head -1 | grep -q "308" \
  || fail "http :${PORT} 未返回 308（首行：$(printf '%s' "$HTTP_PROBE" | head -1)）"
LOCATION=$(printf '%s' "$HTTP_PROBE" | grep -i '^Location:' | tr -d '\r' | awk '{print $2}')
printf '%s' "$LOCATION" | grep -q ":${HTTPS_PORT}" \
  || fail "308 Location 缺 https 端口 :${HTTPS_PORT}（实际：${LOCATION:-空}）——内网 http 入口会被弹到死链"

# 6) 公网全链路探针（#81 回归的真正盲区：每条腿各自绿、整条链路却是断的）。
#    从部署工作机直连公网入口，模拟手机 App 的真实路径；链路通的业务特征
#    是返回业务响应（假凭据 401），链路断则出现 308 重定向或连不上。
#    仅在无公网出口的环境跳过：PUBLIC_ENTRY_PROBE=skip ./verify-web-entry.sh ...
if [ "${PUBLIC_ENTRY_PROBE:-}" = "skip" ]; then
  warn "公网全链路探针已按 PUBLIC_ENTRY_PROBE=skip 跳过"
else
  PUBLIC_CODE=$(curl -s -o /dev/null -w "%{http_code}" --max-time 20 \
    --resolve livestock.hkttech.cn:443:58.20.27.224 \
    -X POST -H 'Content-Type: application/json' -H 'Origin: https://livestock.hkttech.cn' \
    -d '{"identifier":"__probe__","password":"__probe__"}' \
    https://livestock.hkttech.cn/api/v1/auth/login || echo "000")
  case "$PUBLIC_CODE" in
    401|200)
      : # 业务响应 = 请求穿透入口到达后端，全链路通（Origin 已带上，CORS 回归也能抓）
      ;;
    403)
      fail "公网全链路 403 Invalid CORS——后端 CORS 白名单缺 https://livestock.hkttech.cn"
      ;;
    308|301|302|307)
      fail "公网全链路返回 ${PUBLIC_CODE} 重定向——入口回源被弹（#81 死循环回归）"
      ;;
    *)
      fail "公网全链路不通（HTTP ${PUBLIC_CODE}）——手机 App 将无法登录"
      ;;
  esac
fi

echo "✅ 前端入口正常（$ENV / :${PORT}）：index ${INDEX_BYTES} 字节，bundle ${BUNDLE_BYTES} 字节；308 Location 带 :${HTTPS_PORT}；公网全链路 ${PUBLIC_CODE:-skip}"
exit 0