#!/usr/bin/env bash
# 本地裸仓库 + Docker/端口/锁命令桩；不访问真实远程或 Docker，不修改项目工作区。
set -Eeuo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
tmp="$(mktemp -d -t stumanager-deploy-test.XXXXXX)"
[[ "$tmp" == */stumanager-deploy-test.* ]] || exit 1
trap 'rm -rf -- "$tmp"' EXIT
export DEPLOY_TEST_LOG="$tmp/docker.log"
export DEPLOY_TEST_FAIL_ONCE="$tmp/fail-once"
export DEPLOY_TEST_PREFLIGHT_FAIL="$tmp/preflight-fail"
export DEPLOY_TEST_PORT_BUSY="$tmp/port-busy"
mkdir -p "$tmp/bin" "$tmp/seed"
cat > "$tmp/bin/docker" <<'MOCK'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$DEPLOY_TEST_LOG"
if [[ "$1" == inspect ]]; then
  if [[ "$3" == '{{.State.Running}}' ]]; then echo false; else echo "old-image-$4"; fi
fi
if [[ "$1" == compose && " $* " == *' run --rm --no-deps nginx nginx -t '* && -f "$DEPLOY_TEST_PREFLIGHT_FAIL" ]]; then exit 1; fi
if [[ "$1" == compose && " $* " == *' up -d '* && -f "$DEPLOY_TEST_FAIL_ONCE" ]]; then
  rm -- "$DEPLOY_TEST_FAIL_ONCE"
  exit 1
fi
exit 0
MOCK
cat > "$tmp/bin/ss" <<'MOCK'
#!/usr/bin/env bash
[[ ! -f "$DEPLOY_TEST_PORT_BUSY" ]] || echo LISTEN
exit 0
MOCK
cat > "$tmp/bin/flock" <<'MOCK'
#!/usr/bin/env bash
# Windows Git Bash 无 flock；只替代锁系统调用，不替代 Git/部署分支判断。
exit 0
MOCK
chmod +x "$tmp/bin/"*
export PATH="$tmp/bin:$PATH"
git init -q --bare "$tmp/remote.git"
git init -q -b main "$tmp/seed"
git -C "$tmp/seed" config user.email test@example.invalid
git -C "$tmp/seed" config user.name deploy-test
cp "$root/deploy.sh" "$tmp/seed/deploy.sh"
cp "$root/docker-compose.yml" "$tmp/seed/docker-compose.yml"
cp "$root/.gitattributes" "$tmp/seed/.gitattributes"
printf '.env\ndata/\ncerts/\n' > "$tmp/seed/.gitignore"
git -C "$tmp/seed" add .
git -C "$tmp/seed" commit -qm initial
git -C "$tmp/seed" remote add origin "$tmp/remote.git"
git -C "$tmp/seed" push -qu origin main
git clone -q -b main "$tmp/remote.git" "$tmp/live"
git -C "$tmp/live" config user.email test@example.invalid
git -C "$tmp/live" config user.name deploy-test
mkdir -p "$tmp/live/certs"
touch "$tmp/live/certs/tls.crt" "$tmp/live/certs/tls.key"
cat > "$tmp/live/.env" <<EOF
DB_PASSWORD='test-password'
JASYPT_ENCRYPTOR_PASSWORD='test-jasypt'
DOMAIN=example.invalid
SSL_DIR_HOST=$tmp/live/certs
SSL_CERT_FILE=tls.crt
SSL_KEY_FILE=tls.key
HTTP_PORT=18080
HTTPS_PORT=18443
EOF
run_deploy() { (cd "$tmp/live" && bash deploy.sh "$@") > "$tmp/output.log" 2>&1; }
fail() { cat "$tmp/output.log"; echo "FAIL: $*" >&2; exit 1; }
: > "$DEPLOY_TEST_LOG"
run_deploy || fail 'no-update deployment failed'
grep -q 'build --pull backend nginx' "$DEPLOY_TEST_LOG" || fail 'not building both services'
grep -q 'up -d --no-build --force-recreate --wait --wait-timeout 300 backend nginx' "$DEPLOY_TEST_LOG" || fail 'not updating both services'
if grep -q -- --remove-orphans "$DEPLOY_TEST_LOG"; then fail 'must not remove other services'; fi
echo 'PASS: no remote changes still builds and deploys both services'
: > "$DEPLOY_TEST_LOG"
run_deploy --skip-build || fail 'explicit unchanged-image restart failed'
if grep -q 'build --pull' "$DEPLOY_TEST_LOG"; then fail 'skip-build still builds'; fi
echo 'PASS: explicit skip-build works only for unchanged remote revision'

# 确认拉取后使用的是新脚本，而不是已在内存中解析的旧脚本。
printf '\ninfo REMOTE_SCRIPT_EXECUTED\n' >> "$tmp/seed/deploy.sh"
git -C "$tmp/seed" add deploy.sh
git -C "$tmp/seed" commit -qm update
git -C "$tmp/seed" push -q origin main
: > "$DEPLOY_TEST_LOG"
if run_deploy --skip-build; then fail 'skip-build accepted new remote code'; fi
[[ ! -s "$DEPLOY_TEST_LOG" ]] || fail 'Docker ran before stale-build rejection'
run_deploy || fail 'fast-forward deployment failed'
[[ "$(git -C "$tmp/live" rev-parse HEAD)" == "$(git -C "$tmp/seed" rev-parse HEAD)" ]] || fail 'remote not pulled'
grep -q REMOTE_SCRIPT_EXECUTED "$tmp/output.log" || fail 'new script not re-executed'
echo 'PASS: safely pulls remote update and re-executes new script'

printf '# local change\n' >> "$tmp/live/docker-compose.yml"
: > "$DEPLOY_TEST_LOG"
if run_deploy; then fail 'dirty tree accepted'; fi
[[ ! -s "$DEPLOY_TEST_LOG" ]] || fail 'Docker ran with dirty tree'
git -C "$tmp/live" restore docker-compose.yml
echo 'PASS: local edits stop before Docker'

touch "$DEPLOY_TEST_PORT_BUSY"
if run_deploy; then fail 'occupied entry ports accepted'; fi
rm -- "$DEPLOY_TEST_PORT_BUSY"
echo 'PASS: occupied external Nginx ports are not hijacked'

touch "$DEPLOY_TEST_PREFLIGHT_FAIL"
: > "$DEPLOY_TEST_LOG"
if run_deploy; then fail 'bad Nginx config accepted'; fi
if grep -q ' up -d ' "$DEPLOY_TEST_LOG"; then fail 'containers changed before Nginx validation'; fi
rm -- "$DEPLOY_TEST_PREFLIGHT_FAIL"
echo 'PASS: invalid Nginx configuration never replaces running containers'

touch "$DEPLOY_TEST_FAIL_ONCE"
: > "$DEPLOY_TEST_LOG"
if run_deploy; then fail 'failed release returned success'; fi
grep -q 'image tag old-image-stumanager-backend stumanager-backend:latest' "$DEPLOY_TEST_LOG" || fail 'backend not rolled back'
grep -q 'image tag old-image-stumanager-nginx stumanager-nginx:latest' "$DEPLOY_TEST_LOG" || fail 'nginx not rolled back'
[[ "$(grep -c ' up -d ' "$DEPLOY_TEST_LOG")" -eq 2 ]] || fail 'rollback did not restart both services'
echo 'PASS: unhealthy release attempts restoration of both images and returns failure'

# 本地领先/分叉都必须拒绝，不能静默部署未在远程的提交。
printf 'ahead\n' > "$tmp/live/local.txt"
git -C "$tmp/live" add local.txt
git -C "$tmp/live" commit -qm local-ahead
: > "$DEPLOY_TEST_LOG"
if run_deploy; then fail 'local-ahead branch accepted'; fi
[[ ! -s "$DEPLOY_TEST_LOG" ]] || fail 'Docker ran for local-ahead branch'
printf 'remote\n' > "$tmp/seed/remote.txt"
git -C "$tmp/seed" add remote.txt
git -C "$tmp/seed" commit -qm remote-diverged
git -C "$tmp/seed" push -q origin main
if run_deploy; then fail 'diverged branch accepted'; fi
echo 'PASS: local-ahead and diverged branches require manual resolution'
