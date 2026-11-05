# 学生管理系统前端

基于 Vue 3、TypeScript 和 Vite。应用源码位于 `src/`，业务接口位于 `src/api/endpoints/`。

- `npm ci`：安装锁文件指定的依赖。
- `npm run dev`：启动本地开发服务（接口地址见 `.env.development`）。
- `npm run build`：运行类型检查并生成生产资源。

后端运行配置位于项目根目录 `src/main/resources/application*.yml`。切换环境时请核对 API 地址和登录、Redis、文件存储设置。
