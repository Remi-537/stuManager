# ============================================================================
# check-api-javadoc.ps1 —— API 文档注释体检（Apifox Helper 可解析性保障）
# ----------------------------------------------------------------------------
# 用途：改完 Controller / DTO / VO 后跑一遍，确认「代码即文档」的前提没被破坏。
# 检查项：
#   ① Controller：每个方法参数都有同名 @param（HttpServletRequest/Response 除外）
#   ② Controller：每个非 void 方法都有 @return，void 下载接口也应有 @return
#   ③ Controller：类级 Javadoc 第一行（Apifox 目录）非空
#   ④ dto/vo 类：存在类级 Javadoc，且每个 private 字段上一非空行以 */ 结尾
#   ⑤ 编码：所有 .java 无 BOM、无 U+FFFD 乱码（第 1 组）
#   ⑥ API 文件（Controller/dto/vo）Javadoc 不得含 HTML 标签与 HTML 实体（第 5 组）
#   ⑦ 篇幅：接口名 <= 18 字、字段注释 <= 100 字（第 6 组）
#   ⑧ @ignore 使用规范（ImportResult 不可忽略；Import/Export 行模型必须忽略）（第 7 组）
#   ⑨ Controller 不得残留 @apiNote（第 8 组）
#   ⑩ 响应模型实体（Result<Entity>）的类注释与字段注释必须齐全（第 9 组）
# 用法：pwsh -File tools/check-api-javadoc.ps1           （在仓库根目录执行）
# 退出码：0 = 全部通过；1 = 有 FAIL（可直接接进 CI / pre-commit）
# ============================================================================

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$javaRoot = Join-Path $root 'src\main\java'
$ignoreTypes = @('HttpServletRequest', 'HttpServletResponse', 'HttpSession')

$script:fail = 0
function Fail($msg) { $script:fail++; Write-Host "  FAIL  $msg" -ForegroundColor Red }
function Pass($msg) { Write-Host "  ok    $msg" -ForegroundColor Green }

function Read-Utf8($path) {
    [System.IO.File]::ReadAllText($path, [System.Text.Encoding]::UTF8)
}

# ---------------------------------------------------------------- ⑤ 编码体检
Write-Host "`n[1/10] 编码检查（BOM / U+FFFD）"
$badEnc = 0
Get-ChildItem -Recurse -Path $javaRoot -Filter *.java | ForEach-Object {
    $bytes = [System.IO.File]::ReadAllBytes($_.FullName)
    $hasBom = ($bytes.Length -ge 3 -and $bytes[0] -eq 0xEF -and $bytes[1] -eq 0xBB -and $bytes[2] -eq 0xBF)
    $text = [System.Text.Encoding]::UTF8.GetString($bytes)
    $fffd = ([regex]::Matches($text, [string][char]0xFFFD)).Count
    if ($hasBom -or $fffd -gt 0) {
        $badEnc++
        Fail ("{0}  BOM={1}  U+FFFD={2}" -f $_.Name, $hasBom, $fffd)
    }
}
if ($badEnc -eq 0) { Pass '所有 .java 均为 UTF-8 无 BOM、无乱码' }

# ------------------------------------------------------ ①②③ Controller 体检
Write-Host "`n[2/10] Controller：类级目录 / @param / @return"
# 方法 = Javadoc + 若干注解 + public 签名（参数部分允许注解带括号）
$methodRx = [regex]'(?s)/\*\*(?<doc>.*?)\*/\s*(?:@[\w.]+(?:\((?:[^()]|\([^()]*\))*\))?\s*)*public\s+(?<ret>[^;{=()]*?)\s+(?<name>\w+)\s*\((?<params>(?:[^()]|\((?:[^()]|\([^()]*\))*\))*)\)'
$ctrlCount = 0; $epCount = 0
Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java | ForEach-Object {
    $ctrlCount++
    $text = Read-Utf8 $_.FullName
    $classDoc = [regex]::Match($text, '(?s)/\*\*(?<doc>.*?)\*/\s*@')
    $firstLine = ''
    if ($classDoc.Success) {
        $firstLine = ($classDoc.Groups['doc'].Value -split "`n" |
            ForEach-Object { $_.Trim().TrimStart('*').Trim() } |
            Where-Object { $_ -ne '' } | Select-Object -First 1)
    }
    if ([string]::IsNullOrWhiteSpace($firstLine)) { Fail ("{0}：类级 Javadoc 第一行（Apifox 目录）为空" -f $_.Name) }

    foreach ($m in $methodRx.Matches($text)) {
        if ($m.Groups['name'].Value -eq $_.BaseName) { continue }   # 构造器
        $epCount++
        # 顶层逗号切分参数
        $depth = 0; $cur = ''; $parts = @()
        foreach ($ch in $m.Groups['params'].Value.ToCharArray()) {
            if ($ch -eq '(') { $depth++ } elseif ($ch -eq ')') { $depth-- }
            if ($ch -eq ',' -and $depth -eq 0) { $parts += $cur; $cur = '' } else { $cur += $ch }
        }
        if ($cur.Trim() -ne '') { $parts += $cur }
        foreach ($p in $parts) {
            if ($p.Trim() -eq '') { continue }
            $nm = [regex]::Match($p, '([A-Za-z_][A-Za-z0-9_]*)\s*$')
            if (-not $nm.Success) { continue }
            $name = $nm.Groups[1].Value
            $tm = [regex]::Match($p, '([A-Za-z_][A-Za-z0-9_.]*)\s+[A-Za-z_][A-Za-z0-9_]*\s*$')
            $type = if ($tm.Success) { $tm.Groups[1].Value } else { '' }
            if ($ignoreTypes -contains $type) { continue }
            if ($m.Groups['doc'].Value -notmatch ('@param\s+' + [regex]::Escape($name) + '\b')) {
                Fail ("{0}#{1}：参数 {2} 缺 @param" -f $_.Name, $m.Groups['name'].Value, $name)
            }
        }
        if ($m.Groups['doc'].Value -notmatch '@return') {
            Fail ("{0}#{1}：缺 @return（返回类型 {2}）" -f $_.Name, $m.Groups['name'].Value, $m.Groups['ret'].Value.Trim())
        }
    }
}
Pass ("已检查 {0} 个 Controller / {1} 个接口" -f $ctrlCount, $epCount)

# --------------------------------------------------------- ④ dto / vo 体检
Write-Host "`n[3/10] DTO / VO：类级 Javadoc + 字段覆盖率"
$modelCount = 0; $fieldCount = 0
Get-ChildItem -Recurse -Path $javaRoot -Filter *.java |
    Where-Object { $_.DirectoryName -match '\\(dto|vo)$' } |
    Where-Object { $_.Name -notmatch '(Import|Export)\.java$' } | ForEach-Object {
    $modelCount++
    $text = Read-Utf8 $_.FullName
    # EasyExcel 行模型（@ExcelProperty）的"字段说明"就是 Excel 列名，不参与 API 文档
    if ($text -match '@ExcelProperty') { return }
    if ($text -notmatch '(?s)\*/\s*(?:@\w+(?:\([^)]*\))?\s*)*public\s+(?:final\s+)?class') {
        Fail ("{0}：缺类级 Javadoc" -f $_.Name)
    }
    # 逐行找 private 字段：向上跳过空行与注解行（@NotNull/@Size...）后必须是 Javadoc 结尾
    $lines = $text -split "`r?`n"
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -notmatch '^\s*(private|protected)\s+[^;=]+;') { continue }
        $fieldCount++
        $j = $i - 1
        while ($j -ge 0 -and ($lines[$j].Trim() -eq '' -or $lines[$j].Trim() -match '^@')) { $j-- }
        if ($j -lt 0 -or $lines[$j].Trim() -notmatch '\*/$') {
            Fail ("{0}:{1}：字段缺 /** */ 注释 → {2}" -f $_.Name, ($i + 1), $lines[$i].Trim())
        }
    }
}
Pass ("已检查 {0} 个 dto/vo 模型 / {1} 个字段" -f $modelCount, $fieldCount)

# ------------------------------------------------- 内部字段前缀（Query 专用）
Write-Host "`n[4/10] Query 内部字段：是否标注「前端勿传」"
$queryCount = 0
Get-ChildItem -Recurse -Path $javaRoot -Filter *Query.java | ForEach-Object {
    $queryCount++
    $text = Read-Utf8 $_.FullName
    # 只对「全项目一律为内部字段」的 offset 强制校验；userId/collegeId/classIds 是否属于数据范围字段
    # 取决于该模块有没有 applyScope（班级/专业模块无数据权限），由各模块自行标注，这里不判 FAIL。
    foreach ($f in @('offset')) {
        $rx = '(?s)/\*\*(?<doc>.*?)\*/\s*(?:@[\w.]+(?:\([^)]*\))?\s*)*private\s+[^;=]+\s' + $f + '\s*;'
        $mm = [regex]::Match($text, $rx)
        if ($mm.Success -and $mm.Groups['doc'].Value -notmatch '内部字段') {
            Fail ("{0}：字段 {1} 未标注「内部字段：前端勿传」" -f $_.Name, $f)
        }
    }
}
Pass ("已检查 {0} 个 Query 模型" -f $queryCount)

# ------------------------------------- API Javadoc 纯文本化（Apifox 不吃 HTML）
Write-Host "`n[5/10] API Javadoc：不得含 HTML 标签/实体（Apifox 按纯文本渲染）"
$apiFiles = @()
$apiFiles += Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java
$apiFiles += Get-ChildItem -Recurse -Path $javaRoot -Filter *.java |
    Where-Object { $_.DirectoryName -match '\\(dto|vo)$' }
$tagHits = 0
foreach ($f in $apiFiles) {
    $text = Read-Utf8 $f.FullName
    foreach ($m in [regex]::Matches($text, '</?(p|ul|ol|li|br|pre|b|i|table|tr|td|h[1-6])\b[^>]*>')) {
        $tagHits++
        Fail ("{0}：出现 HTML 标签 {1}（Apifox 会原样显示；分段请用空注释行，列表用 - 开头）" -f $f.Name, $m.Value)
    }
    foreach ($m in [regex]::Matches($text, '&(lt|gt|amp|quot|nbsp);')) {
        $tagHits++
        Fail ("{0}：出现 HTML 实体 {1}（Apifox 会原样显示；泛型请用自然语言描述）" -f $f.Name, $m.Value)
    }
}
if ($tagHits -eq 0) { Pass ("已检查 {0} 个 API 文件：无 HTML 标签/实体" -f $apiFiles.Count) }
# ----------------------------------- 篇幅体检（Apifox 里"又长又复杂"的根因）
Write-Host "`n[6/10] 篇幅：接口名 <= 18 字、字段注释 <= 100 字（>60 仅提示）"
$MAX_NAME = 18
$MAX_FIELD = 100   # 硬上限：普通字段目标 <=50；含全量字典码值（如 fund_type 五值）允许放宽到 ~100
$longNames = @()
$longFields = @()
$warnFields = 0
foreach ($f in (Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java)) {
    $text = Read-Utf8 $f.FullName
    # 只量「接口方法」的名字：构造器（方法名 == 类名）不算接口，跳过
    $rx = '(?s)/\*\*(?<doc>.*?)\*/\s*(?:@[\w.]+(?:\((?:[^()]|\([^()]*\))*\))?\s*)*public\s+(?<name>\w+)\s*\('
    foreach ($m in [regex]::Matches($text, $rx)) {
        if ($m.Groups['name'].Value -eq $f.BaseName) { continue }
        $first = ($m.Groups['doc'].Value -split "`n" |
            ForEach-Object { $_.Trim().TrimStart('*').Trim() } |
            Where-Object { $_ -ne '' } | Select-Object -First 1)
        if ($first -and $first.Length -gt $MAX_NAME) {
            $longNames += ("{0}：{1} 字 → {2}" -f $f.Name, $first.Length, $first)
        }
    }
}
foreach ($f in (Get-ChildItem -Recurse -Path $javaRoot -Filter *.java |
        Where-Object { $_.DirectoryName -match '\\(dto|vo)$' })) {
    $lines = (Read-Utf8 $f.FullName) -split "`r?`n"
    $buf = ''
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $l = $lines[$i]
        if ($l -match '^\s*/\*\*') { $buf = $l }
        elseif ($buf -ne '' -and $l -match '^\s*\*') { $buf += ' ' + $l }
        elseif ($buf -ne '' -and $l -match '^\s*@') { }   # 注解行（@NotBlank/@Size…）不清缓冲，否则带校验注解的字段永远量不到
        elseif ($l -match '^\s*(private|protected)\s') {
            $txt = ($buf -replace '/\*\*', '' -replace '\*/', '' -replace '\*', '' -replace '\s+', ' ').Trim()
            if ($txt.Length -gt 60) { $warnFields++ }
            if ($txt.Length -gt $MAX_FIELD) {
                $longFields += ("{0}:{1}：{2} 字" -f $f.Name, ($i + 1), $txt.Length)
            }
            $buf = ''
        }
        else { $buf = '' }
    }
}
foreach ($x in ($longNames | Select-Object -First 12)) { Fail ('接口名过长 → ' + $x) }
foreach ($x in ($longFields | Select-Object -First 12)) { Fail ('字段注释过长 → ' + $x) }
if ($longNames.Count -eq 0) { Pass ("全部接口名 <= {0} 字" -f $MAX_NAME) }
if ($longFields.Count -eq 0) { Pass ("全部字段注释 <= {0} 字（其中 >60 字的有 {1} 条，多为字典码值字段，可接受）" -f $MAX_FIELD, $warnFields) }
# ------------------------------------------------ @ignore 用得对不对
Write-Host "`n[7/10] @ignore 使用规范：ImportResult 不能忽略、非 API 模型必须忽略"
$igBad = 0
foreach ($f in (Get-ChildItem -Recurse -Path $javaRoot -Filter *.java)) {
    $text = Read-Utf8 $f.FullName
    $hasIgnore = $text -match '(?m)^\s*\*\s*@ignore\s*$'
    $isResult = $f.BaseName -match 'ImportResult$'
    $isRowModel = $f.BaseName -match '(Import|Export)$' -and $f.DirectoryName -match '\\(dto|vo)$'
    if ($isResult -and $hasIgnore) {
        $igBad++
        Fail ("{0}：它是导入接口的响应体（Result<{0}>），不能加 @ignore，否则该接口 data 模型解析不出来" -f $f.BaseName)
    }
    if ($isRowModel -and -not $hasIgnore) {
        $igBad++
        Fail ("{0}：EasyExcel 行模型，应加 @ignore（否则污染 Apifox 数据模型）" -f $f.BaseName)
    }
}
if ($igBad -eq 0) { Pass '@ignore 使用正确' }

# ------------------------------------------------ 禁止 @apiNote（URL 冗余，插件不渲染）
Write-Host "`n[8/10] Controller 不得残留 @apiNote（路径由注解自动推导）"
$apiNote = 0
foreach ($f in (Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java)) {
    $n = ([regex]::Matches((Read-Utf8 $f.FullName), '(?m)^\s*\*\s*@apiNote')).Count
    if ($n -gt 0) { $apiNote += $n; Fail ("{0}：残留 {1} 处 @apiNote" -f $f.Name, $n) }
}
if ($apiNote -eq 0) { Pass '无 @apiNote 残留' }
# --------------------- 被当响应模型的实体：类注释 + 字段注释覆盖率
Write-Host "`n[9/10] 响应模型实体（Controller 里 Result<Entity>）：类注释与字段注释必须齐全"
$entityFiles = Get-ChildItem -Recurse -Path $javaRoot -Filter *.java |
    Where-Object { $_.DirectoryName -match '\\entity$' }
$ctrlText = (Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java |
    ForEach-Object { Read-Utf8 $_.FullName }) -join "`n"
$exposed = 0; $gap = 0
foreach ($f in $entityFiles) {
    # 该实体是否被 Controller 包在 Result<...> 里返回（即会进 Apifox 数据模型）
    if ($ctrlText -notmatch ('Result<[^>]*\b' + [regex]::Escape($f.BaseName) + '\b')) { continue }
    $exposed++
    $text = Read-Utf8 $f.FullName
    if ($text -notmatch '(?s)\*/\s*(?:@\w+(?:\([^)]*\))?\s*)*public\s+class') {
        $gap++; Fail ("{0}：是响应模型但缺类级 Javadoc" -f $f.BaseName)
    }
    $lines = $text -split "`r?`n"
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -notmatch '^\s*(private|protected)\s+[^;=]+;') { continue }
        $j = $i - 1
        while ($j -ge 0 -and ($lines[$j].Trim() -eq '' -or $lines[$j].Trim() -match '^@')) { $j-- }
        if ($j -lt 0 -or $lines[$j].Trim() -notmatch '\*/$') {
            $gap++
            Fail ("{0}:{1}：响应模型字段缺 /** */ 注释（行尾 // 不算）→ {2}" -f $f.Name, ($i + 1), $lines[$i].Trim())
        }
    }
}
if ($gap -eq 0) { Pass ("已检查 {0} 个响应模型实体：注释齐全" -f $exposed) }
# ------------- 官方极简风格：类注释单行目录、无 @module、权限转 // 注释
Write-Host "`n[10/10] Controller 类注释=单行目录（无 @module、无 /），权限段已转 // 注释"
$styleBad = 0
foreach ($f in (Get-ChildItem -Recurse -Path $javaRoot -Filter *Controller.java)) {
    $text = Read-Utf8 $f.FullName
    $m = [regex]::Match($text, '(?s)/\*\*(?<doc>.*?)\*/')
    if (-not $m.Success) { $styleBad++; Fail ("{0}：缺类注释" -f $f.Name); continue }
    $docLines = @($m.Groups['doc'].Value -split "`r?`n" | ForEach-Object { $_.Trim().TrimStart('*').Trim() } | Where-Object { $_ -ne '' })
    if ($docLines.Count -ne 1) {
        $styleBad++
        Fail ("{0}：类注释应为单行目录（现 {1} 行）——多段注释会让插件反复弹『选择模块』对话框" -f $f.Name, $docLines.Count)
    }
    if ($docLines[0] -match '@module') {
        $styleBad++; Fail ("{0}：类注释含 @module（已停用，目录=类注释首行）" -f $f.Name)
    }
    if ($docLines[0] -match '/') {
        $styleBad++; Fail ("{0}：目录名含 /（{1}）——Apifox 目录名单级，勿用斜杠分层" -f $f.Name, $docLines[0])
    }
    $permDoc = ([regex]::Matches($text, '权限要求：')).Count
    if ($permDoc -gt 0) {
        $styleBad++
        Fail ("{0}：方法 Javadoc 残留 {1} 处「权限要求：」——应转为方法上方 // 权限 注释" -f $f.Name, $permDoc)
    }
    $permAnn = ([regex]::Matches($text, '@SaCheckPermission\(|@SaCheckLogin\b')).Count
    $permCmt = ([regex]::Matches($text, '(?m)^\s*// 权限：')).Count
    if ($permCmt -lt $permAnn) {
        $styleBad++
        Fail ("{0}：权限注解 {1} 处但 // 权限 注释仅 {2} 处" -f $f.Name, $permAnn, $permCmt)
    }
}
if ($styleBad -eq 0) { Pass ("{0} 个 Controller 均为单行目录 + // 权限 注释" -f $ctrlCount) }
# ------------------------------------------------------------- 汇总
Write-Host ''
if ($script:fail -eq 0) {
    Write-Host 'RESULT: PASS —— API Javadoc 体检全部通过' -ForegroundColor Green
    exit 0
}
Write-Host ("RESULT: FAIL —— {0} 项待修" -f $script:fail) -ForegroundColor Red
exit 1
