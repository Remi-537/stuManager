<!-- 基于 scaffold-master（MIT）调整，来源与许可见 stuManager/THIRD-PARTY-NOTICES.md。 -->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AppButton from '@/components/AppButton.vue'
import { gsap, motionSkipped, createFrameLoop, EASE } from '@/composables/motion'
import { useViewportPan } from '@/composables/viewport'
import type { EducationNode } from '@/api/endpoints/edu'

/* ============================================================
   组织架构画布：整齐树布局铺满内容区，四角留给页面放浮动玻璃面板（#tl / #tr / #bl / #br）。
   - 拖拽平移；Ctrl / ⌘ + 滚轮缩放（以指针为中心），普通滚轮平移
   - 连线先画到，节点才点亮（from: start，导 Conduct）
   - 单击选中（节点抬起），双击聚焦居中；方向键在选中节点间移动
   分支颜色取分类色，只用于区分一级分支。
   ============================================================ */
const props = defineProps<{
  tree: EducationNode[]
  selectedId: number | null
}>()
const emit = defineEmits<{ (e: 'select', dept: EducationNode): void }>()

const NODE_W = 196
const NODE_H = 72
const GAP_X = 26
const GAP_Y = 64

const viewport = ref<HTMLElement | null>(null)
const layer = ref<HTMLElement | null>(null)
const collapsed = ref<Set<number>>(new Set())
const fitScale = ref(1)
const minScale = computed(() => Math.min(0.25, fitScale.value))
const maxScale = 2
let fitting = true

const { view, zoomAt, bind: bindViewport, unbind: unbindViewport, onPointerDown, onPointerMove, onPointerUp } = useViewportPan({
  el: () => viewport.value,
  apply: (_v, animate) => {
    fitting = false
    apply(animate)
  },
  exclude: '.org-node, .org-controls, .org-panel',
  wheelPans: false,
  minK: () => minScale.value,
  maxK: maxScale,
})

interface LaidNode { dept: EducationNode; x: number; y: number; depth: number; branch: number; parentId: number | null; hasChildren: boolean }

const layout = computed(() => {
  const nodes: LaidNode[] = []
  let cursor = 0
  const place = (dept: EducationNode, depth: number, branch: number, parentId: number | null): number => {
    const kids = collapsed.value.has(dept.id) ? [] : (dept.children ?? [])
    let x: number
    if (!kids.length) {
      x = cursor
      cursor += NODE_W + GAP_X
    } else {
      const xs = kids.map((child, i) => place(child, depth + 1, depth === 0 ? i : branch, dept.id))
      x = (xs[0] + xs[xs.length - 1]) / 2
    }
    nodes.push({ dept, x, y: depth * (NODE_H + GAP_Y), depth, branch, parentId, hasChildren: Boolean(dept.children?.length) })
    return x
  }
  props.tree.forEach((root, i) => place(root, 0, i, null))
  nodes.sort((a, b) => a.depth - b.depth || a.x - b.x)
  const byId = new Map(nodes.map(n => [n.dept.id, n]))
  const links = nodes.filter(n => n.parentId !== null && byId.has(n.parentId)).map((n) => {
    const p = byId.get(n.parentId!)!
    const px = p.x + NODE_W / 2
    const py = p.y + NODE_H
    const cx = n.x + NODE_W / 2
    const midY = py + GAP_Y / 2
    const r = Math.min(10, Math.abs(cx - px) / 2)
    const dir = cx > px ? 1 : -1
    const d = Math.abs(cx - px) < 1
      ? `M${px},${py} V${n.y}`
      : `M${px},${py} V${midY - r} Q${px},${midY} ${px + dir * r},${midY} H${cx - dir * r} Q${cx},${midY} ${cx},${midY + r} V${n.y}`
    return { id: n.dept.id, d, depth: n.depth, branch: n.branch }
  })
  const width = nodes.length ? Math.max(...nodes.map(n => n.x)) + NODE_W : 0
  const height = nodes.length ? Math.max(...nodes.map(n => n.y)) + NODE_H : 0
  return { nodes, links, width, height }
})

/* 平移直接跟随指针，缩放和复位由同一条时间线接续。 */
function apply(animate = true) {
  if (!layer.value) return
  gsap.killTweensOf(layer.value)
  const transform = { x: view.x, y: view.y, scale: view.k }
  if (animate && !motionSkipped()) {
    gsap.to(layer.value, { ...transform, duration: 0.32, ease: EASE.glide })
  } else {
    gsap.set(layer.value, transform)
  }
}

/* 视口尺寸取布局像素（clientWidth / Height），页面进场缩放期间量到的包围盒会偏小 */
const viewportBox = () => (viewport.value ? { width: viewport.value.clientWidth, height: viewport.value.clientHeight } : null)

function measureFit() {
  const box = viewportBox()
  const { width, height } = layout.value
  if (!box || !width || !box.width || !box.height) return null
  const horizontalPadding = Math.min(48, box.width * 0.06)
  const verticalSpace = Math.max(1, box.height - 78)
  fitScale.value = Math.min(1, (box.width - horizontalPadding * 2) / width, verticalSpace / height)
  return { width: box.width, height: verticalSpace }
}

function startPan(event: PointerEvent): void {
  if (event.button !== 0 || (event.target as Element).closest('.org-node, .org-controls, .org-panel')) return
  const element = layer.value
  if (element && gsap.isTweening(element)) {
    fitting = false
    view.x = Number(gsap.getProperty(element, 'x'))
    view.y = Number(gsap.getProperty(element, 'y'))
    view.k = Number(gsap.getProperty(element, 'scaleX'))
    gsap.killTweensOf(element)
  }
  onPointerDown(event)
}

function fit(animate = true) {
  const area = measureFit()
  if (!area) return
  fitting = true
  view.k = fitScale.value
  view.x = (area.width - layout.value.width * view.k) / 2
  view.y = (area.height - layout.value.height * view.k) / 2 + 16
  apply(animate)
}

function focusNode(id: number) {
  const node = layout.value.nodes.find(n => n.dept.id === id)
  const box = viewportBox()
  if (!node || !box) return
  fitting = false
  view.k = Math.max(view.k, 0.9)
  view.x = box.width / 2 - (node.x + NODE_W / 2) * view.k
  view.y = box.height / 2 - (node.y + NODE_H / 2) * view.k
  apply()
}

function onCanvasKey(event: KeyboardEvent): void {
  if (event.ctrlKey || event.metaKey || event.altKey) return
  if (event.key === '+' || event.key === '=') zoomAt(1.2)
  else if (event.key === '-') zoomAt(1 / 1.2)
  else if (event.key === '0') fit()
  else return
  event.preventDefault()
}

function toggle(id: number) {
  const next = new Set(collapsed.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  collapsed.value = next
}

/* 方向键：上 = 上级，下 = 第一个下级，左右 = 同级相邻 */
function onKey(event: KeyboardEvent, node: LaidNode) {
  const nodes = layout.value.nodes
  let target: LaidNode | undefined
  if (event.key === 'ArrowUp') target = nodes.find(n => n.dept.id === node.parentId)
  else if (event.key === 'ArrowDown') target = nodes.find(n => n.parentId === node.dept.id)
  else if (event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
    const row = nodes.filter(n => n.depth === node.depth).sort((a, b) => a.x - b.x)
    target = row[row.indexOf(node) + (event.key === 'ArrowRight' ? 1 : -1)]
  } else if (event.key === 'Enter' || event.key === ' ') {
    if (event.target !== event.currentTarget) return
    event.preventDefault()
    emit('select', node.dept)
    focusNode(node.dept.id)
    return
  } else return
  event.preventDefault()
  if (!target) return
  emit('select', target.dept)
  nextTick(() => viewport.value?.querySelector<HTMLElement>(`[data-node="${target!.dept.id}"]`)?.focus())
}

/* ── 选中路径：根 → 当前节点的连线点亮并走脉冲 ── */
const activePathIds = computed(() => {
  const ids = new Set<number>()
  if (props.selectedId === null) return ids
  const parentOf = new Map(layout.value.nodes.map(n => [n.dept.id, n.parentId]))
  let cur: number | null | undefined = props.selectedId
  while (cur != null) {
    const parent = parentOf.get(cur)
    if (parent == null) break
    ids.add(cur)
    cur = parent
  }
  return ids
})
const pulseNodes = computed(() => {
  const out: Array<{ key: string; link: number; cat: number }> = []
  const branchOf = new Map(layout.value.links.map(l => [l.id, (l.branch % 5) + 1]))
  activePathIds.value.forEach((id) => {
    for (let k = 0; k < 2; k += 1) out.push({ key: `${id}:${k}`, link: id, cat: branchOf.get(id) ?? 1 })
  })
  return out
})
const pulseEls = new Map<string, { c: SVGCircleElement; link: number }>()
function bindPulse(key: string, el: unknown) {
  if (el instanceof SVGCircleElement) pulseEls.set(key, { c: el, link: Number(key.split(':')[0]) })
  else pulseEls.delete(key)
}
const pathLens = new Map<number, number>()
const pulseLoop = createFrameLoop((_dt, t) => {
  pulseEls.forEach((p) => {
    const path = layer.value?.querySelector<SVGPathElement>(`.org-link[data-link="${p.link}"]`)
    if (!path || motionSkipped()) { p.c.style.opacity = '0'; return }
    let len = pathLens.get(p.link)
    if (len === undefined) { len = path.getTotalLength(); pathLens.set(p.link, len) }
    const k = Number(p.c.dataset.idx ?? 0)
    const u = (t * 0.3 + k * 0.5 + (p.link % 7) * 0.11) % 1
    const pt = path.getPointAtLength(len * u)
    p.c.setAttribute('cx', String(pt.x))
    p.c.setAttribute('cy', String(pt.y))
    p.c.style.opacity = String(Math.sin(u * Math.PI) * 0.9)
  })
})

/* ── 入场：按层级先画连线，再点亮该层节点 ── */
function playEntrance() {
  if (!layer.value || motionSkipped()) return
  const tl = gsap.timeline()
  const depths = Math.max(0, ...layout.value.nodes.map(n => n.depth))
  for (let d = 0; d <= depths; d += 1) {
    const links = layer.value.querySelectorAll<SVGPathElement>(`.org-link[data-depth="${d}"]`)
    links.forEach((path) => {
      const len = path.getTotalLength()
      tl.fromTo(path, { strokeDasharray: len, strokeDashoffset: len }, { strokeDashoffset: 0, duration: 0.42, ease: EASE.swap, clearProps: 'strokeDasharray,strokeDashoffset' }, d * 0.2 - 0.12 < 0 ? 0 : d * 0.2 - 0.12)
    })
    const nodes = layer.value.querySelectorAll(`.org-node[data-depth="${d}"]`)
    tl.fromTo(nodes, { opacity: 0, y: 10, scale: 0.96 }, { opacity: 1, y: 0, scale: 1, duration: 0.5, ease: EASE.reveal, stagger: { each: 0.04, from: 'start' }, clearProps: 'opacity,transform' }, d * 0.2 + 0.18)
  }
}

let observer: ResizeObserver | null = null
let played = false
onMounted(() => {
  observer = new ResizeObserver(() => {
    if (fitting) fit(false)
    else measureFit()
  })
  if (viewport.value) observer.observe(viewport.value)
  bindViewport()
  pulseLoop.start(viewport.value)
})
onBeforeUnmount(() => {
  observer?.disconnect()
  unbindViewport()
  pulseLoop.stop()
  if (layer.value) gsap.killTweensOf(layer.value)
})

watch(() => layout.value.nodes.length, async (n) => {
  if (!n) return
  pathLens.clear()
  await nextTick()
  if (fitting) fit(played)
  else measureFit()
  if (!played) {
    played = true
    playEntrance()
  }
}, { immediate: true })

defineExpose({ fit, focusNode })
</script>

<template>
  <div
    ref="viewport"
    class="org-canvas"
    tabindex="0"
    role="region"
    aria-label="教学组织画布"
    @keydown="onCanvasKey"
    @pointerdown="startPan"
    @pointermove="onPointerMove"
    @pointerup="onPointerUp"
    @pointercancel="onPointerUp"
    @lostpointercapture="onPointerUp"
  >
    <div class="org-dots" aria-hidden="true" />
    <div ref="layer" class="org-layer" :style="{ width: `${layout.width}px`, height: `${layout.height}px` }">
      <svg class="org-links" :width="layout.width" :height="layout.height" aria-hidden="true">
        <path
          v-for="l in layout.links"
          :key="l.id"
          :d="l.d"
          :data-depth="l.depth"
          :data-link="l.id"
          :class="['org-link', `cat-${(l.branch % 5) + 1}`, { 'is-active': activePathIds.has(l.id) }]"
        />
        <circle
          v-for="p in pulseNodes"
          :key="p.key"
          :ref="el => bindPulse(p.key, el)"
          :data-idx="p.key.split(':')[1]"
          :class="['org-pulse', `cat-${p.cat}`]"
          r="3"
        />
      </svg>
      <div
        v-for="n in layout.nodes"
        :key="n.dept.id"
        role="button"
        tabindex="0"
        :data-node="n.dept.id"
        :data-depth="n.depth"
        :aria-pressed="n.dept.id === selectedId"
        :aria-label="n.dept.name"
        :class="['org-node', `cat-${(n.branch % 5) + 1}`, { 'is-selected': n.dept.id === selectedId, 'is-root': n.depth === 0, 'is-off': n.dept.status === 1 }]"
        :style="{ left: `${n.x}px`, top: `${n.y}px`, width: `${NODE_W}px`, height: `${NODE_H}px` }"
        @click="emit('select', n.dept)"
        @dblclick="focusNode(n.dept.id)"
        @keydown="onKey($event, n)"
      >
        <span class="org-strip" aria-hidden="true" />
        <span class="org-name">{{ n.dept.name }}</span>
        <span class="org-meta">
          <span class="org-leader">{{ n.dept.kind }}</span>
          <span class="org-count tnum">{{ n.dept.code }}</span>
        </span>
        <button
          v-if="n.hasChildren"
          type="button"
          class="org-toggle"
          :aria-label="collapsed.has(n.dept.id) ? '展开下级' : '收起下级'"
          @click.stop="toggle(n.dept.id)"
        >{{ collapsed.has(n.dept.id) ? (n.dept.children?.length ?? 0) : '−' }}</button>
      </div>
    </div>

    <div class="org-panel is-tl"><slot name="tl" /></div>
    <div class="org-panel is-tr"><slot name="tr" /></div>
    <div class="org-panel is-bl"><slot name="bl" /></div>
    <div class="org-panel is-br"><slot name="br" /></div>

    <div class="org-controls m-float" role="group" aria-label="画布缩放">
      <AppButton variant="ghost" size="s" icon-only icon="minus" aria-label="缩小" :disabled="view.k <= minScale" @click="zoomAt(1 / 1.2)" />
      <output class="org-zoom-value" aria-label="缩放比例">{{ Math.round(view.k * 100) }}%</output>
      <AppButton variant="ghost" size="s" icon-only icon="plus" aria-label="放大" :disabled="view.k >= maxScale" @click="zoomAt(1.2)" />
      <AppButton variant="ghost" size="s" icon="refresh" @click="fit()">还原视图</AppButton>
    </div>
  </div>
</template>
