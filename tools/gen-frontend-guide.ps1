# ============================================================
# gen-frontend-guide.ps1 —— 生成 docs/19-前端重构接口对接指南.md（第 49 课后建立）
# 数据来源（全部实况，不手抄）：
#   ① frontend/src/api/*.js   → 函数→"METHOD /url" 映射（要求单行 http.get/post/put/delete('...') 格式）
#   ② frontend/src/views/*.vue → import { fn } from '../api/x' 反查页面依赖
#   ③ frontend/src/router/index.js → 路由 path/name/meta.perm
#   ④ sys_menu × sys_role_menu（MySQL）→ 权限点×角色矩阵（admin=全量恒有，不列）
# 用法（须 mysql 可连开发库；密码走 MYSQL_PWD 环境变量）：
#   $env:MYSQL_PWD='***'; powershell -NoProfile -ExecutionPolicy Bypass -File tools\gen-frontend-guide.ps1
# ============================================================
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$utf8bom = New-Object System.Text.UTF8Encoding($true)
$utf8 = New-Object System.Text.UTF8Encoding($false)

# ---------- ① api 函数 → METHOD url ----------
$apiMap = @{}
Get-ChildItem (Join-Path $root 'frontend\src\api') -Filter *.js | ForEach-Object {
    $mod = $_.BaseName
    $t = [System.IO.File]::ReadAllText($_.FullName, [System.Text.Encoding]::UTF8)
    # 字符类必须齐三种引号：反引号/单引号/双引号（缺一即整类 URL 静默漏配——首版丢单引号只解析 107/217）
    $rx = 'export const (\w+)[\s\S]{0,120}?http\.(get|post|put|delete)\(\s*[`' + '''' + '"' + ']([^`' + '''' + '"' + ']+)'
    foreach ($m in [regex]::Matches($t, $rx)) {
        $apiMap["$($mod).$($m.Groups[1].Value)"] = ('{0} {1}' -f $m.Groups[2].Value.ToUpper(), $m.Groups[3].Value)
    }
}

# ---------- ③ 路由 view → path/name/perm ----------
$routeMap = @{}
$rt = [System.IO.File]::ReadAllText((Join-Path $root 'frontend\src\router\index.js'), [System.Text.Encoding]::UTF8)
$rxRoute = "\{ path: '([\w-]+)', name: '([^']+)', component: \(\) => import\('\.\./views/([\w.]+)'\)(?:, meta: \{ perm: '([^']+)' \})?"
foreach ($m in [regex]::Matches($rt, $rxRoute)) {
    $view = $m.Groups[3].Value
    if (-not $routeMap.ContainsKey($view)) {
        $routeMap[$view] = [pscustomobject]@{ Path = $m.Groups[1].Value; Name = $m.Groups[2].Value; Perm = $m.Groups[4].Value }
    }
}

# ---------- ④ 权限矩阵（DB）----------
$matrixRows = @()
$mysqlExe = $env:MYSQL_BIN
if (-not $mysqlExe) { $mysqlExe = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe' }
if (Test-Path $mysqlExe) {
    $sql = "SELECT CONCAT(m.perms,'|',IFNULL(GROUP_CONCAT(DISTINCT r.role_code ORDER BY r.role_code SEPARATOR ','),'-'),'|',m.menu_name,'|',m.menu_type) FROM sys_menu m LEFT JOIN sys_role_menu rm ON rm.menu_id=m.id LEFT JOIN sys_role r ON r.id=rm.role_id AND r.deleted=0 WHERE m.perms IS NOT NULL GROUP BY m.id ORDER BY m.perms"
    $permLines = & $mysqlExe --default-character-set=utf8mb4 -uroot -N -B stuwork_manager -e $sql 2>$null
    foreach ($line in $permLines) {
        $p = $line -split '\|'
        if ($p.Count -ge 4 -and $p[0]) {
            $roles = $p[1] -split ','
            $marks = foreach ($rc in @('dean', 'secretary', 'counselor', 'student_admin', 'student', 'club_leader')) {
                if ($roles -contains $rc) { '●' } else { '—' }
            }
            $matrixRows += ('| `{0}` | {1} | {2} | {3} |' -f $p[0], $p[2], $p[3], ($marks -join ' | '))
        }
    }
}

# ---------- ② 页面依赖 ----------
$pageDeps = @()
foreach ($v in Get-ChildItem (Join-Path $root 'frontend\src\views') -Filter *.vue | Sort-Object Name) {
    $t = [System.IO.File]::ReadAllText($v.FullName, [System.Text.Encoding]::UTF8)
    $fns = New-Object System.Collections.Generic.List[string]
    $rxImport = 'import \{([^}]+)\} from ''\.\./api/(\w+)'''
    foreach ($m in [regex]::Matches($t, $rxImport)) {
        $mod = $m.Groups[2].Value
        foreach ($fnRaw in ($m.Groups[1].Value -split ',')) {
            $fn = ($fnRaw -replace '\s+as\s+.+', '').Trim()
            if ($fn) {
                $key = "$mod.$fn"
                if ($apiMap.ContainsKey($key)) { $fns.Add("$key|$($apiMap[$key])") } else { $fns.Add("$key|—") }
            }
        }
    }
    if ($fns.Count) { $pageDeps += [pscustomobject]@{ View = $v.Name; Calls = ($fns | Sort-Object -Unique) } }
}

# ---------- 拼装 markdown ----------
$sb = New-Object System.Text.StringBuilder
function W([string]$s) { [void]$sb.AppendLine($s) }

W '# 19 · 前端重构接口对接指南（代码+库实况生成）'
W ''
W '> 用途：**按页面重构前端**时的一页式接线清单——每页调哪些接口、路由守卫要哪个权限点、按钮受哪个功能权限控制。'
W '> 字段级定义在 `docs/12-接口文档.md`（自动生成的接口字典）；本文档做**页面级组线**，两者互补。'
W ('> 本文件由 `tools/gen-frontend-guide.ps1` 生成（api 函数 {0} 条 / 页面依赖 {1} 页 / 权限点 {2} 条），重构后重跑即可刷新。' -f $apiMap.Count, $pageDeps.Count, $matrixRows.Count)
W ''
W '## 一、对接层铁律（所有页面共用）'
W ''
W '| # | 规则 | 说明 |'
W '|---|---|---|'
W '| 1 | **Result 已自动拆包** | `api/http.js` 拦截器在 `code===200` 时 `return body.data`——页面 `await api()` 拿到的**就是业务数据**，再取 `.data` 得 undefined（lesson49 真实事故） |'
W '| 2 | **错误提示拦截器全包** | 400/403/404 的 `msg` 已 ElMessage 弹出并 reject；页面不要再 catch 补弹（会双弹），要静默就 `.catch(() => {})` |'
W '| 3 | **登录态=Cookie** | Sa-Token Cookie 模式，前端无 token 概念；401 拦截器清 store 跳 /login；`<img>` 同源相对地址自带 Cookie |'
W '| 4 | **分页成对约定** | 入参 `pageNum/pageSize(≤100)`，出参 `{ total, records }`；`filterCollegeId/userId/offset` 等内部字段**前端勿传**（传了被覆盖） |'
W '| 5 | **状态动作后必回读** | 推进/审核/提交类走 CAS 并发闸，成功即刷新列表或详情；400 文案直接透出，不在前端猜状态 |'
W '| 6 | **枚举文案后端出** | `xxxText` 全由后端 textOf() 翻译（编码入库文案出库），前端禁止自建数字→中文映射 |'
W '| 7 | **缺项消息是契约** | 党团"材料未齐全：×、×"、"以下材料未审核通过：×"等 400 前缀被 E2E 断言，不可随意改文案 |'
W ''
W '## 二、页面总表'
W ''
W '| 页面 | 路由 | 路由名 | meta.perm（守卫） | 接口数 |'
W '|---|---|---|---|---|'
foreach ($pg in $pageDeps) {
    $r = $routeMap[$pg.View]
    if ($r) {
        W ('| `{0}` | /{1} | {2} | `{3}` | {4} |' -f $pg.View, $r.Path, $r.Name, $(if ($r.Perm) { $r.Perm } else { '—' }), $pg.Calls.Count)
    } else {
        W ('| `{0}` | —（Layout/公共组件） | — | — | {1} |' -f $pg.View, $pg.Calls.Count)
    }
}
W ''
W '## 三、逐页接口接线表'
W ''
W '> 命名约定即触发时机：`page*/list*`=列表或详情取数（多在 onMounted 或查询按钮），`create/add`=新建提交，`update`=编辑保存，'
W '> `delete*`=删除，`*Options`=下拉源，其余（publish/advance/submit/audit/approve/review/handle…）=对应**动作按钮**。'
W '> ⚠ 挂载必取数：**每个页面都要 `onMounted` 拉首屏**——lesson49 的 MyParty 漏挂 onMounted 导致首屏恒空像"无权限"，排查了整整一轮。'
W ''
foreach ($pg in $pageDeps) {
    $r = $routeMap[$pg.View]
    if ($r) { W ('### {0}　`/{1}`　守卫 perm: `{2}`' -f $pg.View, $r.Path, $(if ($r.Perm) { $r.Perm } else { '—（仅需登录）'})) }
    else { W ('### {0}' -f $pg.View) }
    W ''
    W '| api 函数 | 请求 |'
    W '|---|---|'
    foreach ($c in $pg.Calls) {
        $kv = $c -split '\|', 2
        W ('| `{0}` | {1} |' -f $kv[0], $kv[1])
    }
    W ''
}
W '## 四、权限点 × 角色矩阵（sys_menu 实况；admin=全量恒有未列）'
W ''
W '> C=菜单可见（`store.hasPerm` 决定侧栏显隐），F=按钮/动作权限。'
W '> **矩阵只管功能门**；数据范围另有一层由后端强制：书记/院长=本院、辅导员=本班、学生=本人。重构时按钮 `v-if="hasPerm(...)"` 按本表，行数据不用自己过滤。'
W ''
W '| 权限点 | 菜单/按钮 | 类型 | 院长 | 书记 | 辅导员 | 学生管理员 | 学生 | 社长 |'
W '|---|---|---|---|---|---|---|---|---|'
foreach ($mr in $matrixRows) { W $mr }
W ''
W '## 五、通用数据源与上传管道'
W ''
W '| 用途 | 接口 | 说明 |'
W '|---|---|---|'
W '| 学院/专业/班级下拉 | `GET /edu/college/options`、`GET /edu/major/options`、`GET /edu/class/options` | 筛选器与级联 |'
W '| 学生选择器 | `GET /student/page?keyword=` | 远程模糊搜（建档/成员/评议选人共用） |'
W '| 教师选择器 | `GET /system/user/options` | 教师侧选人 |'
W '| 支部下拉 | `GET /party/branch/options` | 已建档案支部去重，el-select allow-create |'
W '| 媒体平台下拉 | `GET /media/platform/list` | 字典动态化（lesson48），管理在 `/media/platform/*` |'
W '| 党团步骤矩阵 | 随 `my/develop`、`develop/{id}` 内嵌 | 39 步五阶段一次给齐，无独立取数 |'
W '| **图片/附件上传** | `POST /file/upload`（form-data 字段名 `file`） | 三步管道：上传→`data.url`→存业务字段；local 回 `/api-dev/file/view/…` 相对址、oss 回 `https://` 绝对址，`<img>` 直接可用；类型白名单/≤10MB 超限后端 400 文案直透 |'
W '| 消息未读角标 | `GET /system/message/unreadCount` | Layout 徽标 |'
W '| 首页汇总 | `GET /dashboard/summary` | 统计卡+待办+最新公告一次请求（口径按登录角色） |'
W ''
W '## 六、重构不可破坏的 E2E 契约红线'
W ''
W '1. **侧栏文案**：`frontend/e2e/helpers.js` 的 `EXPECTED_MENUS` 是**七角色集合相等断言**——菜单增删改名必须同批改 helpers + docs/10 矩阵（同一次提交）。当前基线：全员「仪表盘/公告通知/我的消息」；教师侧「党员管理、团员管理、媒体宣传、社团学生会管理」；学生侧「我的入党、我的团员、社团学生会、我的活动、就业升学填报…」。'
W '2. **DOM 锚点**（spec 依赖）：`.hub-card/.hub-name`、`.org-card`、`.stage-card[data-stage]`、`.step-row .step-name`（:text-is 精确匹配，防 timeHint 子串误伤）、`.mat-card/.mat-actions`、`.dev-steps`、`.banner/.missing-tip/.skip-tag`、`.menu .el-sub-menu__title`、`.el-dialog:visible`、`.el-message-box__input`；**EP2.9 disabled 类在 `.el-select__wrapper`**（不在根 `.el-select`）。'
W '3. **按钮文案**：「提交审核」（党团学生端，非"进入下一阶段"）、「推进」「申请加入」「查看详情」「定名单」「开始审核」「通过/驳回」等被断言。'
W '4. **登录页**：账号输入框占位符含「学生=学号」（helpers 定位用）。'
W '5. **同名陷阱**：列表行定位一律用**学号列**（如 20230001），不用姓名（库里有重名"张三"）。'
W '6. **goto 同 URL 不重挂载**（lesson34 坑#15）：spec 跨 tab 后必须显式点页签；重构若改为多路由可规避，则同步清理 spec 里的防御性 click。'
W '7. 回归口令：`$env:SPRING_PROFILES_ACTIVE=''test''; mvn -o test`（隔离库！lesson49 曾把开发库跑脏）+ 全 E2E 前先执行 `frontend/e2e/cleanup.sql`（张三种子硬复位）。'
W ''
W '## 七、维护'
W ''
W '- 接口字典：改 Controller/DTO/VO 的 Javadoc 后跑 `tools/gen-api-doc.ps1` 重生成 docs/12（类注释必须单行 `/** 目录 */` 格式——三行式会让目录总览变空，checker 查不出这个）。'
W '- 本指南：api 函数保持 `export const fn = (…) => http.get('' /url '')` 单行可解析格式，重跑本脚本即可刷新 §二/§三/§四。'
W ''
W '## 变更记录'
W ''
W '- 第 49 课后生成：基线=30 控制器/234 接口，党团四页拆分 + 学号回显修复。'

$outFile = Join-Path $root 'docs\19-前端重构接口对接指南.md'
[System.IO.File]::WriteAllText($outFile, $sb.ToString(), $utf8)
"OK -> $outFile  ($((Get-Item $outFile).Length) B, pages=$($pageDeps.Count) perms=$($matrixRows.Count))"
