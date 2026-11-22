#!/usr/bin/env bash
# 学工系统发布：先同步远程代码，再构建并切换容器；不触碰入口 Nginx 配置。
set -Eeuo pipefail
cd "$(dirname "$0")"

PROJECT=stumanager
DOMAIN=stu.xinsheng139.site
HEALTH=/api/actuator/health
BUILD=1
PULL=1
STRICT=0

for arg in "$@"; do
  case "$arg" in
    --skip-build) BUILD=0 ;;
    --no-pull)    PULL=0 ;;
    --strict-git) STRICT=1 ;;
    -h|--help) echo '用法：bash deploy.sh [--skip-build] [--no-pull] [--strict-git]'; exit 0 ;;
    *) echo "不支持的参数：$arg" >&2; exit 2 ;;
  esac
done

for tool in git flock curl docker; do
  command -v "$tool" >/dev/null || { echo "部署环境缺少命令：$tool" >&2; exit 1; }
done
if [[ "$BUILD" -eq 1 ]]; then
  docker buildx version >/dev/null 2>&1 || { echo '部署环境缺少 Docker Buildx' >&2; exit 1; }
fi

exec 9>"$(git rev-parse --git-path project-deploy.lock)"
flock -n 9 || { echo '已有部署正在运行' >&2; exit 1; }

[[ -f .env ]] || { echo '缺少 .env，请按 .env.example 填写' >&2; exit 1; }
chmod 600 .env 2>/dev/null || true
C=(docker compose -p "$PROJECT" --env-file .env -f docker-compose.yml)

git_sync() {
  if [[ "$PULL" -eq 0 ]]; then echo '已跳过代码同步'; return 0; fi
  git symbolic-ref -q HEAD >/dev/null || { echo '当前为 detached HEAD，拒绝部署' >&2; exit 1; }
  if [[ -n "$(git status --porcelain)" ]]; then
    echo '工作区有未提交修改，请先提交或处理' >&2; exit 1
  fi
  if ! git fetch --prune origin >/dev/null 2>&1; then
    echo '警告：git fetch 失败，使用本地代码继续' >&2
    [[ "$STRICT" -eq 1 ]] && exit 1
    return 0
  fi
  local behind ahead
  behind=$(git rev-list --count 'HEAD..@{u}' 2>/dev/null || echo 0)
  ahead=$(git rev-list --count '@{u}..HEAD' 2>/dev/null || echo 0)
  if [[ "$ahead" -gt 0 ]]; then echo '本地领先远程，拒绝部署' >&2; exit 1; fi
  if [[ "$behind" -eq 0 ]]; then echo '远程无更新'; return 0; fi
  echo "拉取 $behind 个提交"
  git pull --ff-only --quiet
}

git_sync
"${C[@]}" config --quiet
for net in shared-network data-network; do
  docker network inspect "$net" >/dev/null 2>&1 || { echo "缺少网络 $net，请先部署基础设施" >&2; exit 1; }
done
for container in mysql redis; do
  [[ "$(docker inspect -f '{{.State.Health.Status}}' "$container" 2>/dev/null || true)" == healthy ]] \
    || { echo "$container 未就绪，请检查基础设施" >&2; exit 1; }
done

mkdir -p data/uploads data/logs deploy/logs
if [[ "$(id -u)" -eq 0 ]]; then chown -R 10001:10001 data/uploads data/logs; fi

log="deploy/logs/deploy_$(date +%Y%m%d_%H%M%S).log"
exec > >(tee -a "$log") 2>&1

old_api="$(docker inspect -f '{{.Image}}' stumanager-backend 2>/dev/null || true)"
old_web="$(docker inspect -f '{{.Image}}' stumanager-nginx 2>/dev/null || true)"
switched=0
on_error() {
  local code=$?
  trap - ERR
  set +e
  echo '部署失败，保留日志并尝试恢复旧镜像。'
  "${C[@]}" logs --tail 60 api web
  if [[ "$switched" -eq 1 && -n "$old_api" && -n "$old_web" ]]; then
    docker tag "$old_api" stumanager-api:latest && docker tag "$old_web" stumanager-web:latest &&
      "${C[@]}" up -d --no-deps --no-build --force-recreate --wait --wait-timeout 300 api web
  fi
  exit "$code"
}
trap on_error ERR

if [[ "$BUILD" -eq 1 ]]; then
  echo '[1/4] 构建镜像（顺序构建，降低小内存服务器峰值）'
  "${C[@]}" build api
  "${C[@]}" build web
else
  echo '[1/4] 跳过构建，使用现有镜像'
fi

echo '[2/4] 校验 Web 配置'
"${C[@]}" run --rm --no-deps web nginx -t

echo '[3/4] 切换容器'
switched=1
"${C[@]}" up -d --no-deps --no-build --wait --wait-timeout 300 api web

echo '[4/4] 验证'
docker exec nginx-proxy wget -q -O /dev/null "http://stumanager-nginx/nginx-health"
docker exec nginx-proxy wget -q -O /dev/null "http://stumanager-nginx/"
docker exec nginx-proxy wget -q -O /dev/null "http://stumanager-nginx${HEALTH}"
curl --fail --silent --show-error --retry 6 --retry-delay 3 --retry-all-errors --max-time 20 "https://${DOMAIN}/" >/dev/null
curl --fail --silent --show-error --retry 6 --retry-delay 3 --retry-all-errors --max-time 20 "https://${DOMAIN}${HEALTH}" >/dev/null

git rev-parse HEAD > deploy/.last-success
trap - ERR
echo "部署成功：https://${DOMAIN}；日志：$log"
