import { gsap } from 'gsap'
import { Flip } from 'gsap/Flip'

gsap.registerPlugin(Flip)

/** 与参考项目一致的减速/落定曲线，避免各页面各写一套。 */
export const EASE = Object.freeze({
  reveal: 'expo.out',
  glide: 'power4.out',
  exit: 'power2.in',
  swap: 'power2.inOut',
  settle: 'back.out(1.6)',
})

const reducedQuery = typeof window !== 'undefined' ? window.matchMedia('(prefers-reduced-motion: reduce)') : null

export function prefersReducedMotion(): boolean {
  return Boolean(reducedQuery?.matches)
}

/** 低动态或页面在后台时，直接给终态。 */
export function motionSkipped(): boolean {
  return prefersReducedMotion() || (typeof document !== 'undefined' && document.hidden)
}

/** 等两帧合成后再起播，避开首次栅格化那一帧。 */
export function afterTwoFrames(fn: () => void): void {
  requestAnimationFrame(() => requestAnimationFrame(fn))
}

/** 把指针坐标写到容器自身，供光斑层读取。 */
export function trackGlow(event: PointerEvent): void {
  const el = event.currentTarget as HTMLElement
  const rect = el.getBoundingClientRect()
  el.style.setProperty('--px', `${event.clientX - rect.left}px`)
  el.style.setProperty('--py', `${event.clientY - rect.top}px`)
}

/** 常驻帧循环：页面隐藏或元素离开视口时停帧。 */
export function createFrameLoop(step: (dt: number, t: number) => void) {
  let target: Element | null = null
  let offscreen = false
  let frames = 0
  let running = false
  let last = 0
  let time = 0
  let warned = false

  const run = (force: boolean) => {
    if (document.hidden && !force) {
      last = 0
      return
    }
    if (target && (offscreen || frames++ % 20 === 0)) {
      const r = target.getBoundingClientRect()
      offscreen = r.width === 0 || r.bottom < 0 || r.top > window.innerHeight
    }
    if (offscreen && !force) {
      last = 0
      return
    }
    const now = performance.now()
    const dt = last ? Math.max(0, Math.min(1 / 30, (now - last) / 1000)) : 1 / 60
    last = now
    time += dt
    try {
      step(dt, time)
    } catch (error) {
      if (!warned) {
        warned = true
        console.error(error)
      }
    }
  }

  const tick = () => run(false)

  return {
    start(el?: Element | null) {
      if (running) return
      running = true
      last = 0
      target = el ?? null
      gsap.ticker.add(tick)
    },
    stop() {
      running = false
      gsap.ticker.remove(tick)
      target = null
    },
    flush() {
      run(true)
    },
    get time() {
      return time
    },
  }
}

// 基于 scaffold-master（MIT）调整，来源与许可见 stuManager/THIRD-PARTY-NOTICES.md。
export const DUR = Object.freeze({
  press: 0.14,
  release: 0.46,
  hoverIn: 0.34,
  hoverOut: 0.42,
  slide: 0.52,
  pageOut: 0.18,
  pageIn: 0.62,
  overlayIn: 0.42,
  overlayOut: 0.2,
})

export function slideThumb(thumb: HTMLElement | null, target: HTMLElement | null, axis: 'x' | 'y', instant = false) {
  const parent = thumb?.offsetParent as HTMLElement | null
  if (!thumb || !target || !parent) return
  // 用几何差值定位：目标与滑块不必是同一个定位父级。
  // 祖先若正在缩放（弹窗 / 命令面板从触发点展开），包围盒带着缩放比例，需折算回布局像素，
  // 否则首帧量到的位置与宽度偏小，滑块错位直到下次切换才纠正
  const pr = parent.getBoundingClientRect()
  const tr = target.getBoundingClientRect()
  const sx = parent.offsetWidth ? pr.width / parent.offsetWidth : 1
  const sy = parent.offsetHeight ? pr.height / parent.offsetHeight : 1
  const kx = sx > 0.01 ? sx : 1
  const ky = sy > 0.01 ? sy : 1
  const props = axis === 'y'
    ? { y: (tr.top - pr.top) / ky - parent.clientTop + parent.scrollTop, height: tr.height / ky }
    : { x: (tr.left - pr.left) / kx - parent.clientLeft + parent.scrollLeft, width: tr.width / kx }
  if (instant || motionSkipped()) {
    gsap.set(thumb, props)
    return
  }
  gsap.to(thumb, { ...props, duration: DUR.slide, ease: EASE.glide, overwrite: true })
}

export function floatBarEnter(el: Element, done: () => void) {
  if (motionSkipped()) return done()
  gsap.fromTo(el, { y: 40, opacity: 0, scale: 0.96 }, { y: 0, opacity: 1, scale: 1, duration: 0.56, ease: EASE.settle, clearProps: 'transform', onComplete: done })
}
export function floatBarLeave(el: Element, done: () => void) {
  if (motionSkipped()) return done()
  gsap.to(el, { y: 30, opacity: 0, duration: 0.22, ease: EASE.exit, onComplete: done })
}

/* ── 主按钮涟漪：从真正被点到的位置化开（放 Discharge），键盘触发落回中心 ── */
export function revealRows(rows: ArrayLike<Element>) {
  if (motionSkipped() || !rows.length) return
  const list = Array.from(rows).slice(0, 14)
  gsap.fromTo(list, { opacity: 0, y: 6 }, { opacity: 1, y: 0, duration: 0.5, ease: EASE.reveal, stagger: { each: 0.025, from: 'start' }, clearProps: 'opacity,transform' })
}

export function revealCascade(container: Element | null, selector = ':scope > *', gap = 0.075) {
  if (!container || motionSkipped()) return
  const items = Array.from(container.querySelectorAll(selector)).slice(0, 18)
  if (!items.length) return
  gsap.fromTo(items, { opacity: 0, y: 10 }, {
    opacity: 1, y: 0, duration: 0.56, ease: EASE.reveal, stagger: { each: gap, from: 'start' }, clearProps: 'opacity,transform', overwrite: 'auto',
  })
}


const pageTimelines = new WeakMap<Element, gsap.core.Timeline>()

export function cancelPageMotion(element: Element): void {
  pageTimelines.get(element)?.kill()
  pageTimelines.delete(element)
  gsap.set([element, ...element.querySelectorAll('.reveal, .bento')], { clearProps: 'opacity,transform' })
}

export function pageEnter(element: Element, done: () => void): void {
  if (motionSkipped()) {
    done()
    return
  }
  const items = element.querySelectorAll('.reveal')
  const cards = element.querySelectorAll('.bento')
  const timeline = gsap.timeline({ onComplete: () => {
    pageTimelines.delete(element)
    done()
  } })
  pageTimelines.set(element, timeline)
  timeline.fromTo(element, { scale: 0.994 }, {
    scale: 1, duration: DUR.pageIn, ease: EASE.glide, clearProps: 'transform',
  }, 0)
  if (items.length) timeline.fromTo(items, { opacity: 0, y: 12 }, {
    opacity: 1, y: 0, duration: DUR.pageIn, ease: EASE.reveal,
    stagger: 0.05, clearProps: 'opacity,transform',
  }, 0.04)
  if (cards.length) timeline.fromTo(cards, { opacity: 0, y: 18 }, {
    opacity: 1, y: 0, duration: 0.72, ease: EASE.reveal,
    stagger: { each: 0.045, from: 'center' }, clearProps: 'opacity,transform',
  }, 0.1)
}

export function pageLeave(element: Element, done: () => void): void {
  cancelPageMotion(element)
  if (motionSkipped()) {
    setTimeout(done, 0)
    return
  }
  const timeline = gsap.timeline({ onComplete: () => {
    pageTimelines.delete(element)
    done()
  } })
  pageTimelines.set(element, timeline)
  timeline.to(element, { opacity: 0, scale: 0.988, duration: DUR.pageOut, ease: EASE.exit })
}

export function playShellEntrance(element: HTMLElement): gsap.core.Timeline | undefined {
  if (motionSkipped()) return
  const brand = element.querySelectorAll('.sidebar__brand')
  const groups = element.querySelectorAll('.sidebar__section')
  const actions = element.querySelectorAll('.topbar > :not(.top-progress)')
  const timeline = gsap.timeline()
  if (brand.length) timeline.fromTo(brand, { opacity: 0, y: 8 }, {
    opacity: 1, y: 0, duration: 0.6, ease: EASE.reveal, clearProps: 'opacity,transform',
  }, 0)
  if (groups.length) timeline.fromTo(groups, { opacity: 0, y: 8 }, {
    opacity: 1, y: 0, duration: 0.6, ease: EASE.reveal, stagger: 0.06, clearProps: 'opacity,transform',
  }, 0.08)
  if (actions.length) timeline.fromTo(actions, { opacity: 0, y: 8 }, {
    opacity: 1, y: 0, duration: 0.5, ease: EASE.reveal, stagger: 0.04, clearProps: 'opacity,transform',
  }, 0.14)
  return timeline
}

export function bezierAt(p0: number, p1: number, p2: number, p3: number, u: number) {
  const m = 1 - u
  return m * m * m * p0 + 3 * m * m * u * p1 + 3 * m * u * u * p2 + u * u * u * p3
}

export async function flipLayout(targets: Element[], change: () => Promise<void>): Promise<void> {
  if (!targets.length || motionSkipped()) {
    await change()
    return
  }
  const state = Flip.getState(targets)
  await change()
  Flip.from(state, { duration: 0.62, ease: EASE.glide, nested: true, prune: true, simple: true })
}

const PRESSABLE = '.btn, .nav-link, .segmented button'

let pressInstalled = false

export function installPressFeedback() {
  if (pressInstalled || typeof window === 'undefined') return
  pressInstalled = true
  const pressed = new Set<Element>()

  const release = () => {
    pressed.forEach(el => gsap.to(el, { scale: 1, duration: DUR.release, ease: EASE.settle, overwrite: 'auto', clearProps: 'scale' }))
    pressed.clear()
  }

  document.addEventListener('pointerdown', (event) => {
    if (motionSkipped() || event.button !== 0) return
    const el = (event.target as Element | null)?.closest(PRESSABLE)
    if (!el || (el as HTMLButtonElement).disabled) return
    pressed.add(el)
    gsap.to(el, { scale: 0.955, duration: DUR.press, ease: 'power2.out', overwrite: 'auto' })
  }, { passive: true })
  window.addEventListener('pointerup', release, { passive: true })
  window.addEventListener('pointercancel', release, { passive: true })
}

/* ── 悬停抬起：只给可点的卡片（hover 写 y，press 写 scale，两条通道互不覆盖） ── */
let hoverInstalled = false

export function installHoverLift() {
  if (hoverInstalled || typeof window === 'undefined') return
  if (!window.matchMedia('(hover: hover)').matches) return
  hoverInstalled = true
  const SELECTOR = '.card--interactive, .dashboard__shortcut'
  document.addEventListener('pointerover', (event) => {
    if (motionSkipped()) return
    const el = (event.target as Element | null)?.closest(SELECTOR)
    if (!el || el.contains(event.relatedTarget as Node | null)) return
    gsap.to(el, { y: -3, duration: DUR.hoverIn, ease: EASE.glide, overwrite: 'auto' })
  })
  document.addEventListener('pointerout', (event) => {
    const el = (event.target as Element | null)?.closest(SELECTOR)
    if (!el || el.contains(event.relatedTarget as Node | null)) return
    gsap.to(el, { y: 0, duration: DUR.hoverOut, ease: EASE.settle, overwrite: 'auto', clearProps: 'y' })
  })
}

let rippleInstalled = false
export function installRipple() {
  if (rippleInstalled || typeof window === 'undefined') return
  rippleInstalled = true
  const fire = (button: HTMLElement, x?: number, y?: number) => {
    if (motionSkipped()) return
    const rect = button.getBoundingClientRect()
    const px = x === undefined ? rect.width / 2 : x - rect.left
    const py = y === undefined ? rect.height / 2 : y - rect.top
    const radius = Math.max(
      Math.hypot(px, py), Math.hypot(rect.width - px, py),
      Math.hypot(px, rect.height - py), Math.hypot(rect.width - px, rect.height - py),
    )
    let clip = button.querySelector<HTMLElement>(':scope > .ripple-clip')
    if (!clip) {
      clip = document.createElement('span')
      clip.className = 'ripple-clip'
      clip.setAttribute('aria-hidden', 'true')
      button.appendChild(clip)
    }
    const dot = document.createElement('span')
    dot.className = 'ripple-dot'
    clip.appendChild(dot)
    gsap.set(dot, { left: px, top: py, xPercent: -50, yPercent: -50, width: 20, height: 20 })
    gsap.timeline({ onComplete: () => dot.remove() })
      .to(dot, { scale: (radius * 2.2) / 20, duration: 0.62, ease: EASE.reveal }, 0)
      .to(dot, { opacity: 0, duration: 0.42, ease: 'power1.out' }, 0.2)
  }
  document.addEventListener('pointerdown', (event) => {
    if (event.button !== 0) return
    const button = (event.target as Element | null)?.closest<HTMLElement>('.btn--primary, .btn--danger')
    if (button && !(button as HTMLButtonElement).disabled) fire(button, event.clientX, event.clientY)
  }, { passive: true })
  document.addEventListener('keydown', (event) => {
    if (event.repeat || (event.key !== 'Enter' && event.key !== ' ')) return
    const button = (event.target as Element | null)?.closest<HTMLElement>('.btn--primary, .btn--danger')
    if (button && !(button as HTMLButtonElement).disabled) fire(button)
  })
}

export function drawPath(path: SVGPathElement | null, area?: SVGPathElement | null) {
  if (!path) return
  if (motionSkipped()) return
  const length = path.getTotalLength()
  gsap.fromTo(path, { strokeDasharray: length, strokeDashoffset: length }, {
    strokeDashoffset: 0, duration: 1.1, ease: EASE.swap, clearProps: 'strokeDasharray,strokeDashoffset',
  })
  if (area) gsap.fromTo(area, { opacity: 0 }, { opacity: 1, duration: 0.8, delay: 0.5, ease: 'power1.out' })
}

/* ── 关系图与常驻动画的物理底座 ──────────────────────────────── */

/** 弹簧状态：x 当前值，v 速度 */
export interface SpringState { x: number; v: number }
export const springOf = (x: number): SpringState => ({ x, v: 0 })

/** 临界阻尼弹簧：每帧把 state 推向 target，返回新值。k 越大越硬（62 ≈ 0.5s 落定） */
export function spring(state: SpringState, target: number, dt: number, k = 62) {
  const c = 2 * Math.sqrt(k)
  state.v += (-k * (state.x - target) - c * state.v) * dt
  state.x += state.v * dt
  return state.x
}


export { gsap }
