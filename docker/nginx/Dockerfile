# 前端随 Nginx 镜像一起构建，不依赖服务器的 Node/npm 或宿主机 dist 挂载。
FROM node:24-alpine AS web-build
WORKDIR /build
COPY stuManager/package.json stuManager/package-lock.json ./
RUN npm ci
COPY stuManager/ ./
RUN npm run build

# 1.28 支持开源 upstream resolve，后端重建换 IP 后自动刷新 DNS。
FROM nginx:1.31.8-alpine
COPY --from=web-build /build/dist/ /usr/share/nginx/html/
COPY docker/nginx/nginx.conf.template /etc/nginx/templates/nginx.conf.template
