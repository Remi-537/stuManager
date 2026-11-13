import { gsap } from 'gsap'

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

export { gsap }
