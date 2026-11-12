#!/usr/bin/env bash
# 学工管理系统后端一键部署（Docker + docker compose）
# 用法: ./deploy.sh [--init-db] [--skip-build]
#   --init-db     首次部署时初始化数据库（执行 src/main/resources/db/init-full.sql，可重复执行）
#   --skip-build  跳过镜像构建，直接用现有镜像启动
set -Eeuo pipefail

cd "$(dirname "$0")"

RED=$'\033[31m'; GREEN=$'\033[32m'; YELLOW=$'\033[33m'; NC=$'\033[0m'
info() { printf '%s[deploy]%s %s\n' "$GREEN" "$NC" "$*"; }
warn() { printf '%s[deploy]%s %s\n' "$YELLOW" "$NC" "$*"; }
err()  { printf '%s[deploy]%s %s\n' "$RED" "$NC" "$*" >&2; }

usage() {
  cat <<'EOF'
用法: ./deploy.sh [--init-db] [--skip-build]

  --init-db     初始化数据库（首次部署时使用，执行 init-full.sql，幂等）
  --skip-build  跳过镜像构建，直接用现有镜像启动
  -h, --help    显示帮助

首次部署:
  1. cp .env.example .env 并填写数据库/Redis 信息（脚本也会自动生成）
  2. ./deploy.sh --init-db
之后更新:
  3. ./deploy.sh
EOF
}

INIT_DB=0
SKIP_BUILD=0
for arg in "$@"; do
  case "$arg" in
    --init-db) INIT_DB=1 ;;
    --skip-build) SKIP_BUILD=1 ;;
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

if [[ ! -f .env ]]; then
  cp .env.example .env
  warn "首次部署：已从 .env.example 生成 .env"
  warn "请编辑 .env，至少填写 DB_HOST / DB_PASSWORD / REDIS_HOST 后重新执行本脚本"
  exit 1
fi

# 兼容在 Windows 上编辑过、带 CRLF 的 .env
if grep -q $'\r' .env 2>/dev/null; then
  warn ".env 含 Windows 换行，已自动转换为 LF"
  sed -i 's/\r$//' .env
fi
chmod 600 .env 2>/dev/null || true

# 逐行读取，避免 source 对密码中的 $ 等字符做二次展开
env_get() {
  local key=$1 line
  line=$(grep -E "^[[:space:]]*${key}=" .env | tail -n 1 || true)
  line=${line#*=}
  line=${line%$'\r'}
  if [[ ${#line} -ge 2 && ( "${line:0:1}" == '"' && "${line: -1}" == '"' || "${line:0:1}" == "'" && "${line: -1}" == "'" ) ]]; then
    line=${line:1:${#line}-2}
  fi
  printf '%s' "$line"
}

DB_HOST=$(env_get DB_HOST);   DB_HOST=${DB_HOST:-host.docker.internal}
DB_PORT=$(env_get DB_PORT);   DB_PORT=${DB_PORT:-3306}
DB_NAME=$(env_get DB_NAME);   DB_NAME=${DB_NAME:-stuwork_manager}
DB_USERNAME=$(env_get DB_USERNAME); DB_USERNAME=${DB_USERNAME:-root}
DB_PASSWORD=$(env_get DB_PASSWORD)
JASYPT_ENCRYPTOR_PASSWORD=$(env_get JASYPT_ENCRYPTOR_PASSWORD)
APP_PORT=$(env_get APP_PORT); APP_PORT=${APP_PORT:-8089}
APP_REDIS_ENABLED=$(env_get APP_REDIS_ENABLED); APP_REDIS_ENABLED=${APP_REDIS_ENABLED:-true}

if [[ -z "$DB_PASSWORD" || "$DB_PASSWORD" == "change-me" ]]; then
  err "请在 .env 中把 DB_PASSWORD 改成真实数据库密码"
  exit 1
fi

if [[ -z "$JASYPT_ENCRYPTOR_PASSWORD" || "$JASYPT_ENCRYPTOR_PASSWORD" == "change-me" ]]; then
  NEW_PASS=$(head -c 32 /dev/urandom | base64 | tr -d '\n=' | cut -c1-32)
  if grep -q '^JASYPT_ENCRYPTOR_PASSWORD=' .env; then
    sed -i "s|^JASYPT_ENCRYPTOR_PASSWORD=.*|JASYPT_ENCRYPTOR_PASSWORD=${NEW_PASS}|" .env
  else
    printf '\nJASYPT_ENCRYPTOR_PASSWORD=%s\n' "$NEW_PASS" >> .env
  fi
  warn "已自动生成 JASYPT_ENCRYPTOR_PASSWORD 并写入 .env，请妥善保存（后续加密配置依赖它）"
fi

info "数据库: ${DB_USERNAME}@${DB_HOST}:${DB_PORT}/${DB_NAME}"
info "Redis 开关: ${APP_REDIS_ENABLED}"

# ---------- 数据目录 ----------
mkdir -p data/uploads data/logs
if [[ "$(id -u)" -eq 0 ]]; then
  # 容器内以 UID 10001 运行，bind mount 目录必须可写
  chown -R 10001:10001 data/uploads data/logs
else
  warn "未以 root 运行：若上传/日志写入失败，请执行 sudo chown -R 10001:10001 data/uploads data/logs"
fi

# ---------- 数据库初始化 ----------
host_client_host() {
  case "$DB_HOST" in
    host.docker.internal) echo "127.0.0.1" ;;
    *) echo "$DB_HOST" ;;
  esac
}
container_client_host() {
  case "$DB_HOST" in
    localhost|127.0.0.1) echo "host.docker.internal" ;;
    *) echo "$DB_HOST" ;;
  esac
}

init_db() {
  local sql="src/main/resources/db/init-full.sql"
  [[ -f "$sql" ]] || { err "找不到 $sql"; exit 1; }
  if [[ "$DB_NAME" != "stuwork_manager" ]]; then
    warn "init-full.sql 固定创建 stuwork_manager，但 .env 中 DB_NAME=${DB_NAME}，请确认两者一致"
  fi

  if command -v mysql >/dev/null 2>&1; then
    info "使用宿主机 mysql 客户端初始化数据库（可重复执行）..."
    MYSQL_PWD="$DB_PASSWORD" mysql --default-character-set=utf8mb4 \
      -h "$(host_client_host)" -P "$DB_PORT" -u "$DB_USERNAME" < "$sql"
  else
    info "宿主机无 mysql 客户端，改用 mysql:8.0 容器初始化（可重复执行）..."
    docker run --rm -i \
      --add-host host.docker.internal:host-gateway \
      -e MYSQL_PWD="$DB_PASSWORD" \
      mysql:8.0 mysql --default-character-set=utf8mb4 \
      -h "$(container_client_host)" -P "$DB_PORT" -u "$DB_USERNAME" < "$sql"
  fi
  info "数据库初始化完成"
}

if [[ "$INIT_DB" -eq 1 ]]; then
  init_db
fi

# ---------- 构建与启动 ----------
if [[ "$SKIP_BUILD" -eq 1 ]]; then
  info "跳过镜像构建"
else
  info "构建后端镜像（多阶段 Maven 构建，首次较慢）..."
  "${COMPOSE[@]}" --env-file .env build --pull
fi

info "启动容器..."
"${COMPOSE[@]}" --env-file .env up -d --remove-orphans

info "等待健康检查通过（最长约 4 分钟）..."
healthy=0
for _ in $(seq 1 48); do
  cid="$("${COMPOSE[@]}" --env-file .env ps -q backend 2>/dev/null || true)"
  if [[ -z "$cid" ]]; then
    err "容器未创建成功"
    "${COMPOSE[@]}" --env-file .env logs --tail=200 backend || true
    exit 1
  fi
  state="$(docker inspect -f '{{.State.Status}}' "$cid" 2>/dev/null || echo missing)"
  health="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$cid" 2>/dev/null || echo none)"

  if [[ "$state" != "running" ]]; then
    err "容器状态异常: $state"
    "${COMPOSE[@]}" --env-file .env logs --tail=200 backend || true
    exit 1
  fi
  if [[ "$health" == "healthy" ]]; then
    healthy=1
    break
  fi
  sleep 5
done

if [[ "$healthy" -ne 1 ]]; then
  err "健康检查超时，最近日志如下："
  "${COMPOSE[@]}" --env-file .env logs --tail=200 backend || true
  exit 1
fi

server_ip="$(hostname -I 2>/dev/null | awk '{print $1}')" || true
info "部署完成"
echo "  健康检查: http://${server_ip:-<服务器IP>}:${APP_PORT}/api/actuator/health"
echo "  接口前缀: http://${server_ip:-<服务器IP>}:${APP_PORT}/api"
echo "  查看日志: ${COMPOSE[*]} logs -f --tail=200 backend"
echo "  重启服务: ${COMPOSE[*]} restart backend"
echo "  停止服务: ${COMPOSE[*]} down"
