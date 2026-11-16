#!/usr/bin/env bash
# 单入口发布：检查 Git 更新 -> 构建后端/前端镜像 -> 验证 Nginx -> 一起部署。
set -Eeuo pipefail
cd "$(dirname "$0")"
info() { printf '[deploy] %s\n' "$*"; }
err() { printf '[deploy] ERROR: %s\n' "$*" >&2; }
usage() {
  cat <<'EOF'
用法: bash deploy.sh [--init-db] [--skip-build]
默认先 fetch 当前分支的上游；有更新仅快进拉取，无更新也重新构建并部署全部服务。
  --init-db     显式初始化空库（仅支持 init-full.sql 的 stuwork_manager）
  --skip-build  仍检查/拉取代码，但不构建；仅允许远程没有新提交时使用
首次使用请复制 .env.example 为 .env，填写数据库、Redis、域名和证书。
要求：Linux、Git、flock、Docker Compose v2（支持 up --wait）。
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

# 禁止自动 stash、reset、rebase：服务器本地文件不能被静默覆盖。
command -v git >/dev/null || { err '缺少 Git'; exit 1; }
git rev-parse --is-inside-work-tree >/dev/null
[[ -z "$(git status --porcelain --untracked-files=normal)" ]] || {
  err '存在本地修改或未跟踪文件，请先处理；不会自动覆盖或提交。'; exit 1;
}
branch="$(git symbolic-ref --quiet --short HEAD)" || { err '不能在 detached HEAD 上部署'; exit 1; }
if [[ "${STUMANAGER_SYNCED_REV:-}" != "$(git rev-parse HEAD)" ]]; then
  command -v flock >/dev/null || { err '缺少 flock，请安装 util-linux'; exit 1; }
  exec 9>"$(git rev-parse --git-path stumanager-deploy.lock)"
  flock -n 9 || { err '另一个部署正在运行'; exit 1; }
  upstream="$(git rev-parse --abbrev-ref --symbolic-full-name '@{upstream}')" || {
    err '当前分支没有上游，请先配置 tracking branch'; exit 1;
  }
  remote="$(git config --get "branch.${branch}.remote")"
  [[ "$remote" != '.' ]] || { err '上游必须是远程仓库'; exit 1; }
  info "检查远程更新: $upstream"
  git fetch --prune "$remote"
  local_rev="$(git rev-parse HEAD)"
  remote_rev="$(git rev-parse "$upstream")"
  if [[ "$local_rev" != "$remote_rev" ]]; then
    git merge-base --is-ancestor HEAD "$upstream" || {
      err '本地分支领先或与上游分叉，停止部署；请人工处理。'; exit 1;
    }
    [[ "$SKIP_BUILD" -eq 0 ]] || {
      err '远程有新提交，不能 --skip-build；请重新运行默认部署。'; exit 1;
    }
    git merge --ff-only "$upstream"
    info '已快进拉取；重新执行更新后的部署脚本。'
    # 保留 fd 9 的排他锁；新脚本按精确 HEAD 标记跳过第二次同步。
    export STUMANAGER_SYNCED_REV="$(git rev-parse HEAD)"
    exec bash ./deploy.sh "$@"
  fi
  info '远程没有新提交，继续统一部署。'
fi
unset STUMANAGER_SYNCED_REV

command -v docker >/dev/null || { err '缺少 Docker'; exit 1; }
docker compose version >/dev/null
COMPOSE=(docker compose --env-file .env -f docker-compose.yml)
[[ -f .env ]] || {
  cp .env.example .env
  chmod 600 .env
  err '已生成 .env，请填写数据库/Redis/域名/证书后重新运行。'; exit 1;
}
if grep -q $'\r' .env; then sed -i 's/\r$//' .env; fi
chmod 600 .env
# 仅读取用于预检的值，不 source；密码交给 Compose dotenv 处理。
env_get() {
  local line
  line="$(grep -E "^${1}=" .env | tail -n 1 || true)"
  line="${line#*=}"
  if [[ ${#line} -ge 2 && ( "${line:0:1}" == "'" && "${line: -1}" == "'" || "${line:0:1}" == '"' && "${line: -1}" == '"' ) ]]; then
    line="${line:1:${#line}-2}"
  fi
  printf '%s' "$line"
}
for key in DB_PASSWORD JASYPT_ENCRYPTOR_PASSWORD DOMAIN SSL_DIR_HOST SSL_CERT_FILE SSL_KEY_FILE; do
  value="$(env_get "$key")"
  [[ -n "$value" && "$value" != change-me ]] || { err "请在 .env 填写 $key"; exit 1; }
done
DOMAIN="$(env_get DOMAIN)"
[[ "$DOMAIN" =~ ^[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?$ ]] || { err 'DOMAIN 必须是域名，不带协议/端口/路径'; exit 1; }
for key in SSL_CERT_FILE SSL_KEY_FILE; do
  value="$(env_get "$key")"
  [[ "$value" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]] || { err "$key 只允许证书文件名"; exit 1; }
  [[ -f "$(env_get SSL_DIR_HOST)/$value" ]] || { err "证书文件不存在: $key"; exit 1; }
done
# 安静校验，避免 compose config 的完整输出把密码打印到发布日志。
"${COMPOSE[@]}" config --quiet
if ! docker network inspect shared-network >/dev/null 2>&1; then
  docker network create shared-network >/dev/null
fi
# 外部统一入口占用端口时必须停止，由运维显式迁移，绝不自动停掉其他站点。
if [[ "$(docker inspect -f '{{.State.Running}}' stumanager-nginx 2>/dev/null || true)" != true ]]; then
  command -v ss >/dev/null || { err '首次部署需 ss（iproute2）检查端口占用'; exit 1; }
  for key in HTTP_PORT HTTPS_PORT; do
    port="$(env_get "$key")"
    if [[ -z "$port" ]]; then [[ "$key" == HTTP_PORT ]] && port=80 || port=443; fi
    [[ "$port" =~ ^[0-9]+$ && "$port" -ge 1 && "$port" -le 65535 ]] || { err "$key 端口无效"; exit 1; }
    [[ -z "$(ss -H -lnt "sport = :${port}")" ]] || {
      err "端口 $port 已被占用；请迁移旧入口或更改端口，不会自动停止其他 Nginx。"; exit 1;
    }
  done
fi
mkdir -p data/uploads data/logs
if [[ "$(id -u)" -eq 0 ]]; then
  chown -R 10001:10001 data/uploads data/logs
else
  [[ -w data/uploads && -w data/logs ]] || { err '请预先为 UID 10001 配置上传/日志目录权限'; exit 1; }
  info '请确认上传/日志目录对容器 UID 10001 可写。'
fi
if [[ "$INIT_DB" -eq 1 ]]; then
  DB_NAME="$(env_get DB_NAME)"; DB_NAME="${DB_NAME:-stuwork_manager}"
  [[ "$DB_NAME" == stuwork_manager ]] || { err 'init-full.sql 只允许初始化 stuwork_manager，已停止'; exit 1; }
  info '显式初始化 stuwork_manager（不会自动执行增量迁移）。'
  "${COMPOSE[@]}" run --rm --no-deps -T db-init < src/main/resources/db/init-full.sql
fi

old_backend="$(docker inspect -f '{{.Image}}' stumanager-backend 2>/dev/null || true)"
old_nginx="$(docker inspect -f '{{.Image}}' stumanager-nginx 2>/dev/null || true)"
switched=0
on_error() {
  local code=$?
  trap - ERR
  set +e
  err '统一部署失败。'
  "${COMPOSE[@]}" logs --tail=100 backend nginx
  if [[ "$switched" -eq 1 && -n "$old_backend" && -n "$old_nginx" ]]; then
    err '尝试恢复上次的后端和 Nginx/前端镜像（不会回滚数据库或 .env）。'
    if docker image tag "$old_backend" stumanager-backend:latest && \
       docker image tag "$old_nginx" stumanager-nginx:latest && \
       "${COMPOSE[@]}" up -d --no-build --force-recreate --wait --wait-timeout 300 backend nginx; then
      info '已恢复旧镜像，请检查本次配置和迁移。'
    else
      err '恢复失败，需要人工介入；请保留日志。'
    fi
  fi
  exit "$code"
}
trap on_error ERR
if [[ "$SKIP_BUILD" -eq 0 ]]; then
  info '构建后端及 Nginx/前端镜像；构建失败不会替换运行中的容器。'
  "${COMPOSE[@]}" build --pull backend nginx
fi
info '切换之前验证证书、前端镜像和 Nginx 配置。'
"${COMPOSE[@]}" run --rm --no-deps nginx nginx -t
switched=1
info '统一启动/更新后端及 Nginx/前端，等待两个服务健康。'
"${COMPOSE[@]}" up -d --no-build --force-recreate --wait --wait-timeout 300 backend nginx
# 验证 Nginx 的实际 HTTPS -> 后端链路，不以 /nginx-health 代替上游检查。
"${COMPOSE[@]}" exec -T backend curl --fail --silent --show-error \
  --connect-to "${DOMAIN}:443:nginx:443" "https://${DOMAIN}/api/actuator/health" >/dev/null
trap - ERR
info "部署完成: $(git rev-parse --short HEAD)；后端、前端与 Nginx 已一起更新。"
HTTPS_PORT="$(env_get HTTPS_PORT)"; HTTPS_PORT="${HTTPS_PORT:-443}"
info "站点: https://${DOMAIN}:${HTTPS_PORT}/"
