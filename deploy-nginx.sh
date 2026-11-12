#!/usr/bin/env bash
# 学工管理系统 nginx 一键部署（独立 nginx 容器，反向代理 stumanager-backend）
# 用法: ./deploy-nginx.sh [--render-only]
set -Eeuo pipefail

cd "$(dirname "$0")"

RED=$'\033[31m'; GREEN=$'\033[32m'; YELLOW=$'\033[33m'; NC=$'\033[0m'
info() { printf '%s[nginx]%s %s\n' "$GREEN" "$NC" "$*"; }
warn() { printf '%s[nginx]%s %s\n' "$YELLOW" "$NC" "$*"; }
err()  { printf '%s[nginx]%s %s\n' "$RED" "$NC" "$*" >&2; }

ENV_FILE="docker/nginx/.env"
ENV_EXAMPLE="docker/nginx/.env.example"
TEMPLATE="docker/nginx/nginx.conf.template"
RENDERED="data/nginx/nginx.conf"
CONTAINER="stumanager-nginx"

usage() {
  cat <<'EOF'
用法: ./deploy-nginx.sh [--render-only]

  --render-only  只渲染 data/nginx/nginx.conf，不启动/重载容器
  -h, --help     显示帮助

首次部署:
  1. cp docker/nginx/.env.example docker/nginx/.env，确认域名与证书路径
  2. 确认 stuManager/dist 已构建（cd stuManager && npm run build）
  3. ./deploy-nginx.sh
之后更新配置:
  4. ./deploy-nginx.sh
EOF
}

RENDER_ONLY=0
for arg in "$@"; do
  case "$arg" in
    --render-only) RENDER_ONLY=1 ;;
    -h|--help) usage; exit 0 ;;
    *) err "未知参数: $arg"; usage; exit 2 ;;
  esac
done

# ---------- 环境检查 ----------
command -v docker >/dev/null 2>&1 || {
  err "未检测到 docker，请先安装 Docker Engine: https://docs.docker.com/engine/install/"
  exit 1
}
if docker compose version >/dev/null 2>&1; then
  COMPOSE=(docker compose)
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE=(docker-compose)
else
  err "未检测到 docker compose（插件或独立版均可），请先安装"
  exit 1
fi

[[ -f "$TEMPLATE" ]] || { err "缺少 $TEMPLATE"; exit 1; }
[[ -f docker-compose.nginx.yml ]] || { err "缺少 docker-compose.nginx.yml"; exit 1; }

if [[ ! -f "$ENV_FILE" ]]; then
  cp "$ENV_EXAMPLE" "$ENV_FILE"
  warn "首次部署：已从 .env.example 生成 $ENV_FILE"
  warn "请确认 DOMAIN / BACKEND_HOST / WEB_DIST_HOST / SSL_DIR_HOST 后重新执行本脚本"
  exit 1
fi

if grep -q $'\r' "$ENV_FILE" 2>/dev/null; then
  warn "$ENV_FILE 含 Windows 换行，已自动转换为 LF"
  sed -i 's/\r$//' "$ENV_FILE"
fi
chmod 600 "$ENV_FILE" 2>/dev/null || true

# 逐行读取，避免 source 对值里的 $ 等字符做二次展开
env_get() {
  local file=$1 key=$2 line
  line=$(grep -E "^[[:space:]]*${key}=" "$file" | tail -n 1 || true)
  line=${line#*=}
  line=${line%$'\r'}
  if [[ ${#line} -ge 2 && ( "${line:0:1}" == '"' && "${line: -1}" == '"' || "${line:0:1}" == "'" && "${line: -1}" == "'" ) ]]; then
    line=${line:1:${#line}-2}
  fi
  printf '%s' "$line"
}

DOMAIN=$(env_get "$ENV_FILE" DOMAIN)
BACKEND_HOST=$(env_get "$ENV_FILE" BACKEND_HOST)
BACKEND_PORT=$(env_get "$ENV_FILE" BACKEND_PORT); BACKEND_PORT=${BACKEND_PORT:-8089}
WEB_ROOT=$(env_get "$ENV_FILE" WEB_ROOT); WEB_ROOT=${WEB_ROOT:-/usr/share/nginx/html}
SSL_CERT=$(env_get "$ENV_FILE" SSL_CERT)
SSL_KEY=$(env_get "$ENV_FILE" SSL_KEY)
CLIENT_MAX_BODY_SIZE=$(env_get "$ENV_FILE" CLIENT_MAX_BODY_SIZE); CLIENT_MAX_BODY_SIZE=${CLIENT_MAX_BODY_SIZE:-20m}
HTTP_PORT=$(env_get "$ENV_FILE" HTTP_PORT); HTTP_PORT=${HTTP_PORT:-80}
HTTPS_PORT=$(env_get "$ENV_FILE" HTTPS_PORT); HTTPS_PORT=${HTTPS_PORT:-443}
WEB_DIST_HOST=$(env_get "$ENV_FILE" WEB_DIST_HOST); WEB_DIST_HOST=${WEB_DIST_HOST:-./stuManager/dist}
SSL_DIR_HOST=$(env_get "$ENV_FILE" SSL_DIR_HOST); SSL_DIR_HOST=${SSL_DIR_HOST:-./data/nginx/SSL}

# ---------- 参数校验 ----------
if [[ -z "$DOMAIN" || "$DOMAIN" == "change-me" ]]; then
  err "请在 $ENV_FILE 中填写 DOMAIN（例如 api.xinsheng139.site）"
  exit 1
fi
if [[ "$DOMAIN" == *"://"* || "$DOMAIN" == */* || "$DOMAIN" == *:* ]]; then
  err "DOMAIN 只写主机名，不要带协议、端口或路径: $DOMAIN"
  exit 1
fi
if [[ -z "$BACKEND_HOST" ]]; then
  err "请在 $ENV_FILE 中填写 BACKEND_HOST"
  exit 1
fi

[[ -f "$WEB_DIST_HOST/index.html" ]] || {
  err "前端构建产物不存在: ${WEB_DIST_HOST}/index.html"
  err "请先构建：cd stuManager && npm run build"
  exit 1
}

CERT_HOST="${SSL_DIR_HOST%/}/$(basename "$SSL_CERT")"
KEY_HOST="${SSL_DIR_HOST%/}/$(basename "$SSL_KEY")"
[[ -f "$CERT_HOST" ]] || { err "证书不存在: $CERT_HOST（请修改 SSL_DIR_HOST 或 SSL_CERT）"; exit 1; }
[[ -f "$KEY_HOST" ]] || { err "私钥不存在: $KEY_HOST（请修改 SSL_DIR_HOST 或 SSL_KEY）"; exit 1; }

if command -v openssl >/dev/null 2>&1; then
  if ! openssl x509 -in "$CERT_HOST" -noout -checkhost "$DOMAIN" >/dev/null 2>&1; then
    warn "证书 SAN 可能不包含 ${DOMAIN}；小程序会校验证书，请确认使用的是泛域名或该子域证书"
  fi
fi

# ---------- 渲染 nginx.conf ----------
mkdir -p data/nginx

export DOMAIN BACKEND_HOST BACKEND_PORT WEB_ROOT SSL_CERT SSL_KEY CLIENT_MAX_BODY_SIZE

tmp="$(mktemp)"
trap 'rm -f "$tmp"' EXIT
VARS='${DOMAIN} ${BACKEND_HOST} ${BACKEND_PORT} ${WEB_ROOT} ${SSL_CERT} ${SSL_KEY} ${CLIENT_MAX_BODY_SIZE}'

if command -v envsubst >/dev/null 2>&1; then
  envsubst "$VARS" < "$TEMPLATE" > "$tmp"
else
  info "宿主机无 envsubst，使用 nginx:stable-alpine 渲染..."
  docker run --rm -i \
    -e DOMAIN -e BACKEND_HOST -e BACKEND_PORT -e WEB_ROOT -e SSL_CERT -e SSL_KEY -e CLIENT_MAX_BODY_SIZE \
    nginx:stable-alpine envsubst "$VARS" < "$TEMPLATE" > "$tmp"
fi

if grep -q '\${' "$tmp"; then
  err "模板存在未替换的变量: $(grep -o '\${[A-Z_]*}' "$tmp" | sort -u | tr '\n' ' ')"
  exit 1
fi

if [[ -f "$RENDERED" ]] && cmp -s "$tmp" "$RENDERED"; then
  info "nginx.conf 内容无变化"
else
  if [[ -f "$RENDERED" ]]; then
    cp "$RENDERED" "${RENDERED}.bak"
    info "已备份旧配置到 ${RENDERED}.bak"
  fi
  # 用 cat 覆盖而不是 mv，避免破坏 bind mount 的 inode
  cat "$tmp" > "$RENDERED"
  info "已生成 $RENDERED"
fi

if [[ "$RENDER_ONLY" -eq 1 ]]; then
  info "仅渲染，未启动或重载容器"
  exit 0
fi

# ---------- 端口占用检查 ----------
container_running() {
  [[ "$(docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null || true)" == "true" ]]
}
port_busy() {
  local port=$1
  if command -v ss >/dev/null 2>&1; then
    [[ -n "$(ss -H -lnt "sport = :${port}" 2>/dev/null || true)" ]]
  elif command -v netstat >/dev/null 2>&1; then
    netstat -lnt 2>/dev/null | awk 'NR>2 {print $4}' | grep -qE "[:.]${port}$"
  else
    docker ps --format '{{.Ports}}' | grep -qE "(0\.0\.0\.0|\[::\]):${port}->"
  fi
}

if ! container_running; then
  for p in "$HTTP_PORT" "$HTTPS_PORT"; do
    if port_busy "$p"; then
      err "宿主机端口 ${p} 已被占用，不能再启动第二个 nginx。"
      err "如果服务器上已有 nginx，请把 ${RENDERED} 里的 server 块合并进现有配置后 reload，而不是启动新容器。"
      exit 1
    fi
  done
fi

# ---------- 启动 / 重载 ----------
COMPOSE_ARGS=(--env-file "$ENV_FILE" -f docker-compose.yml -f docker-compose.nginx.yml)

info "启动/更新 nginx 容器..."
"${COMPOSE[@]}" "${COMPOSE_ARGS[@]}" up -d nginx

for _ in $(seq 1 15); do
  container_running && break
  sleep 1
done
if ! container_running; then
  err "nginx 容器未能启动，最近日志："
  "${COMPOSE[@]}" "${COMPOSE_ARGS[@]}" logs --tail=100 nginx || true
  exit 1
fi

if ! "${COMPOSE[@]}" "${COMPOSE_ARGS[@]}" exec -T nginx nginx -t; then
  err "nginx 配置校验失败，未执行 reload（容器可能仍在用旧配置）"
  exit 1
fi
"${COMPOSE[@]}" "${COMPOSE_ARGS[@]}" exec -T nginx nginx -s reload
info "nginx 已重新加载配置"

# ---------- 健康检查 ----------
port_suffix=""
[[ "$HTTPS_PORT" != "443" ]] && port_suffix=":${HTTPS_PORT}"
if command -v curl >/dev/null 2>&1; then
  url="https://${DOMAIN}${port_suffix}/api/actuator/health"
  code=$(curl -ksS -o /dev/null -w '%{http_code}' \
    --resolve "${DOMAIN}:${HTTPS_PORT}:127.0.0.1" "$url" || true)
  if [[ "$code" == "200" ]]; then
    info "健康检查通过: $url"
  else
    warn "健康检查返回 ${code:-无响应}（后端未就绪时属正常，可稍后重试）"
  fi
fi

server_ip="$(hostname -I 2>/dev/null | awk '{print $1}')" || true
info "nginx 部署完成"
echo "  站点:     https://${DOMAIN}${port_suffix}/"
echo "  API:      https://${DOMAIN}${port_suffix}/api"
echo "  小程序:   config.ts 的 API_BASE_URL 改为 https://${DOMAIN}${port_suffix}/api"
echo "  微信后台: request / uploadFile 合法域名都填 https://${DOMAIN}${port_suffix}"
echo "  查看日志: ${COMPOSE[*]} ${COMPOSE_ARGS[*]} logs -f --tail=200 nginx"
[[ -n "$server_ip" ]] && echo "  服务器IP: $server_ip（DNS 需解析到该地址）"
