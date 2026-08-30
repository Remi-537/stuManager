# 学工管理系统 · 前端

Vue 3 + Vite + Element Plus + Pinia + Axios（按 01-架构设计文档 L92 约定栈）。

## 功能（全部对接已有后端接口）

| 页面 | 对接接口 |
|---|---|
| 登录 / 注册 | POST /api/auth/login、/api/auth/register |
| 用户管理 | GET /api/system/user/list、POST /api/system/user/{id}/roles |
| 角色管理 | GET /api/system/role/list、POST、PUT /{id}、DELETE /{id} |
| 学院管理 | GET /api/edu/college/page、POST、PUT /{id}、DELETE /{id} |
| 专业管理 | GET /api/edu/major/page、POST、PUT /{id}、DELETE /{id} |
| 班级管理 | GET /api/edu/class/page、POST、PUT /{id}、DELETE /{id} |
| 菜单权限 | GET /api/system/menu/tree、GET/PUT /api/system/menu/role-menu/{roleId} |
| 顶栏 | POST /api/auth/logout、GET /api/auth/me |

## 启动

1. 先启动后端（8080）
2. `npm install`
3. `npm run dev` → http://localhost:5173

## 关键配置

- Sa-Token 为 **Cookie 模式**：axios 已开 `withCredentials`，请求自动携带 Cookie
- Vite 代理：`/api` → `http://localhost:8080`（浏览器视角同源，无需后端 CORS）
- 登录态存 Pinia + localStorage，路由守卫校验
