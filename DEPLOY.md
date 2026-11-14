# stuManager 部署与重新部署教程

> 适用服务器：当前生产服务器  
> 项目根目录：`/root/stuManager`  
> 访问地址：<https://stu.xinsheng139.site>  
> 统一入口 Nginx：`/root/nginx`

## 1. 架构与目录

```text
Internet
  └─ nginx-proxy (80/443, /root/nginx)
       └─ stu.xinsheng139.site
            ├─ /var/www/stumanager      = /root/stuManager/stuManager/dist
            └─ /api/                    -> stumanager-backend:8089
                                           └─ mysql:3306 / redis:6379
```

| 组件 | 位置/容器 | 说明 |
|---|---|---|
| 前端源码 | `/root/stuManager/stuManager` | Vue + Vite |
| 前端构建产物 | `/root/stuManager/stuManager/dist` | 由统一入口 Nginx 挂载 |
| 后端源码 | `/root/stuManager` | Spring Boot |
| 后端容器 | `stumanager-backend` | 端口 `8089`，context-path `/api` |
| 统一入口 | `nginx-proxy` | 占用宿主机 `80/443` |
| 数据库 | `mysql` 容器 | 数据库 `stuwork_manager_test` |
| 缓存 | `redis` 容器 | 无密码 |

---

## 2. 首次部署

### 2.1 前置条件

服务器需要：

- Docker Engine 24+
- Docker Compose v2
- Node.js 20+（仅构建前端）
- 可用的 `shared-network`
- 运行中的 `mysql`、`redis` 容器
- 域名 `stu.xinsheng139.site` 解析到服务器公网 IP
- `stu.xinsheng139.site` 的证书

检查：

```bash
docker --version
docker compose version
node -v
npm -v
```

创建共享网络（已存在则跳过）：

```bash
docker network create shared-network
```

当前服务器的 MySQL/Redis 由 xinsheng 的通用容器提供：

```bash
cd /root/xinsheng
docker compose -p xinsheng up -d mysql redis
```

### 2.2 配置 `.env`

```bash
cd /root/stuManager
cp .env.example .env
chmod 600 .env
```

至少确认以下配置：

| 变量 | 当前值示例 | 说明 |
|---|---|---|
| `APP_PORT` | `8089` | 宿主机调试端口 |
| `DB_HOST` | `mysql` | 使用 shared-network 内的通用 MySQL |
| `DB_PORT` | `3306` | |
| `DB_NAME` | `stuwork_manager_test` | 当前生产库 |
| `DB_USERNAME` | `root` | |
| `DB_PASSWORD` | `<数据库密码>` | 不要提交到 Git |
| `REDIS_HOST` | `redis` | 使用 shared-network 内的通用 Redis |
| `REDIS_PORT` | `6379` | |
| `REDIS_PASSWORD` | 空 | 当前 Redis 无密码 |
| `REDIS_DATABASE` | `0` | |
| `APP_REDIS_ENABLED` | `true` | |
| `JASYPT_ENCRYPTOR_PASSWORD` | `<强随机串>` | 必须保存好 |

> `.env` 已被 Git 忽略，不会提交。
> 如果 MySQL/Redis 不在容器网络内，`DB_HOST`/`REDIS_HOST` 可改为 `host.docker.internal`，并保留 `docker-compose.yml` 里的 `extra_hosts`。

### 2.3 构建前端

```bash
cd /root/stuManager/stuManager
npm ci --registry=https://registry.npmmirror.com
npm run build
```

生成：

```text
/root/stuManager/stuManager/dist
```

生产接口前缀由 `.env.production` 控制：

```text
VITE_API_BASE=/api
```

### 2.4 部署后端

```bash
cd /root/stuManager
./deploy.sh
```

脚本会：

1. 构建 `stumanager-backend:latest` 镜像
2. 启动/重建 `/root/stuManager/docker-compose.yml` 中的 `backend`
3. 等待健康检查通过

首次部署且数据库为空时，才考虑：

```bash
./deploy.sh --init-db
```

> 注意：`src/main/resources/db/init-full.sql` 固定创建 `stuwork_manager`，
> 当前 `.env` 的 `DB_NAME` 是 `stuwork_manager_test`，脚本会给出警告。
> 当前数据库已初始化，日常重新部署不要加 `--init-db`。

### 2.5 统一入口 Nginx

入口配置位于 `/root/nginx`：

```text
/root/nginx/
├── docker-compose.yml
├── nginx.conf
├── conf.d/
│   ├── 00-common.conf
│   ├── xinsheng.conf
│   └── stumanager.conf
└── SSL/
```

`conf.d/stumanager.conf` 的关键内容：

```nginx
server_name stu.xinsheng139.site;
root /var/www/stumanager;

location /api/ {
    proxy_pass http://stumanager-backend:8089;
}

location / {
    try_files $uri $uri/ /index.html;
}
```

启动/重载：

```bash
cd /root/nginx
docker compose up -d
docker exec nginx-proxy nginx -t
docker exec nginx-proxy nginx -s reload
```

> **不要运行 `/root/stuManager/deploy-nginx.sh`**。
> 它会启动独立的 `stumanager-nginx` 并尝试占用 `80/443`，和当前的 `nginx-proxy` 冲突。

### 2.6 DNS 与证书

DNS 需要：

```text
stu.xinsheng139.site  A  49.235.108.240
```

证书文件：

```text
/root/nginx/SSL/stu.xinsheng139.site.crt
/root/nginx/SSL/stu.xinsheng139.site.key
```

当前使用 TrustAsia DV 证书，有效期至 `2027-02-10`。

更换证书后：

```bash
chmod 600 /root/nginx/SSL/stu.xinsheng139.site.key
docker exec nginx-proxy nginx -t
docker exec nginx-proxy nginx -s reload
```

> HTTP-01 续期需要公网 `80` 端口开放；当前 80/443 已放行。

### 2.7 验证

```bash
curl -sS -o /dev/null -w '前端 %{http_code}\n' https://stu.xinsheng139.site/
curl -sS -w '\n后端 %{http_code}\n' https://stu.xinsheng139.site/api/actuator/health

docker ps --format 'table {{.Names}}\t{{.Status}}' \
  | grep -E 'nginx-proxy|stumanager-backend|mysql|redis'
```

预期：

```text
前端 200
后端 200
{"groups":["liveness","readiness"],"status":"UP"}
```

### 2.8 微信小程序

小程序不在服务器上“部署”，而是通过微信开发者工具上传：

1. `stuManager-WechatApp/miniprogram/config.ts`：

   ```ts
   export const API_BASE_URL = 'https://stu.xinsheng139.site/api'
   ```

2. 微信公众平台 → 开发管理 → 开发设置 → 服务器域名：
   - `request` 合法域名：`https://stu.xinsheng139.site`
   - `uploadFile` 合法域名：`https://stu.xinsheng139.site`

3. 在微信开发者工具中重新编译，上传体验版/正式版。

---

## 3. 日常重新部署

### 3.1 只改前端

```bash
cd /root/stuManager/stuManager

# 依赖有变化时执行
npm ci --registry=https://registry.npmmirror.com

npm run build
```

构建产物直接更新到 `dist`。正常情况下不需要重启入口 Nginx。

如果页面仍是旧内容，重新挂载并强制刷新：

```bash
docker compose -f /root/nginx/docker-compose.yml up -d --force-recreate nginx
```

然后浏览器 `Ctrl + F5`。

### 3.2 只改后端

```bash
cd /root/stuManager
./deploy.sh
```

只重启、不重新构建镜像：

```bash
./deploy.sh --skip-build
```

如果只改了 `.env`：

```bash
docker compose --env-file .env up -d --force-recreate backend
```

查看日志：

```bash
docker logs -f --tail=200 stumanager-backend
```

### 3.3 前后端一起重新部署

推荐顺序：

```bash
# 1. 前端
cd /root/stuManager/stuManager
npm run build

# 2. 后端
cd /root/stuManager
./deploy.sh

# 3. 入口 Nginx 重新挂载前端（页面没更新时执行）
docker compose -f /root/nginx/docker-compose.yml up -d --force-recreate nginx

# 4. 验证
curl -sS -o /dev/null -w '前端 %{http_code}\n' https://stu.xinsheng139.site/
curl -sS -w '\n后端 %{http_code}\n' https://stu.xinsheng139.site/api/actuator/health
```

### 3.4 只改 Nginx 配置或证书

```bash
docker exec nginx-proxy nginx -t
docker exec nginx-proxy nginx -s reload
```

如果修改了 `/root/nginx/docker-compose.yml` 的挂载/端口：

```bash
docker compose -f /root/nginx/docker-compose.yml up -d
```

---

## 4. 常用命令

```bash
# 查看所有相关容器
docker ps --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}' \
  | grep -E 'nginx-proxy|stumanager-backend|mysql|redis'

# 入口 Nginx 日志
docker logs -f --tail=100 nginx-proxy

# 后端日志
docker logs -f --tail=200 stumanager-backend

# 后端健康检查
curl -sS https://stu.xinsheng139.site/api/actuator/health

# 进入后端容器
docker exec -it stumanager-backend sh

# 查看后端挂载
docker inspect stumanager-backend \
  --format '{{range .Mounts}}{{println .Source "->" .Destination}}{{end}}'
```

---

## 5. 故障排查

| 现象 | 排查 |
|---|---|
| 502 Bad Gateway | `stumanager-backend` 是否 healthy；`docker logs --tail=200 stumanager-backend` |
| 前端 404 | `dist` 是否存在；`/root/nginx/docker-compose.yml` 是否挂载到 `/var/www/stumanager` |
| 页面还是旧版本 | 浏览器强刷；`docker compose -f /root/nginx/docker-compose.yml up -d --force-recreate nginx` |
| `DNS_PROBE_FINISHED_NXDOMAIN` | 检查是否误用了 `stu.xinsheng139.com`；正确域名是 `stu.xinsheng139.site` |
| 接口 404 | 确认 `API_BASE_URL=https://stu.xinsheng139.site/api`；后端 context-path 是 `/api` |
| 上传 413 | 入口 Nginx 的 `client_max_body_size` 是 `50m`；后端单文件上限以配置为准 |
| 证书不受信任 | 检查 `/root/nginx/SSL/stu.xinsheng139.site.crt` 是否为正式证书；`openssl x509 -noout -issuer -dates -in ...` |
| `shared-network` 不存在 | `docker network create shared-network` |
| `--init-db` 警告库名不一致 | `init-full.sql` 固定 `stuwork_manager`，当前 `DB_NAME=stuwork_manager_test`，不要随意执行 |
| 80/443 被占用 | 检查是否误运行 `deploy-nginx.sh`；当前只允许 `nginx-proxy` 占用 |

---

## 6. 注意事项

1. **不要运行 `deploy-nginx.sh` / `docker-compose.nginx.yml`**  
   它们是独立 Nginx 方案，会占用 80/443，和 `/root/nginx` 统一入口冲突。

2. **`.env` 和证书私钥不要提交到 Git**  
   它们包含数据库密码、Jasypt 口令和证书私钥。

3. **前端构建后是否重启 Nginx**  
   通常不需要；如果 `dist` 目录被重新创建导致挂载失效，执行 `--force-recreate nginx`。

4. **后端 8089 端口**  
   当前仍映射到宿主机，方便调试；确认不再需要外部直连后，可以改为只监听 `127.0.0.1` 或去掉映射。

5. **证书续期**  
   当前 TrustAsia 证书有效期至 `2027-02-10`。续期后替换 `/root/nginx/SSL` 下两个文件，执行 `nginx -t` 和 `nginx -s reload`。

6. **数据库初始化**  
   日常部署不要执行 `--init-db`；只有数据库为空或确认需要执行初始化 SQL 时才使用。
