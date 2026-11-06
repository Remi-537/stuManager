/**
 * 供 JS 动效使用的时长/曲线镜像；颜色只从 CSS 运行时变量读取。
 *
 * 为什么需要 JS 侧：
 *   - `<Transition>` 的 JS 钩子、WAAPI 调用需要数值时长；
 *   - 断点判断需要数值；
 *   - 修改动效档位时须同步核对 src/styles/tokens.css。
 *
 * 约束：
 *   - 组件不得写裸时长/裸贝塞尔，一律引用这里或 CSS 变量；
 *   - 弹性曲线（springFollow / springSettle）**当前未实现**，见下方注释。
 */

/** 时长（毫秒）。来源：OpenHarmony 公开设计参考（设计层数值档案），标注为 H3。 */
export const duration = {
  /** 简单颜色变化 */
  instant: 100,
  /** 很短动作 */
  short: 150,
  /** 局部列表变化 */
  local: 200,
  /** 短距离运动 */
  move: 250,
  /** 复杂旋转 */
  complex: 300,
  /** 长距离 / 全屏 */
  full: 350,
  /** 首页卡片错峰入场 */
  spring: 420,
  /**
   * "关闭动画"惯用值 —— 仅用于 prefers-reduced-motion 兜底（reset.css），
   * 不是设计时长档位。保留在此是为了让 CSS / JS 两侧 token 名严格一一对应。
   */
  none: 0.01,
} as const

/** 非弹性曲线（CSS 字面量，可直接用于 transition/animation）。 */
export const curve = {
  /** 前后都在视线内的状态变化 */
  standard: 'cubic-bezier(0.2, 0, 0, 1)',
  /** 元素进入视线并在终点稳定 */
  decelerate: 'cubic-bezier(0, 0, 0, 1)',
  /** 元素离开视线 */
  accelerate: 'cubic-bezier(0.3, 0, 1, 1)',
  /** 非手势驱动的弹性入场曲线 */
  spring: 'cubic-bezier(0.34, 1.56, 0.64, 1)',
} as const

/**
 * 弹性曲线（跟手 / 拖拽释放 / 速度继承 / 物理回稳）。
 *
 * **模块 1 不实现**：当前唯一的手势驱动动效候选（窄屏抽屉）按设计用
 * 点击 + Esc 关闭，不做滑动关闭，因此没有跟手/速度继承需求。
 * 按 Skill 要求，CSS 原生没有弹簧模型，弹性一律意味着 JS（motion-v 或手写），
 * 所以这里保留语义位而**不引入依赖、不假装可用**。
 *
 * 触发条件（满足任一再引入 motion-v，并把参数落到这里）：
 *   侧栏拖拽调宽 / 抽屉滑动关闭且需速度继承 / 共享元素转场 / 目标连续变化。
 */
// export const springFollow = { ... }   // 未实现
// export const springSettle = { ... }   // 未实现

/** 位移档位（px）。 */
export const distance = {
  s: 4,
  m: 8,
  l: 16,
} as const

/** 按压缩放。H4（参考项目风格，非任何官方值）。 */
export const scalePress = 0.97

/** 错峰入场步长（ms）。H4。 */
export const staggerStep = 60

/** 视口断点（px），与 layouts / composables/useBreakpoint.ts 的判断保持一致。 */
export const breakpoint = {
  /** ≥1280：侧栏常驻展开 */
  desktop: 1280,
  /** ≥1024：侧栏收起为图标栏 */
  tablet: 1024,
  /** ≥768：抽屉（无底部导航） */
  narrow: 768,
  /** <768：抽屉 + 底部导航；320 为必须支持的最小视口 */
  minimum: 320,
} as const

/** 布局结构尺寸（px），与 tokens.css 保持一致。 */
export const layoutSize = {
  sidebarExpanded: 240,
  sidebarCollapsed: 64,
  topbarHeight: 56,
  bottomNavHeight: 56,
} as const

/**
 * 读取 CSS 变量当前计算值（需要 JS 参与动画时使用，避免数值在两侧重复维护）。
 * 例：`readTokenPx('--duration-move')`
 */
export function readTokenPx(name: string): number {
  if (typeof window === 'undefined') return 0
  const raw = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  if (raw.endsWith('ms')) return Number.parseFloat(raw)
  if (raw.endsWith('s')) return Number.parseFloat(raw) * 1000
  return Number.parseFloat(raw) || 0
}
