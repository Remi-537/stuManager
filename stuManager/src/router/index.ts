/**
 * 路由实例。
 *
 * 【hash 模式】使用 createWebHashHistory：
 *   - 生产由外部静态服务托管，仓库内**没有** SPA 回退（后端无静态资源转发控制器），
 *     hash 模式无需任何服务端 rewrite 即可正确刷新；
 *   - 与旧前端（/#/login）一致，历史书签与自动化脚本可平滑迁移；
 *   - 与后端 context-path（/api-dev、/api）天然不冲突。
 *
 * 守卫在 main.ts 中通过 registerGuard(router) 注册（需要 pinia 已就绪）。
 */
import { createRouter, createWebHashHistory } from 'vue-router'

import { routes } from './routes'

export const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior(_to, _from, savedPosition) {
    // 与浏览器前进/后退一致：有历史位置则还原，否则回到顶部
    return savedPosition ?? { top: 0 }
  },
})
