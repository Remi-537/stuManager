/**
 * 低运动偏好。
 *
 * `prefers-reduced-motion: reduce` 时：
 *   - CSS 侧由 tokens.css / reset.css 把位移与缩放归零（保留不透明度与颜色反馈）；
 *   - JS 侧（如需要按策略跳过入场动画）用本 composable 判断。
 *
 * 来源：H1 / WCAG 2.2 SC 2.3.3（动画交互）；
 *       具体"温和替代"策略（去位移、留不透明度）为本项目 House Style。
 */
import { readonly, ref, type Ref } from 'vue'

const MEDIA_QUERY = '(prefers-reduced-motion: reduce)'

const prefersReducedMotion = ref(false)
let initialized = false

function init(): void {
  if (initialized) return
  initialized = true
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return
  const mql = window.matchMedia(MEDIA_QUERY)
  prefersReducedMotion.value = mql.matches
  mql.addEventListener('change', (event) => {
    prefersReducedMotion.value = event.matches
  })
}

export function useReducedMotion(): Readonly<Ref<boolean>> {
  init()
  return readonly(prefersReducedMotion)
}
