#!/usr/bin/env bash
# 仅发布当前项目；数据库、Redis 和证书由独立目录维护。
set -Eeuo pipefail
cd "$(dirname "$0")"
PROJECT=stumanager
BACKEND=backend
WEB=stumanager-nginx
DOMAIN=stu.xinsheng139.site
HEALTH=/api/actuator/health
BUILD=1
FULL=0
PULL=0
for arg in "$@"; do
  case "$arg" in
    --full|-f) FULL=1 ;;
    --skip-build) BUILD=0 ;;
    --pull) PULL=1 ;;
    -h|--help) echo '用法：bash deploy.sh [--pull] [--full] [--skip-build]；不会初始化或重建数据库。'; exit 0 ;;
    *) echo "不支持的参数：$arg" >&2; exit 2 ;;
  esac
done
[[ "$FULL" -eq 0 || "$BUILD" -eq 1 ]] || { echo '--full 不能与 --skip-build 同用' >&2; exit 2; }
# 网页部署容器与宿主机都必须具备相同的发布依赖。
for tool in git flock python3 curl docker; do
  command -v "$tool" >/dev/null || { echo "部署环境缺少命令：$tool" >&2; exit 1; }
done
if [[ "$BUILD" -eq 1 ]]; then
  docker buildx version >/dev/null || { echo '部署环境缺少 Docker Buildx，请更新部署执行镜像' >&2; exit 1; }
fi
command -v flock >/dev/null
exec 9>"$(git rev-parse --git-path project-deploy.lock)"
flock -n 9 || { echo '已有部署正在运行' >&2; exit 1; }
if [[ "$PULL" -eq 1 ]]; then
  [[ "$BUILD" -eq 1 ]] || { echo '--pull 不能与 --skip-build 同用' >&2; exit 2; }
  [[ -z "$(git status --porcelain)" ]] || { echo '工作区存在修改，请先提交或处理后再 --pull' >&2; exit 1; }
  git pull --ff-only
  # 释放锁后使用更新后的脚本；后续仍重新获取排他锁。
  flock -u 9
  args=(); [[ "$FULL" -eq 0 ]] || args+=(--full)
  exec bash ./deploy.sh "${args[@]}"
fi
[[ -f .env ]] || { echo '缺少 .env，请按 .env.example 填写' >&2; exit 1; }
chmod 600 .env
C=(docker compose -p "$PROJECT" --env-file .env -f docker-compose.yml)
"${C[@]}" config --quiet
for net in shared-network data-network; do
  docker network inspect "$net" >/dev/null 2>&1 || { echo "缺少 $net，请先部署 /root/infra" >&2; exit 1; }
done
for container in mysql redis; do
  [[ "$(docker inspect -f '{{.State.Health.Status}}' "$container")" == healthy ]] || { echo "$container 未就绪，请检查 /root/infra" >&2; exit 1; }
done
mkdir -p data/uploads data/logs
if [[ "$(id -u)" -eq 0 ]]; then chown -R 10001:10001 data/uploads data/logs; fi
mkdir -p deploy/logs
log="deploy/logs/deploy_$(date +%Y%m%d_%H%M%S).log"
exec > >(tee -a "$log") 2>&1
old_backend="$(docker inspect -f '{{.Image}}' stumanager-backend 2>/dev/null || true)"
old_web="$(docker inspect -f '{{.Image}}' "$WEB" 2>/dev/null || true)"
backend_image="$("${C[@]}" config --format json | python3 -c 'import sys,json; o=json.load(sys.stdin); print(o["services"][sys.argv[1]]["image"])' "$BACKEND")"
web_image="$("${C[@]}" config --format json | python3 -c 'import sys,json; o=json.load(sys.stdin); print(o["services"]["nginx"].get("image",sys.argv[1]+"-nginx"))' "$PROJECT")"
switched=0
on_error() {
  code=$?
  trap - ERR
  set +e
  echo '部署失败，保留日志并尝试恢复旧镜像。'
  "${C[@]}" logs --tail 60 "$BACKEND" nginx
  if [[ "$switched" -eq 1 && -n "$old_backend" && -n "$old_web" ]]; then
    docker tag "$old_backend" "$backend_image" && docker tag "$old_web" "$web_image" &&
      "${C[@]}" up -d --no-deps --no-build --force-recreate --wait --wait-timeout 300 "$BACKEND" nginx
  fi
  exit "$code"
}
trap on_error ERR
if [[ "$BUILD" -eq 1 ]]; then
  flags=(); [[ "$FULL" -eq 0 ]] || flags+=(--no-cache)
  # 顺序构建，降低小内存服务器的峰值占用。
  "${C[@]}" build "${flags[@]}" "$BACKEND"
  "${C[@]}" build "${flags[@]}" nginx
fi
"${C[@]}" run --rm --no-deps nginx nginx -t
switched=1
"${C[@]}" up -d --no-deps --no-build --wait --wait-timeout 300 "$BACKEND" nginx
# 从入口网络检查前端与 API，避免只验证 Nginx 进程。
docker exec nginx-proxy wget -q -O /dev/null "http://${WEB}/nginx-health"
docker exec nginx-proxy wget -q -O /dev/null "http://${WEB}/"
docker exec nginx-proxy wget -q -O /dev/null "http://${WEB}${HEALTH}"
curl --fail --silent --show-error --retry 6 --retry-delay 3 --retry-all-errors --max-time 20 "https://${DOMAIN}/" >/dev/null
curl --fail --silent --show-error --retry 6 --retry-delay 3 --retry-all-errors --max-time 20 "https://${DOMAIN}${HEALTH}" >/dev/null
git rev-parse HEAD > deploy/.last-success
trap - ERR
echo "部署成功：https://${DOMAIN}；数据库未变更。日志：$log"
