# UI 重构提示词手册（基于目标视频解析）

> 技术栈：Vue 3.5 + TypeScript + Vite + Pinia + Vue Router + ECharts 6，无第三方组件库，全部为 `App*` 自研组件。
> 本手册的色值均从目标视频关键帧中采样提取，可直接落到 `src/styles/tokens.css`。

> **落地说明（2026-11-06）**：第一阶段已将暗色荧光绿应用于全站语义令牌、登录和工作台；工作台仅展示现有学工接口提供的学生、教师、党员人数、性别／支部分布及公告。下文 P5 的“登录脉搏、增长率、操作成功率、近七天趋势”等属于原视频示例，当前后端无对应数据，不得在前端虚构；后续阶段须先定义统计口径及接口。动效保留减少动态效果降级。

---

## 一、目标风格定位

**一句话定位：** 暗色科技感 + 荧光酸橙绿点缀的"编辑器级"后台 —— 近黑深色面板、超大数字与粗体问候、刻度环/珍珠球/节点链路等数据可视化语言，配合弹性入场动效。

**风格关键词：**
- 暗色优先（dark-first），浅/深双主题完整切换
- 荧光酸橙绿（lime/acid green）作为唯一高饱和强调色
- 编辑级排版：大字号、粗字重、等宽数字（tabular-nums）
- 大圆角（16–20px）、柔和弥散阴影、低对比渐变表面
- 刻度环（gauge ticks）、径向节点图、粒子与点阵纹理
- 弹簧物理动效（overshoot 回弹）、错峰入场（stagger）

**明确禁忌（写进每条提示词，防止 AI 跑偏）：**
- 禁止紫色渐变、禁止蓝紫配色、禁止玻璃拟态（glassmorphism）泛滥
- 禁止引入 Inter / Roboto / Arial / Space Grotesk 等通用字体作为主字体
- 禁止在组件中硬编码色值、时长、圆角、阴影，必须引用 token
- 禁止删除现有的 `aria-*`、焦点环、`prefers-reduced-motion` 兜底
- 禁止改变现有组件的 props/emits 公共 API（只改视觉，不改契约）

---

## 二、视频设计系统解析

### 2.1 色板（帧采样值）

| 用途 | 浅色主题 | 深色主题 | 说明 |
| --- | --- | --- | --- |
| 页面画布 canvas | `#F0F2F1` | `#0F1217` | 深色带极细微点阵纹理 |
| 卡片表面 surface | `#FFFFFF` | `#1A1D22` | 深色表面 #23262B 为 sunken |
| 内嵌/表头 sunken | `#F2F4F2` | `#23262B` | 输入框内嵌底 |
| 主文本 | `#14161A` | `#E9ECE8` | 比现有的更接近纯黑 |
| 次文本 | `#565C66` | `#A8AEB5` | |
| 弱文本 | `#82888F` | `#7C828A` | |
| **荧光绿主色** | `#8CE646` | `#8CE646` | 双主题同一强调色 |
| 荧光绿 hover | `#9BEF65` | `#9BEF65` | 亮态 |
| 荧光绿 pressed | `#76C93A` | `#76C93A` | 暗态 |
| 荧光绿弱底 | `#E4F7D2` | `#1E2A12` | 标签/选中底 |
| 荧光绿边框 | `#B7E890` | `#3E5A24` | |
| 黑色主按钮 | `#16181D` | — | 浅色主题的 pill 主按钮 |
| 绿色主按钮 | — | `#8CE646`（反黑字） | 深色主题的 pill 主按钮 |
| 表单蓝（保留） | `#2563EB` | `#3B82F6` | 仅登录/表单按钮，不再是品牌色 |
| 渐变卡片（绿） | `#E1F4D0 → #F4FAEE` | `#16220E → #121710` | 登录脉搏等 hero 卡 |
| 危险色（保留） | `#D92D20` | `#F0655A` | 热力图失败用红色斜纹 |
| 热力图 5 级色阶 | `#E3F0D7` `#CCF0B4` `#B8ED8E` `#8CE646` `#5FAE2E` | 同色系降饱和 | 少 → 多 |

**配色逻辑：** 整体是"近黑 + 白/灰 + 一点绿"。绿色只出现在：强调数据、增长指标、激活态、刻度环、章节编号、主行动按钮。蓝色被降级为表单专用，不再承担品牌识别。

### 2.2 字体与排版阶梯

视频中中文为紧凑无衬线粗体，数字使用等宽数字。建议：

- **展示字体（拉丁/数字，可选网络字体）：** `Sora` 或 `Manrope`（仅用于大标题、大数字），通过 `font-feature-settings: "tnum"` 或 `font-variant-numeric: tabular-nums` 保证数字等宽
- **中文/正文回退栈（保持现有）：** `system-ui, -apple-system, 'Segoe UI', 'Microsoft YaHei', 'PingFang SC', 'Source Han Sans SC', sans-serif`
- **等宽栈（代码块/验证码）：** `ui-monospace, SFMono-Regular, Menlo, Consolas, monospace`；验证码用斜体等宽字模拟手绘感

| Token 名（建议） | 数值 | 用途 |
| --- | --- | --- |
| `--font-size-display` | `2.25rem` (36px) | 工作台问候语"下午好，xxx" |
| `--font-size-stat` | `3rem` (48px)，可到 `4rem` | 统计大数字（9人、54次、66次） |
| `--font-size-3xl` | `1.75rem` (28px) | 页面主标题 |
| `--font-size-2xl` | `1.375rem` (22px) | 现有 h1 |
| `--font-size-xl` | `1.125rem` (18px) | 卡片标题 |
| `--font-size-m` | `0.875rem` (14px) | 正文（不变） |
| `--font-size-xs` | `0.75rem` (12px) | 标签/章节编号 |

大数字排版要点：数字本身 48–64px 粗体，单位（"次""人"）用 14–16px 灰色跟在基线旁；指标变化用绿色 pill 或绿色小字 + 三角箭头。

### 2.3 圆角 / 阴影 / 间距

- **圆角：** 卡片 `16px`（`--radius-l` 提到 1rem），hero 大卡 `20px`；主按钮 pill（`999px`）；输入框/次级按钮 `10–12px`
- **阴影（更柔和弥散，弱边界感）：**
  - `--elevation-1: 0 1px 2px rgba(16,20,26,.04), 0 2px 8px rgba(16,20,26,.06)`
  - `--elevation-2: 0 4px 12px -2px rgba(16,20,26,.08), 0 8px 24px -4px rgba(16,20,26,.08)`
  - `--elevation-3: 0 12px 32px -8px rgba(16,20,26,.16)`（命令面板/抽屉）
- **间距：** 沿用 8px 栅格；卡片内边距由 16px 提升到 20–24px，hero 卡 28–32px
- **结构尺寸：** 侧栏 240px / 顶栏 56px 保持不变

### 2.4 标志性视觉元素（视频中的记忆点）

1. **章节编号标签：** 黑底（深色主题下为深绿底）荧光绿文字的小 pill，格式 `01 / 登录`、`02 / 工作台`，出现在侧栏激活项与画面左上角
2. **荧光刻度环（gauge ring）：** 一圈长短交替的径向刻度线，绿色/蓝色/紫色按语义区分，中心放数字；用于成功率（98.1%）、节点计数（用户3/角色6/菜单38）
3. **珍珠质感中心球：** 径向渐变 + 顶部高光的球体，配合外圈刻度，作为径向图的中心节点
4. **节点链路图：** 贝塞尔曲线连接圆形节点，节点带卡片（"超级管理员 1人持有·11个页面"），点击展开完整授权链路；每个可视化页带"重播 / 暂停"控件
5. **登录页深色左屏：** 近黑底 + 网格线 + 粒子连线（星座图）+ 荧光绿环形时钟（实时走秒）+ 日期 `2026.10.11 · SUN`
6. **黑色代码块：** 深色圆角块 + 等宽字体 + JSON 语法高亮，放在详情抽屉中
7. **热力图：** 绿色 5 级色阶网格，失败用红色斜纹（striped pattern）标记，附图例

### 2.5 动效清单（含字幕线索）

| 动效 | 视频字幕 | 规格建议 |
| --- | --- | --- |
| 卡片弹性入场 | "卡片弹射归位" | `opacity 0→1 + translateY(16px)→0 + scale(.96)→1`，弹簧曲线 `cubic-bezier(0.34,1.56,0.64,1)`，时长 420ms，卡片间 stagger 60–80ms |
| 登录成功对勾 | "节点拼出对勾" | 圆形按钮内多个光点沿圆周运动后汇聚，SVG 对勾用 `stroke-dashoffset` 描边画出，350ms |
| 热力图入场 | "热力图波浪铺开" | 单元格按 `(row+col)` 计算延迟，每格 20ms 步进，scale 0.8→1 + 淡入 |
| 环形时钟/扫描 | （持续） | 刻度用 `conic-gradient` 或 SVG，扫描线 2.5s 线性旋转；刻度逐点点亮 |
| 节点链路展开 | "权限链路" | 贝塞尔路径用 `stroke-dashoffset` 从 0 画出，节点沿路径依次出现，300–500ms |
| 页面转场 | — | 保持现有淡入 + 4px 位移，可叠加轻微 scale |

所有动效必须在 `@media (prefers-reduced-motion: reduce)` 下降级为瞬时/仅透明度变化（沿用现有兜底机制）。

---

## 三、现有代码 → 目标改造映射

| 层 | 文件 | 改造内容 |
| --- | --- | --- |
| Token | `src/styles/tokens.css` | 新增荧光绿语义、display/stat 字号、大圆角、弥散阴影、弹簧曲线；重写 `[data-theme='dark']` 全套值 |
| Token | `src/styles/tokens.ts` | 镜像新增 duration/curve（spring）、字号常量，保持两侧一一对应 |
| 主题 | `src/stores/ui.ts`、`src/App.vue` | 新增 `theme: 'light'/'dark'` 状态、`data-theme` 绑定、localStorage 持久化、顶栏切换按钮 |
| 外壳 | `src/layouts/AppSidebar.vue` | 激活态改为章节编号 pill 风格；绿色激活；深色表面适配 |
| 外壳 | `src/layouts/AppTopbar.vue` | 增加主题切换按钮、⌘K 搜索入口（现有搜索菜单框改为命令面板触发器） |
| 登录 | `src/views/LoginView.vue` | 左右分屏：深色可视化左屏（环钟+粒子+网格）+ 右侧登录卡；登录成功对勾动效 |
| 工作台 | `src/views/DashboardView.vue` | display 问候语、stat 大数字、绿色渐变 hero 卡、刻度环、弹性入场 |
| 新组件 | `src/components/CommandPalette.vue`（新建） | ⌘K 命令面板：居中大圆角弹窗、分组、快捷键底栏 |
| 图表 | ECharts 相关（`DashboardCharts.vue` 等） | 配色对齐新 token：折线改近黑、柱状灰+绿高亮、环形刻度样式 |

---

## 四、提示词编写方法论：6 段式骨架

给 AI 编程工具（Trae / CodeArts Doer / Cursor 等）的每条提示词，按这个结构写：

1. **角色与上下文：** 说明技术栈与项目铁律（token 唯一来源、a11y、reduced-motion、组件 API 不变）
2. **设计方向：** 风格关键词 + 明确禁忌（直接引用第一节的禁忌清单）
3. **精确规格：** 具体色值/字号/圆角/阴影，并指定要使用的 token 名称
4. **文件边界：** 改哪些文件、新建哪些、不许动哪些；保持哪些 props/emits 兼容
5. **动效规格：** 时长、曲线、stagger 规则、reduced-motion 兜底
6. **验收标准：** 可勾选的检查清单（视觉、对比度、构建通过、无硬编码）

**三个防跑偏技巧：**
- 一次只改一层（先 token，再外壳，再页面），不要一条提示词要求全站重构
- 数值用"token 名 + 字面值"双写，例如：`--color-accent: #8CE646`，后续组件只准引用变量名
- 每条提示词结尾要求 AI 自查：`完成后 grep 确认无硬编码色值，并运行 npm run build`

---

## 五、分层提示词（可直接复制）

### P0 · 设计 Token 重构（第一条执行，所有后续改动的基础）

```
你正在重构一个 Vue 3 + TypeScript + Vite 后台项目的设计系统。项目铁律：
1) src/styles/tokens.css 是样式唯一来源，组件禁止硬编码色值/时长/圆角/阴影；
2) tokens.ts 与 tokens.css 必须同名一一对应；
3) 保留现有 WCAG 对比度注释、焦点环、prefers-reduced-motion 兜底机制。

任务：把视觉风格从"蓝色浅色后台"重构为"暗色科技感 + 荧光酸橙绿"的双主题系统。
只修改 src/styles/tokens.css 和 src/styles/tokens.ts，不要动任何 .vue 组件。

【新增/修改的 token（浅色 :root）】
- 强调色体系（新语义，不替换危险/警告/成功语义）：
  --color-accent: #8CE646;
  --color-accent-hover: #9BEF65;
  --color-accent-pressed: #76C93A;
  --color-accent-weak: #E4F7D2;
  --color-accent-border: #B7E890;
- 画布与表面：
  --color-bg-canvas: #F0F2F1; --color-bg-surface: #FFFFFF; --color-bg-sunken: #F2F4F2;
- 文本：--color-text-primary: #14161A; --color-text-secondary: #565C66;
- 品牌蓝降级为表单蓝：--color-form-blue: #2563EB;（原 --color-brand 保留但标注为表单专用）
- 字号新增：
  --font-size-display: 2.25rem; --font-size-stat: 3rem;
- 圆角：--radius-l: 1rem; 新增 --radius-xl: 1.25rem;
- 阴影改为弥散风格：
  --elevation-1: 0 1px 2px rgba(16,20,26,.04), 0 2px 8px rgba(16,20,26,.06);
  --elevation-2: 0 4px 12px -2px rgba(16,20,26,.08), 0 8px 24px -4px rgba(16,20,26,.08);
  --elevation-3: 0 12px 32px -8px rgba(16,20,26,.16);
- 动效新增弹簧曲线：
  --curve-spring: cubic-bezier(0.34, 1.56, 0.64, 1);
  --duration-spring: 420ms; --stagger-step: 60ms;

【重写 [data-theme='dark']】
- --color-bg-canvas: #0F1217; --color-bg-surface: #1A1D22; --color-bg-sunken: #23262B;
- --color-text-primary: #E9ECE8; --color-text-secondary: #A8AEB5; --color-text-tertiary: #7C828A;
- --color-accent-weak: #1E2A12; --color-accent-border: #3E5A24;
- 阴影统一改为黑色底 rgba(0,0,0,.x) 版本；
- 深色画布用 background-image 叠加极淡点阵：radial-gradient(circle, rgba(255,255,255,.03) 1px, transparent 1px)，background-size: 24px 24px。

tokens.ts 同步导出新增的 duration.spring=420、curve.spring 字符串、字号与色值常量。

验收：
- 两个文件变量名一一对应，无遗漏；
- 深色主题下文本对比度仍满足 4.5:1，在注释中说明；
- npm run build 通过；
- 不允许出现紫色渐变、Inter/Roboto 字体、transition: all。
```

### P1 · 主题切换机制

```
基于 P0 已落地的 token，实现浅/深双主题切换。修改 src/stores/ui.ts、src/App.vue，
并在 src/layouts/AppTopbar.vue 增加切换按钮（后续 P2 会细化顶栏，本次只加最小可用按钮）。

要求：
1) ui store 新增 theme: 'light' | 'dark' 状态、toggleTheme()、setTheme()，
   初始值从 localStorage 键 'app-theme' 读取，缺省跟随系统 prefers-color-scheme；
2) App.vue 在根元素绑定 :data-theme="uiStore.theme"，每次变化写入 localStorage；
3) 顶栏按钮用 AppIcon（太阳/月亮图标），icon-only 且必须带 aria-label，
   切换动效限制在 background-color/color，时长 var(--duration-move)，禁止 transition: all；
4) 保留 ui store 现有的 sidebarCollapsed、drawerOpen、分组折叠等全部状态与方法，不破坏现有 API。

验收：刷新后主题保持；键盘 Tab 可聚焦切换按钮；reduced-motion 下无动画；npm run build 通过。
```

### P2 · 应用外壳（侧栏 + 顶栏）

```
重构外壳视觉以匹配新设计系统，只改 src/layouts/AppSidebar.vue 和 AppTopbar.vue 的样式与
必要的模板装饰，不改导航数据来源（router/nav.ts 不动）、不改组件 props/emits。

侧栏：
- 背景 var(--color-bg-surface)，激活项去掉左侧蓝色条，改为：弱底色 var(--color-accent-weak)
  + 强调色文字 + 右侧或文字前增加黑底绿字小 pill 章节编号（编号从 nav 项的 order 生成，
  格式 "01"，两位数补零），图标改强调色；
- 导航项圆角 var(--radius-m)，hover 用弱底色 8% 透明版本；
- 分组标题用弱文本色、12px、字距加宽（letter-spacing: .08em）。

顶栏：
- 搜索菜单框（含 ⌘K 提示）视觉改为：大圆角 var(--radius-l)、sunken 底、聚焦时 1px 强调色边框，
  它暂时只是样式占位（点击事件留空并加 TODO 注释，P4 接命令面板）；
- 主题切换按钮沿用 P1；
- 消息铃铛、待办、用户菜单的激活色全部从 --color-brand 改为 --color-accent；
- 所有颜色、圆角、阴影只准引用 token。

验收：aria-current/aria-label 等可访问性属性不减少；窄屏抽屉/底部导航行为不变；
grep 确认无硬编码色值；npm run build 通过。
```

### P3 · 登录页

```
重构 src/views/LoginView.vue 为左右分屏布局，保留现有登录逻辑、表单校验、验证码接口与
所有 ref/方法名，只改模板结构与样式。

布局（桌面 ≥1024px，左 55% 右 45%；窄屏堆叠且左屏隐藏或压缩为顶部 banner）：
- 左屏：深色表面 var(--color-bg-canvas) 深色值，叠加网格线（linear-gradient 1px 线，
  透明度 .06）+ 粒子连线星座图（用单个 canvas 原生实现，节点 ≤40 个，靠近时连线，
  粒子用强调色 60% 透明度，requestAnimationFrame 驱动，prefers-reduced-motion 时静止）；
- 左屏中心：荧光绿环形刻度时钟——SVG 画 60 个长短交替刻度，当前秒刻度用
  var(--color-accent) 点亮，其余深灰；中心显示实时数字时间与日期（YYYY.MM.DD · WEEK）；
- 左屏底部保留现有特性介绍卡片，改为深色表面 + 强调色图标；
- 右屏：白色登录卡（无外框、大圆角、elevation-2），账号/密码/验证码输入框用 sunken 底、
  圆角 var(--radius-m)；验证码字符用斜体等宽字体；登录按钮用 var(--color-form-blue)、pill 形；
- 登录成功动效：按钮收缩为圆形，内部 6 个光点沿圆周汇聚后，SVG 对勾用 stroke-dashoffset
  350ms 描边画出（"节点拼对勾"），然后再执行原有跳转逻辑；
- 动效时长/曲线引用 token，reduced-motion 下直接跳转、不播放汇聚动画。

验收：登录失败流程与错误提示不变；回车提交可用；焦点环可见；npm run build 通过。
```

### P4 · 命令面板（新建组件）

```
新建 src/components/CommandPalette.vue 并接入 App.vue（全局挂载），实现 ⌘K / Ctrl+K 命令面板。
技术约束：原生 <dialog> 元素（自带焦点陷阱与 Esc），样式用 token，不引入第三方库。

功能：
- 全局监听 keydown：⌘K/Ctrl+K 打开，Esc 关闭；打开时自动聚焦搜索框；
- 数据源：从 router/routes.ts 的静态路由生成页面命令（过滤无 title 的路由），
  分"最近访问"（localStorage 记录最近 5 条）与"页面"两组；
- 列表项：AppIcon + 标题 + 分组说明文字，↑↓ 键移动高亮（aria-activedescendant），
  Enter 触发 router.push 并记录最近访问；
- 底部快捷键栏：↑↓ 选择、↵ 打开、? 问系统，右对齐显示"命令"；
- 视觉：宽 min(40rem, 92vw)、圆角 var(--radius-xl)、elevation-3、无边框强阴影；
  搜索框大号 16px 无外框；遮罩用 var(--color-bg-overlay)；
- 入场：opacity + scale(.97→1) + translateY(-8px→0)，var(--duration-move)，
  reduced-motion 下仅淡入。

最后把 P2 顶栏搜索框的点击事件接到本面板的 open()。
验收：键盘全流程可用、Esc 与点击遮罩均可关闭、焦点在关闭后回到触发元素、npm run build 通过。
```

### P5 · 工作台重构

```
重构 src/views/DashboardView.vue 视觉，保留全部数据获取逻辑（useAsync、API 调用、
通知兜底逻辑）与子组件接口，重写模板布局与 scoped 样式。

布局：
- 顶部：日期（弱文本 13px）+ display 级问候语 var(--font-size-display) 粗体
  （"下午好，xxx"，时段按当前小时计算上午/下午/晚上）+ 一行弱文本说明；
- 主 hero 卡"登录脉搏"：绿色渐变背景（浅色 #E1F4D0→#F4FAEE，深色 #16220E→#121710），
  圆角 var(--radius-xl)，内边距 28–32px；左侧 stat 大数字 var(--font-size-stat) 粗体 +
  灰色单位"次"，下方绿色增长 pill（▲ +360%）与峰值/均值/范围三列小数据；
  右侧 ECharts 折线：线色 var(--color-text-primary)、无填充、虚线网格、末端强调色圆点；
  右上角时间范围分段控件（24小时/7天/30天，选中项白底 elevation-1）；
  底部黑色 pill 按钮（深色主题下为强调色绿按钮+黑字）"查看登录日志 →"；
- 右侧两列小 stat 卡：标题（弱文本 13px）+ stat 大数字 + 单位 + 绿色变化小字；
- 下方三卡：近 7 天柱状图（灰柱、红色柱顶、当前柱用强调色）、操作成功率荧光刻度环
  （SVG 刻度 + 中心百分比数字）、数据权限分布（每行彩色进度条 + 人数百分比）；
- 入场动效：所有卡片按"卡片弹射归位"规格——opacity+translateY(16px)+scale(.96)，
  var(--curve-spring) var(--duration-spring)，用 animation-delay 按卡片顺序每级
  var(--stagger-step) 错峰；reduced-motion 下全部静态显示。

验收：骨架屏/错误态/重试逻辑保留；ECharts 颜色全部来自 token；无硬编码；npm run build 通过。
```

### 动效附录（可追加到任意页面提示词）

```
动效统一规则：
- 弹簧入场 token：duration var(--duration-spring) 420ms + curve var(--curve-spring)；
- 错峰：相邻元素 animation-delay 递增 var(--stagger-step)；
- 网格类（热力图）：第 i 行第 j 列延迟 = (i + j) * 20ms，制造对角线波浪；
- 路径类（节点链路）：SVG path 设 stroke-dasharray = pathLength，动画 stroke-dashoffset
  pathLength → 0，var(--duration-full) var(--curve-decelerate)；
- 扫描类：conic-gradient 伪元素旋转 2.5s linear infinite；
- 任何 transform/opacity 之外的属性动画需先说明理由；
- prefers-reduced-motion: reduce 下：位移/缩放归零、动画时长降为 1ms、仅保留透明度与颜色反馈。
```

---

## 六、推荐迭代工作流

1. **P0 → P1 → P2 顺序执行**，每步构建通过并截图确认后再进入下一步（token 错了后面全错）
2. P3/P4/P5 互相独立，可按你的优先级任意排序
3. 每轮提示词只交付一层；AI 输出后先看 diff，确认没有顺手改公共 API
4. 每轮固定验收动作：`npm run build` + 手动检查焦点环/深色切换/reduced-motion 模拟
5. 页面级改造（P5）之后，再让 AI 按同样语言批量处理其余 CRUD 视图，提示词只需写：
   "按 docs/UI重构-提示词手册.md 的 token 与动效规则，重构 xxxView.vue，保持 props/数据逻辑不变"
6. 若生成结果偏离（最常见：绿色偏黄/偏蓝、圆角不够、阴影过重），用具体数值纠正而非形容词：
   不要说"再绿一点"，要说"把 --color-accent 从当前值改为 #8CE646，饱和度提高约 15%"

---

## 附：关键 token 速查

```
/* 强调色 */ --color-accent #8CE646 | hover #9BEF65 | pressed #76C93A | weak #E4F7D2
/* 深色 */ canvas #0F1217 | surface #1A1D22 | sunken #23262B
/* 浅色 */ canvas #F0F2F1 | surface #FFFFFF
/* 字号 */ display 2.25rem | stat 3rem | 正文 0.875rem
/* 圆角 */ 卡片 1rem | hero 1.25rem | 主按钮 pill
/* 动效 */ spring 420ms cubic-bezier(0.34,1.56,0.64,1) | stagger 60ms
```


## 浅深色与宽屏适配（2026-11-06）

- 登录页右上角与应用顶栏提供太阳/月亮按钮；主题偏好使用 `stu-manager:theme` 保存，退出不重置。
- `html[data-theme]` 统一作用于普通页面、弹窗与图表；初始 HTML 提前恢复偏好，避免刷新闪色。浅色文字/按钮使用深绿以保持可读性。
- 综测成绩页取消 1280px 固定上限；通用管理页取消 1200px 固定上限，筛选和数据面板占满内容区。阅读型页面仍保留自身宽度限制。
- `npm run verify:theme` 校验偏好恢复、切换、退出保留、存储禁用降级及综测宽度。浏览器检查使用本地空数据夹具，未连接数据库；1920px 内容宽度 1616px，390px 视口无横向溢出。


## 教学组织管理页落地（2026-11-06）

- 学院、专业、班级、架构导入共用教学组织页头、按权限可见的模块导航与统一状态标签；筛选区、表格固定操作列、表单双列布局只作用于这四页，移动端自动单列。
- 架构导入明确显示“模式—文件—校验—结果”的流程，预览和提交沿用原接口，繁忙时禁止更换文件/模式；未通过整批提交时提示此前在缺失学院弹窗提前创建的学院不会自动回滚。
- 本批只重构前端界面，未改后端建档、导入或权限规则。浅深色/手机视图的视觉验收使用本地拦截接口的模拟数据，不等于真实后端端到端验收。


## 人员与住宿页面落地（2026-11-06）

- 教师、学生、公寓共用人员与住宿页头和按权限可见的导航；列表与个人视角沿用原业务分支。
- 公寓床位管理增加来自现有概览接口的楼栋、房间、空床、入住率读数；统计视图保留原楼栋对比，避免重复展示。
- 三类导入区分“全部完成／部分完成”，失败行不再以纯成功提示误导；班级映射预检仍不落库，密码清单仅显示于原授权流程。
- 本批未修改后端接口、权限和床位状态规则；主题、构建及 390px 手机视图用浏览器拦截接口模拟数据验收，真实业务提交需要独立集成环境复核。


## 日常业务 UI 第一批与按钮收纳（2026-11-06）

- 已合并的班级、学生、教师、公寓管理页仅保留主要操作在页头；模板、导入、导出、归档等次级功能收纳到可键盘操作的“更多操作”。学院、专业、班级页的“架构导入”由已有模块导航提供，不重复占据页头。菜单保留角色权限，支持 Esc、点击外部关闭及焦点恢复。
- 请假申请与审批页采用统一的页头和流程导航，保留各自状态机、列表筛选、审批级别及权限判定；刷新入口改为图标按钮以减少页头拥挤。
- 浏览器验收用本地拦截接口的模拟数据，检查六个页面、390px 手机宽度与菜单交互；未执行真实申请或审批写入。


## 侧栏入口合并与信息中心（2026-11-06）

- 侧栏的“人员管理”合并公寓、学生、教师入口；“教学组织”合并学院、专业、班级、架构导入；“信息中心”合并公告与我的消息。落点按当前账号权限选择，原路径、深链接与各模块页面内导航仍可用。底部导航保留公告和消息两个高频独立入口。
- `npm run verify:nav` 验证按权限选择的落点、无重复侧栏入口及无权限空分组。侧栏 `aria-current` 对真正当前路径标记 page，分组内其他页标记 location。
- 公告与消息沿用原接口及操作权限，统一页头、筛选与信息卡片样式；消息未读数继续以现有缓存和后端接口为准。浏览器验收使用模拟响应，真实发布、撤回、已读操作仍须集成环境回归。


## 活动、PU 与社团页面阶段（2026-11-07）

- 活动管理、我的活动／PU、社团与学生会、PU 身份模板共用校园参与页头与按权限可见的模块导航；页面内仍保留原报名、签到、积分和成员管理流程。
- 四页取消固定内容宽度上限；筛选区、表格和卡片使用现有浅深色令牌，一次性入场动效在减少动态效果偏好下关闭。刷新入口压缩为有可读标签的图标按钮。
- 本批通过生产构建、verify:nav 与 verify:theme。尚未进行真实报名、签到、PU 发放及成员审批集成验收，不能把构建通过当成业务回归通过。

## 综测、评奖与资助页面阶段（2026-11-07）

- 教师综测、我的综测、评奖配置/审核、我的评奖及奖助学金页面使用同一成就页头与业务口径提示，并铺满可用内容区。
- 个人入口须同时符合学生身份及对应权限；教师入口须符合非学生身份及对应权限。权限回归额外覆盖账号同时拥有师生权限码的情况，防止单看权限码显示错角色入口。
- 本批只重构前端导航与呈现，保留实时成绩、已到账 PU、资格、评审、项目申请和困难认定接口及操作条件。真实资格计算、审核和发放仍需后端集成验收。