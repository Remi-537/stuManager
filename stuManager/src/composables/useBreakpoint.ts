/**
 * 响应式断点。
 *
 * 单一来源：`@/styles/tokens` 的 breakpoint。模块级单例，多次调用共享同一批监听器。
 *
 * 语义（与设计基线 §6 一致）：
 *   - isDesktop  ≥1280px 侧栏常驻展开
 *   - isTablet   ≥1024px 侧栏收起为图标栏
 *   - isNarrow   ≥768px  抽屉（无底部导航）
 *   - isMobile   <768px  抽屉 + 底部导航
 */
import { readonly, ref, type Ref } from 'vue'

import { breakpoint } from '@/styles/tokens'

interface BreakpointRefs {
  isDesktop: Readonly<Ref<boolean>>
  isTablet: Readonly<Ref<boolean>>
  isNarrow: Readonly<Ref<boolean>>
  isMobile: Readonly<Ref<boolean>>
}

let cache: BreakpointRefs | null = null

function createRefs(): BreakpointRefs {
  const isDesktop = ref(false)
  const isTablet = ref(false)
  const isNarrow = ref(false)
  const isMobile = ref(false)

  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    // 无 matchMedia（极旧环境）时退化为"桌面 + 可见"，保证功能可用
    isDesktop.value = true
    isTablet.value = true
    isNarrow.value = true
    return {
      isDesktop: readonly(isDesktop),
      isTablet: readonly(isTablet),
      isNarrow: readonly(isNarrow),
      isMobile: readonly(isMobile),
    }
  }

  const bind = (query: string, target: Ref<boolean>): void => {
    const mql = window.matchMedia(query)
    target.value = mql.matches
    const onChange = (event: MediaQueryListEvent) => {
      target.value = event.matches
    }
    // addEventListener 在目标浏览器矩阵内均可用；旧 Safari 的 addListener 不做兼容
    mql.addEventListener('change', onChange)
  }

  bind(`(min-width: ${breakpoint.desktop}px)`, isDesktop)
  bind(`(min-width: ${breakpoint.tablet}px)`, isTablet)
  bind(`(min-width: ${breakpoint.narrow}px)`, isNarrow)
  // 移动端：严格小于 narrow
  bind(`(max-width: ${breakpoint.narrow - 1}px)`, isMobile)

  return {
    isDesktop: readonly(isDesktop),
    isTablet: readonly(isTablet),
    isNarrow: readonly(isNarrow),
    isMobile: readonly(isMobile),
  }
}

export function useBreakpoint(): BreakpointRefs {
  cache ??= createRefs()
  return cache
}
