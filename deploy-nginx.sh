#!/usr/bin/env bash
# 旧入口兼容：后端、前端、Nginx 已统一由 deploy.sh 部署。
set -Eeuo pipefail
exec bash "$(dirname "$0")/deploy.sh" "$@"
