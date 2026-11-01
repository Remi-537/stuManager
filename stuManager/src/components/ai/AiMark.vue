<script setup lang="ts">
/**
 * 「智枢」专属标识。
 *
 * 【为什么不用机器人/对话气泡】
 * 这两类图形是所有通用 AI 产品的公共符号，放进来就等于承认"我们是又一个通用聊天工具"。
 * 这里改用「三叶棱镜」：三片从中心向外张开的薄刃 + 一道轨道环 + 中心核点，
 * 语义上表达"从知识中折出答案"，图形上也与任何现成图标库不重复。
 *
 * 全部使用 currentColor：放在品牌底上自动变白，放在浅色底上自动变深，不需要第二套配色。
 */
withDefaults(
  defineProps<{
    /** 像素尺寸 */
    size?: number
    /** 思考中：叶片缓慢旋转 + 核心脉动 */
    thinking?: boolean
  }>(),
  { size: 24, thinking: false },
)
</script>

<template>
  <svg
    class="mark"
    :class="{ 'mark--thinking': thinking }"
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    aria-hidden="true"
    focusable="false"
  >
    <g class="mark__blades">
      <path
        class="mark__blade"
        d="M12 2.9c1.9 2.2 2.95 4.3 3.25 6.6L12 11.9z"
      />
      <path
        class="mark__blade"
        d="M12 2.9c1.9 2.2 2.95 4.3 3.25 6.6L12 11.9z"
        transform="rotate(120 12 12)"
      />
      <path
        class="mark__blade"
        d="M12 2.9c1.9 2.2 2.95 4.3 3.25 6.6L12 11.9z"
        transform="rotate(240 12 12)"
      />
    </g>
    <circle class="mark__orbit" cx="12" cy="12" r="9.35" />
    <circle class="mark__core" cx="12" cy="12" r="2.05" />
  </svg>
</template>

<style scoped>
.mark {
  display: block;
  flex: none;
  color: currentColor;
}

.mark__blade {
  fill: currentColor;
  opacity: 0.92;
}

/* 三片叶片用不同透明度制造"折面"的明暗关系，一眼能看出不是平面图标 */
.mark__blade:nth-child(2) {
  opacity: 0.7;
}

.mark__blade:nth-child(3) {
  opacity: 0.52;
}

.mark__core {
  fill: currentColor;
}

.mark__orbit {
  stroke: currentColor;
  stroke-width: 0.9;
  stroke-dasharray: 2.2 3.4;
  opacity: 0.55;
}

.mark--thinking .mark__blades {
  transform-origin: 12px 12px;
  animation: mark-spin 6s linear infinite;
}

.mark--thinking .mark__core {
  transform-origin: 12px 12px;
  animation: mark-pulse 1.6s ease-in-out infinite;
}

@keyframes mark-spin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes mark-pulse {
  0%,
  100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.55;
    transform: scale(0.86);
  }
}

@media (prefers-reduced-motion: reduce) {
  .mark--thinking .mark__blades,
  .mark--thinking .mark__core {
    animation: none;
  }
}
</style>
