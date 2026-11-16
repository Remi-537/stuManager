#!/usr/bin/env bash
# 使用本地命令桩验证发布顺序、失败退出与回滚，不操作真实容器。
set -Eeuo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
tmp="$(mktemp -d -t unified-deploy-test.XXXXXX)"
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp/bin" "$tmp/project"
cp "$root/deploy.sh" "$tmp/project/deploy.sh"
printf 'DB_PASSWORD=test\n' > "$tmp/project/.env"
git -C "$tmp/project" init -q
git -C "$tmp/project" -c user.name=test -c user.email=test@example.invalid commit --allow-empty -qm init
export DEPLOY_TEST_LOG="$tmp/commands" DEPLOY_TEST_FAILURE="$tmp/failure"
cat > "$tmp/bin/docker" <<'MOCK'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$DEPLOY_TEST_LOG"
if [[ "$1" == inspect ]]; then
  [[ "$*" != *Health.Status* ]] && echo old-image || echo healthy
fi
if [[ "$*" == *'config --format json'* ]]; then
  echo '{"services":{"backend":{"image":"stumanager-backend:latest"},"nginx":{"image":"stumanager-nginx:latest"}}}'
fi
if [[ -f "$DEPLOY_TEST_FAILURE" ]]; then
  failure="$(cat "$DEPLOY_TEST_FAILURE")"
  if [[ "$failure" == build && "$*" == *'build backend'* || "$failure" == preflight && "$*" == *'run --rm --no-deps nginx nginx -t'* || "$failure" == switch && "$*" == *'up -d --no-deps --no-build --wait'* ]]; then
    rm -f "$DEPLOY_TEST_FAILURE"
    exit 1
  fi
fi
MOCK
cat > "$tmp/bin/curl" <<'MOCK'
#!/usr/bin/env bash
exit 0
MOCK
chmod +x "$tmp/bin/"*
export PATH="$tmp/bin:$PATH"
run() { (cd "$tmp/project" && bash deploy.sh "$@") > "$tmp/output" 2>&1; }
fail() { cat "$tmp/output"; echo "失败：$*" >&2; exit 1; }
: > "$DEPLOY_TEST_LOG"
run || fail '正常发布失败'
if rg -q 'down|DROP DATABASE|up .*mysql|up .*redis' "$DEPLOY_TEST_LOG"; then fail '应用发布操作了基础设施'; fi
for failure in build preflight; do
  : > "$DEPLOY_TEST_LOG"
  echo "$failure" > "$DEPLOY_TEST_FAILURE"
  if run; then fail "$failure 失败未退出"; fi
  if rg -q 'up -d' "$DEPLOY_TEST_LOG"; then fail "$failure 失败后仍切换服务"; fi
done
: > "$DEPLOY_TEST_LOG"
echo switch > "$DEPLOY_TEST_FAILURE"
if run; then fail '切换失败未退出'; fi
rg -q 'tag old-image stumanager-backend:latest' "$DEPLOY_TEST_LOG" || fail '未恢复后端'
rg -q 'tag old-image stumanager-nginx:latest' "$DEPLOY_TEST_LOG" || fail '未恢复前端'
: > "$DEPLOY_TEST_LOG"
run --skip-build || fail '跳过构建失败'
if rg -q 'build backend|build nginx' "$DEPLOY_TEST_LOG"; then fail '未跳过构建'; fi
if run --init-db; then fail '接受了数据库初始化参数'; fi
echo '通过：正常发布、构建失败、配置失败、切换失败回滚、跳过构建、禁止隐式初始化。'
