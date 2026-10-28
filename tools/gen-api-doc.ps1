# ============================================================================
# gen-api-doc.ps1 —— 从源码自动生成完整接口文档
# ----------------------------------------------------------------------------
# 产物：docs/12-接口文档.md
#   ① 约定与使用说明
#   ② 目录总览（控制器 → Apifox 目录 → 接口数）
#   ③ 接口详情（按目录分章：方法/路径/权限/说明/请求参数/响应）
#   ④ 附录 A 数据模型（DTO/VO/响应实体逐字段）
#   ⑤ 附录 B 枚举与状态机
#   ⑥ 附录 C 统一返回体与错误码
#   ⑦ 变更记录（**手工维护**：重跑脚本会原样保留这一节的内容）
#
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File tools/gen-api-doc.ps1
# 说明：接口信息全部来自 Controller 的 Javadoc（本项目的注释规范：类注释一行=目录、
#       方法首行=接口名、// 权限 行、@param/@return），所以只要按规范写注释，文档就自动是最新的。
# ============================================================================

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$javaRoot = Join-Path $root 'src\main\java'
$outFile = Join-Path $root 'docs\12-接口文档.md'

function Read-Utf8($p) { [System.IO.File]::ReadAllText($p, [System.Text.Encoding]::UTF8) }
function Esc($s) { if ($null -eq $s) { return '' } ($s -replace '\|', '\|').Trim() }

# ---------------------------------------------------------------- 解析模型
$models = @{}     # 类名 → @{ kind='VO/DTO/实体'; lines=@('字段名','类型','说明') }
$enums = @{}      # 类名 → @{ lines=@('常量','码值','文案') }

Get-ChildItem -Recurse -Path $javaRoot -Filter *.java |
    Where-Object { $_.DirectoryName -match '\\(dto|vo|entity)$' } | ForEach-Object {
    $text = Read-Utf8 $_.FullName
    $name = $_.BaseName
    if ($text -match 'public\s+enum\s+' + $name) {
        # 枚举：抓「常量(码, "文案")」形状的声明
        $rows = @()
        foreach ($m in [regex]::Matches($text, '(?m)^\s{4}(?<c>[A-Z][A-Z0-9_]*)\((?<code>-?\d+),\s*"(?<text>[^"]*)"\)')) {
            $rows += , @($m.Groups['c'].Value, $m.Groups['code'].Value, $m.Groups['text'].Value)
        }
        if ($rows.Count -gt 0) { $enums[$name] = $rows }
        return
    }
    if ($text -notmatch 'public\s+class\s+' + $name) { return }
    $lines = $text -split "`r?`n"
    $rows = @(); $buf = ''
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $l = $lines[$i]
        if ($l -match '^\s*/\*\*') { $buf = $l; continue }
        if ($buf -ne '' -and $l -match '^\s*\*') { $buf += ' ' + $l; continue }
        if ($buf -ne '' -and $l -match '^\s*@') { continue }
        if ($l -match '^\s*private\s+(?<type>[\w<>\[\],\.\s]+?)\s+(?<fname>\w+)\s*;') {
            $doc = ($buf -replace '/\*\*', '' -replace '\*/', '' -replace '\*', '' -replace '\s+', ' ').Trim()
            $rows += , @($Matches['fname'], $Matches['type'].Trim(), (Esc $doc))
            $buf = ''
        }
        else { $buf = '' }
    }
    if ($rows.Count -gt 0) { $models[$name] = $rows }
}

# ---------------------------------------------------------------- 解析接口
$controllers = @()
Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java | Sort-Object Name | ForEach-Object {
    $text = Read-Utf8 $_.FullName
    $dirMatch = [regex]::Match($text, '(?m)^/\*\* (?<n>.+?) \*/')
    $dir = $dirMatch.Groups['n'].Value.Trim()
    # 【第 35 课修正】把类级 Javadoc 从文本里摘掉再匹配方法：
    #   否则非贪婪的 /**...*/ 会从"类注释"开始吞，导致**每个控制器的第一个接口**
    #   说明栏里塞进类声明与构造器、且匹配不到它上面的 `// 权限：` 行（22 处权限栏为空）。
    $body = $text.Remove($dirMatch.Index, $dirMatch.Length)
    $base = [regex]::Match($text, '@RequestMapping\("(?<p>[^"]+)"\)').Groups['p'].Value
    $apis = @()
    $rx = '(?s)(?<perm>(?m)^[ \t]*// 权限：(?<permtext>[^\r\n]*)\r?\n(?:[ \t]*//[^\r\n]*\r?\n)*)?[ \t]*/\*\*(?<doc>(?:(?!/\*\*)[\s\S])*?)\*/\s*(?<annos>(?:@[\w.]+(?:\([^)]*\))?\s*)*)public\s+[^;{=]*?\s+(?<mname>\w+)\s*\((?<params>.*?)\)\s*(?:throws\s+[^\{]*?)?\{'
    foreach ($m in [regex]::Matches($body, $rx)) {
        if ($m.Groups['mname'].Value -eq $_.BaseName) { continue }          # 构造器
        $doc = $m.Groups['doc'].Value
        $docLines = $doc -split "`r?`n" | ForEach-Object { $_.Trim().TrimStart('*').Trim() }
        # 首行 = 接口名
        $title = ''; $desc = @(); $params = [ordered]@{}; $ret = ''; $cur = ''
        foreach ($l in $docLines) {
            if ($l -eq '') { continue }
            if ($l -match '^@param\s+(?<pn>\w+)\s*(?<pt>.*)$') { $cur = $Matches['pn']; $params[$cur] = $Matches['pt'].Trim(); continue }
            if ($l -match '^@return\s*(?<t>.*)$') { $cur = '@return'; $ret = $Matches['t'].Trim(); continue }
            if ($l -match '^@') { $cur = ''; continue }
            if ($title -eq '') { $title = $l; continue }
            if ($cur -ne '' -and $cur -ne '@return') { $params[$cur] = ($params[$cur] + ' ' + $l).Trim(); continue }
            if ($cur -eq '@return') { $ret = ($ret + ' ' + $l).Trim(); continue }
            $desc += $l
        }
        $anno = $m.Groups['annos'].Value
        $mm = [regex]::Match($anno, '@(Get|Post|Put|Delete|Patch)Mapping\s*(\(\s*(value\s*=\s*)?"(?<path>[^"]*)"[^)]*\))?')
        # 签名参数分类
        $sigParams = @()
        foreach ($p in ($m.Groups['params'].Value -split ',')) {
            $p = $p.Trim(); if ($p -eq '') { continue }
            $pm = [regex]::Match($p, '(?<n>\w+)\s*$'); if (-not $pm.Success) { continue }
            $pn = $pm.Groups['n'].Value
            if ($p -match 'HttpServletRequest|HttpServletResponse') { continue }
            $kind = if ($p -match '@PathVariable') { '路径' } elseif ($p -match '@RequestBody') { '请求体' } elseif ($p -match '@RequestParam') { '查询' } elseif ($p -match '@ModelAttribute') { '查询对象' } else { '其他' }
            $type = [regex]::Match($p, '(?<t>[\w<>\[\],\.]+)\s+' + $pn + '\s*$').Groups['t'].Value
            $sigParams += , @($pn, $kind, $type)
        }
        $apis += [pscustomobject]@{
            Method = $mm.Groups[1].Value.ToUpper(); Path = $mm.Groups['path'].Value
            Title = $title; Desc = ($desc -join ' '); Perm = $m.Groups['permtext'].Value.Trim()
            Params = $params; Ret = $ret; SigParams = $sigParams
        }
    }
    if ($apis.Count -gt 0) {
        $controllers += [pscustomobject]@{ File = $_.BaseName; Dir = $dir; Base = $base; Apis = $apis }
    }
}

# ---------------------------------------------------------------- 保留手工「变更记录」
$changeLog = ''
if (Test-Path $outFile) {
    $old = Read-Utf8 $outFile
    $m = [regex]::Match($old, '(?s)##\s*变更记录.*$')
    if ($m.Success) { $changeLog = $m.Value }
}

# ---------------------------------------------------------------- 生成 Markdown
$sb = New-Object System.Text.StringBuilder
$total = ($controllers | ForEach-Object { $_.Apis.Count } | Measure-Object -Sum).Sum
function W($s) { [void]$sb.AppendLine($s) }

W '# 12 · 学工管理系统 接口文档'
W ''
W "> 本文档由 ``tools/gen-api-doc.ps1`` 从源码注释**自动生成**（当前共 **$($controllers.Count) 个控制器 / $total 个接口**）。"
W '> 重新生成：`powershell -NoProfile -ExecutionPolicy Bypass -File tools/gen-api-doc.ps1`'
W '> 手工补充内容请写在文末「变更记录」一节，重跑脚本会原样保留。'
W ''
W '## 一、通用约定'
W ''
W '| 项 | 约定 |'
W '|---|---|'
W '| 接口前缀 | 完整的 URL = `context-path` + 下表路径。dev 环境 context-path = `/api-dev`（前端 vite 代理到 8080），prod = `/api` |'
W '| 鉴权 | Sa-Token（Cookie 模式）。除登录/注册/注销外，均需登录；权限点见每个接口的「权限」 |'
W '| 统一返回体 | `Result<T>`：`{ code, msg, data }`，code=200 成功；分页 `data` 为 `{ total, records }` |'
W '| 业务错误码 | 400 参数/状态不允许；401 未登录；403 无权限（含越权）；404 资源不存在；429 登录失败锁定；500 系统异常；1001 登录凭证失效；1002 需先修改初始密码 |'
W '| 时间格式 | `LocalDateTime` 用 ISO-8601（`2026-09-10T14:30:00`）；纯日期 `2026-09-10`。后端也兼容 `yyyy-MM-dd HH:mm:ss` |'
W '| 数据范围 | dean/书记 = 本院；辅导员 = 本班；学生（含学生管理员）= 本人；admin = 全量。由 Service 层强制，前端传参无效 |'
W '| 内部字段 | 查询对象里标记「内部字段（前端勿传，Service 填充）」的字段由后端填充，前端传了也会被覆盖 |'
W ''
W '## 二、目录总览'
W ''
W '| # | 目录（Apifox 分组） | 控制器 | 接口数 |'
W '|---|---|---|---|'
$i = 0
foreach ($c in $controllers) { $i++; W ("| {0} | {1} | ``{2}`` | {3} |" -f $i, $c.Dir, $c.File, $c.Apis.Count) }
W ("| | **合计** | {0} 个控制器 | **{1}** |" -f $controllers.Count, $total)
W ''
W '## 三、接口详情'
W ''
foreach ($c in $controllers) {
    W "### $($c.Dir)"
    W ''
    W "> 控制器：``$($c.File)``　基础路径：``$($c.Base)``　接口数：$($c.Apis.Count)"
    W ''
    foreach ($a in $c.Apis) {
        W "#### $($a.Title)"
        W ''
        W '| 项 | 值 |'
        W '|---|---|'
        W ("| 请求 | ``{0} {1}{2}`` |" -f $a.Method, $c.Base, $a.Path)
        W ("| 权限 | {0} |" -f (Esc $a.Perm))
        if ($a.Desc -ne '') { W ("| 说明 | {0} |" -f (Esc $a.Desc)) }
        W ("| 返回 | {0} |" -f (Esc $a.Ret))
        W ''
        if ($a.SigParams.Count -gt 0 -or $a.Params.Count -gt 0) {
            W '**请求参数**'
            W ''
            W '| 参数 | 位置 | 类型 | 说明 |'
            W '|---|---|---|---|'
            $seen = @{}
            foreach ($sp in $a.SigParams) {
                $pn = $sp[0]; $seen[$pn] = 1
                W ("| ``{0}`` | {1} | {2} | {3} |" -f $pn, $sp[1], $sp[2], (Esc $a.Params[$pn]))
            }
            foreach ($k in $a.Params.Keys) { if (-not $seen.ContainsKey($k)) { W ("| ``{0}`` | - | - | {1} |" -f $k, (Esc $a.Params[$k])) } }
            W ''
        }
        # 关联数据模型（响应/请求体里出现过的 VO/DTO）
        $refs = @()
        foreach ($k in @($a.Ret) + @($a.Params.Values)) {
            foreach ($mn in $models.Keys) { if ($k -match "\b$mn\b" -and $refs -notcontains $mn) { $refs += $mn } }
        }
        if ($refs.Count -gt 0) { W ("**关联模型**：" + (($refs | ForEach-Object { "``$_``" }) -join '、') + '（见附录 A）'); W '' }
    }
}

W '## 附录 A · 数据模型'
W ''
W '> 字段说明直接来自 DTO/VO 的 Javadoc；标「内部字段（前端勿传…）」的字段不会出现在 Apifox 数据模型里（已加 `@ignore`）。'
W ''
foreach ($mn in ($models.Keys | Sort-Object)) {
    W "### $mn"
    W ''
    W '| 字段 | 类型 | 说明 |'
    W '|---|---|---|'
    foreach ($r in $models[$mn]) { W ("| ``{0}`` | {1} | {2} |" -f $r[0], $r[1], $r[2]) }
    W ''
}

W '## 附录 B · 枚举与状态机'
W ''
foreach ($en in ($enums.Keys | Sort-Object)) {
    W "### $en"
    W ''
    W '| 常量 | 码值 | 文案 |'
    W '|---|---|---|'
    foreach ($r in $enums[$en]) { W ("| ``{0}`` | {1} | {2} |" -f $r[0], $r[1], $r[2]) }
    W ''
}

W '## 附录 C · 统一返回体与错误码'
W ''
W '```json'
W '{ "code": 200, "msg": "操作成功", "data": { } }'
W '```'
W ''
W '| 分页响应 | 说明 |'
W '|---|---|'
W '| `data.total` | 满足条件的总条数（与列表同条件统计，避免对不上） |'
W '| `data.records` | 当前页列表，元素类型见各接口「返回」 |'
W ''
W '| code | 含义 | 典型场景 |'
W '|---|---|---|'
W '| 200 | 成功 | —— |'
W '| 400 | 参数错误 | `@Valid` 校验失败、状态机不允许、字典值非法 |'
W '| 401 | 未登录/登录过期 | 未携带有效 Sa-Token Cookie |'
W '| 403 | 无权限 | 缺权限点、数据范围越界 |'
W '| 404 | 资源不存在 | 主键查不到、对学生不可见的数据（用 404 防 ID 探测） |'
W '| 500 | 系统异常 | 未捕获异常（全局兜底） |'
W ''
if ($changeLog -ne '') { W $changeLog } else {
    W '## 变更记录'
    W ''
    W '> 后续新增/修改接口请在此追加（重跑生成脚本时会原样保留本节的后续内容）。'
    W ''
    W '| 日期 | 变更 | 说明 |'
    W '|---|---|---|'
    W ("| {0} | 首次生成 | {1} 个控制器 / {2} 个接口 |" -f (Get-Date -Format 'yyyy-MM-dd'), $controllers.Count, $total)
}

[System.IO.File]::WriteAllText($outFile, $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))
"生成完成：$outFile"
"控制器 $($controllers.Count) 个 / 接口 $total 个 / 模型 $($models.Count) 个 / 枚举 $($enums.Count) 个"