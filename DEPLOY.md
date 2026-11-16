# 统一部署：后端 + Web 前端 + Nginx

现在只使用仓库根目录的 `deploy.sh`、`docker-compose.yml`、`.env`。

- 后端和 Nginx 保持两个容器，但由同一条命令构建、更新、检查健康。
- Web 前端在 Docker 中运行 `npm ci` 和生产构建，然后打入 Nginx 镜像。
- 不再依赖宿主机 Node/npm，不再挂载宿主机 `stuManager/dist`。
- `deploy-nginx.sh` 仅为旧入口兼容包装，运行它也会部署全部服务。
- `docker-compose.nginx.yml` 仅保留空兼容文件，不再包含独立服务配置。
- 不再读取 `docker/nginx/.env`，配置统一迁移至根目录 `.env`。

## 1. 服务器要求

Linux、Git、Docker Engine、Docker Compose v2（建议 2.32+，需支持 `up --wait --wait-timeout`）、
`flock`（util-linux）、`ss`（iproute2）；已有可访问的 MySQL 和 Redis，以及有效的 HTTPS 证书。
脚本会创建不存在的 `shared-network`，但不会安装或修改 MySQL/Redis。

证书、数据库密码和 `.env` 不应提交 Git。密码若包含 `$`、`#` 等特殊字符，使用 Compose 的单引号格式：

```dotenv
DB_PASSWORD='your-real-password'
JASYPT_ENCRYPTOR_PASSWORD='your-existing-jasypt-secret'
```

不要更换已用于加密数据库配置的 Jasypt 口令。

## 2. 一次性迁移现有部署

### 2.1 合并环境配置

保留现有根目录 `.env` 中的数据库、Redis、加密配置，只补充以下内容（按真实证书名调整）：

```dotenv
DOMAIN=stu.xinsheng139.site
HTTP_PORT=80
HTTPS_PORT=443
SSL_DIR_HOST=/root/nginx/SSL
SSL_CERT_FILE=stu.xinsheng139.site.crt
SSL_KEY_FILE=stu.xinsheng139.site.key
CLIENT_MAX_BODY_SIZE=20m
```

- 旧 `SSL_CERT`、`SSL_KEY` 的文件名部分迁移至 `SSL_CERT_FILE`、`SSL_KEY_FILE`。
- 旧 `WEB_ROOT`、`WEB_DIST_HOST`、`BACKEND_HOST`、`BACKEND_PORT` 不再需要配置。
- 仍使用现有数据库；不要将实际生产库名擅自改成示例值。
- 首次全新部署可以 `cp .env.example .env` 后填写；已有环境不能用示例覆盖密码。

### 2.2 检查旧入口的端口占用

**如果 80/443 已由 `/root/nginx` 的统一入口占用，脚本会停止，不会擅自停掉它。**
如果旧入口只服务本项目，可在维护窗口中备份原配置、明确停止原入口后，再启动新统一部署。
如果旧入口还服务其他站点，禁止整体停止：先用其他 `HTTP_PORT`/`HTTPS_PORT` 验证新服务，
再由运维规划域名入口迁移；必要时保留共享入口并为本项目设置独立转发。
直接停止共享 Nginx 会影响其他站点，脚本不会代做这个决定。

旧内置 `stumanager-nginx` 与后端若使用相同 Compose 项目，保持在相同仓库路径执行即可。
若曾指定 `-p`，继续使用相同的 `COMPOSE_PROJECT_NAME`，不要同时创建两个同名容器。

### 2.3 Git 状态

服务器必须是干净的、已设置远程 tracking 的分支。例如检查：

```bash
git status --short
git branch -vv
```

脚本拒绝未提交修改、未跟踪文件、本地领先、分叉及 detached HEAD，不会自动 stash/reset/rebase。
如历史 `chmod` 改动导致工作区不干净，先确认差异确实只有权限位，再人工恢复；不要把所有差异一键丢弃。
统一使用 `bash deploy.sh`，不再依赖服务器临时增加可执行位。

## 3. 日常发布

先将开发改动测试、提交并推送到远程。服务器在仓库根目录执行：

```bash
bash deploy.sh
```

实际流程：

1. 获取部署排他锁，检查工作区及当前分支。
2. `git fetch` 当前分支上游；有新提交则只允许快进合并，随后重新执行新版本部署脚本。
3. 没有新提交也继续构建、更新全部服务，不会因为代码未变化而跳过部署。
4. 验证统一配置、证书文件、端口和数据目录。
5. 构建后端与 Nginx/前端两个镜像；构建失败不会替换运行中的容器。
6. 用新 Nginx 镜像执行 `nginx -t`，确认配置及证书可加载后才切换。
7. 更新两个容器并等待健康；Nginx 等后端健康后启动，动态解析后端容器 IP。
8. 从后端容器验证 Nginx 的 HTTPS -> 后端完整链路，校验证书，不使用 `curl -k`。
9. 失败返回非零；若已有上一版两个镜像，则尝试恢复旧镜像并重新检查健康。

正常发布不要加 `--skip-build`。该选项仅用于无远程更新且确认已有正确镜像的重启场景：

```bash
bash deploy.sh --skip-build
```

远程有新提交时使用 `--skip-build` 会被拒绝，防止拉到新代码却运行旧制品。

> 这是单实例替换发布，不保证零停机。镜像恢复不会回退 `.env`、证书、数据库或 Git HEAD；
> 首次部署没有完整旧镜像时需要人工恢复。从旧宿主机配置/目录挂载架构迁移时，也应保留原配置，不能仅靠镜像恢复旧挂载布局。涉及不兼容数据库变更时，必须先制定备份和兼容迁移方案。

## 4. 数据库初始化和迁移

普通发布**不自动执行数据库迁移**，避免将开发课时脚本中的固定库名用于生产。
升级已有数据库前，人工审核需要的增量 SQL、确认目标库并备份。

只有明确初始化空的 `stuwork_manager` 时才使用：

```bash
bash deploy.sh --init-db
```

脚本通过维护 profile 的 MySQL 客户端执行 `init-full.sql`；当 `DB_NAME` 不匹配时硬停止。
此脚本含基础账号种子，首次初始化后应立即设置管理员安全密码。

## 5. 检查与排障

```bash
docker compose --env-file .env -f docker-compose.yml ps
docker compose --env-file .env -f docker-compose.yml logs -f --tail=100 backend nginx
docker compose --env-file .env -f docker-compose.yml exec -T nginx nginx -t
curl --fail https://stu.xinsheng139.site/api/actuator/health
```

不要将完整 `docker compose config` 输出发送到日志/工单，其中可能包含密码；只需校验时使用 `config --quiet`。
不要再单独对部分配置执行 `--remove-orphans`。

## 6. 本次安全修复验收

```bash
mvn -Dtest=OperationLogAspectTest,AwardReviewQuotaTest,TransportCryptoServiceTest test
node --test scripts/verify/request-retry.cjs
bash scripts/verify/deploy-unified.sh
```

最后一项使用本地临时 Git 仓库和 Docker 命令桩，不连接生产或真实 Docker，验证 Git 同步、
全部服务更新、本地改动/分叉拒绝、配置失败不切换、失败镜像恢复等分支。

真实 MySQL 并发测试默认跳过，不会自动连接开发或生产库。请显式使用隔离 MySQL 测试实例：

```bash
export AWARD_CONCURRENCY_JDBC_URL='jdbc:mysql://127.0.0.1:3306/stumanager_test?useSSL=false&allowPublicKeyRetrieval=true'
export AWARD_CONCURRENCY_DB_USER='test_user'
export AWARD_CONCURRENCY_DB_PASSWORD='test-password'
mvn -Dtest=AwardReviewQuotaMysqlTest test
```

该测试要求测试用户有 CREATE/DROP DATABASE 权限，只创建并删除独有的随机临时库，
不会清理输入 URL 指定的库。两个事务先建立旧的 REPEATABLE READ 快照，再同时终审两个申请；
验证一个名额只能成功一人。

### 历史敏感日志

修复只阻止今后记录，不会自动修改已存在的日志或备份。请在受控维护流程中查验并清理
历史“修改密码”和“新增/修改模型配置”日志中的 `params`，不要将原文复制进工单。
已暴露的密码和 API Key 应轮换；历史备份和日志导出也需按安全保留策略处理。
