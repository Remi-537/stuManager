#!/usr/bin/env bash
# 无构建发布：直接用现有镜像重建容器，等同于 deploy.sh --skip-build。
set -Eeuo pipefail
exec bash "$(dirname "$0")/deploy.sh" --skip-build "$@"
