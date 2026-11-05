# 用途：重建隔离测试库 stuwork_manager_test；会删除该测试库的现有数据。
# ============================================================
# 背景：审查发现所有 @SpringBootTest 都直连开发库 stuwork_manager，
#       测试数据与开发数据互相污染，换机器/CI 上必然整片红。
# 做法：使用唯一结构基线 db/init-full.sql，复制到临时文件并替换数据库名，
#       跑测试时切到 test profile：$env:SPRING_PROFILES_ACTIVE='test'; mvn test
#
# 用法：powershell -NoProfile -ExecutionPolicy Bypass -File tools/init-test-db.ps1
# 可选参数：-MySql <mysql.exe 路径> -User <用户> -Password <口令>
#           口令默认取环境变量 DB_PASSWORD（与 application*.yml 的 ${DB_PASSWORD:...} 同口径）
#
# 注意：本文件必须保存为 UTF-8 **带 BOM**，否则 Windows PowerShell 5.1 会按 ANSI 读中文注释而报 ParserError。
# ============================================================
param(
    [string]$MySql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe",
    [string]$User = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'root' }),
    [string]$Password = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { '123456' })
)

# 用 MYSQL_PWD 传口令：既能被 cmd 子进程继承，又不会让 mysql 往 stderr 打
# "Using a password on the command line interface can be insecure"
# （那条告警在 $ErrorActionPreference='Stop' 下会被当成错误直接中断脚本 —— 本脚本踩过一次）
$env:MYSQL_PWD = $Password
$ErrorActionPreference = 'Continue'

$dbName = 'stuwork_manager_test'
$src = Join-Path $PSScriptRoot '..\src\main\resources\db\init-full.sql'

if (-not (Test-Path $src)) { throw "找不到全量建库脚本：$src" }
if (-not (Test-Path $MySql)) { throw "找不到 mysql.exe：$MySql（用 -MySql 指定路径）" }

# init-full.sql 里写死了 CREATE DATABASE / USE stuwork_manager，
# 直接执行会打到开发库上 —— 复制到临时文件并只替换这两条语句里的库名。
$tmp = Join-Path $env:TEMP 'init-full-test.sql'
$text = [System.IO.File]::ReadAllText((Resolve-Path $src).Path, [System.Text.Encoding]::UTF8)
if ($text -notmatch '(?m)^CREATE DATABASE IF NOT EXISTS stuwork_manager\b' -or
    $text -notmatch '(?m)^USE stuwork_manager;') {
    throw '初始化脚本缺少预期的 CREATE DATABASE/USE 声明，已停止以避免连接错误的数据库'
}
$text = $text -replace 'CREATE DATABASE IF NOT EXISTS stuwork_manager\b', "CREATE DATABASE IF NOT EXISTS $dbName"
$text = $text -replace '(?m)^USE stuwork_manager;', "USE $dbName;"
[System.IO.File]::WriteAllText($tmp, $text, (New-Object System.Text.UTF8Encoding($false)))

Write-Host "① 删除旧的测试库（如果存在）..." -ForegroundColor Cyan
& $MySql --default-character-set=utf8mb4 "-u$User" -e "DROP DATABASE IF EXISTS $dbName;" 2>$null

Write-Host "② 用 init-full.sql 建库（当前结构：全部表/菜单/基础种子/索引）..." -ForegroundColor Cyan
# 走 CLI 的 stdin 重定向，兼容所有 MySQL 客户端版本
cmd /c "`"$MySql`" --default-character-set=utf8mb4 -u$User < `"$tmp`"" 2>$null | Select-Object -Last 8

Write-Host "②.5 灌入测试最小组织架构（与 init-full.sql 的学院/专业/班级种子一致）..." -ForegroundColor Cyan
$academicSeed = @"
INSERT IGNORE INTO `edu_college` (id, college_code, college_name, sort, status, deleted) VALUES (1, 'CS', '计算机学院', 1, 0, 0);
INSERT IGNORE INTO `edu_college` (id, college_code, college_name, sort, status, deleted) VALUES (2, 'FL', '外国语学院', 2, 0, 0);
INSERT IGNORE INTO `edu_college` (id, college_code, college_name, sort, status, deleted) VALUES (3, 'BS', '商学院', 3, 0, 0);
INSERT IGNORE INTO `edu_major` (id, major_code, major_name, college_id, sort, status, deleted) VALUES (1, 'SE', '软件工程', 1, 1, 0, 0);
INSERT IGNORE INTO `edu_major` (id, major_code, major_name, college_id, sort, status, deleted) VALUES (2, 'CS', '计算机科学与技术', 1, 2, 0, 0);
INSERT IGNORE INTO `edu_major` (id, major_code, major_name, college_id, sort, status, deleted) VALUES (3, 'EN', '英语', 2, 1, 0, 0);
INSERT IGNORE INTO `edu_major` (id, major_code, major_name, college_id, sort, status, deleted) VALUES (4, 'JP', '日语', 2, 2, 0, 0);
INSERT IGNORE INTO `edu_major` (id, major_code, major_name, college_id, sort, status, deleted) VALUES (5, 'AC', '会计学', 3, 1, 0, 0);
INSERT IGNORE INTO `edu_major` (id, major_code, major_name, college_id, sort, status, deleted) VALUES (6, 'MK', '市场营销', 3, 2, 0, 0);
INSERT IGNORE INTO `edu_class` (id, class_code, college_id, major_id, grade, class_name, sort, status, deleted) VALUES (1, 'SE2401', 1, 1, '2024', '2024级软件工程1班', 1, 0, 0);
INSERT IGNORE INTO `edu_class` (id, class_code, college_id, major_id, grade, class_name, sort, status, deleted) VALUES (2, 'SE2402', 1, 1, '2024', '2024级软件工程2班', 2, 0, 0);
INSERT IGNORE INTO `edu_class` (id, class_code, college_id, major_id, grade, class_name, sort, status, deleted) VALUES (3, 'CS2401', 1, 2, '2024', '2024级计算机科学与技术1班', 3, 0, 0);
INSERT IGNORE INTO `edu_class` (id, class_code, college_id, major_id, grade, class_name, sort, status, deleted) VALUES (4, 'EN2401', 2, 3, '2024', '2024级英语1班', 4, 0, 0);
"@
& $MySql --default-character-set=utf8mb4 "-u$User" $dbName -e $academicSeed 2>$null

Write-Host "②.6 灌入院长账号（业务测试默认登录身份）..." -ForegroundColor Cyan
$deanSeed = @"
INSERT IGNORE INTO `sys_user` (username, password, real_name, status, user_type, college_id, create_time)
SELECT 'dean', password, '测试院长', 0, 1, 1, NOW() FROM `sys_user` WHERE username = 'admin';
INSERT IGNORE INTO `sys_user_role` (user_id, role_id)
SELECT u.id, r.id FROM `sys_user` u, `sys_role` r WHERE u.username = 'dean' AND r.role_code = 'dean';
"@
& $MySql --default-character-set=utf8mb4 "-u$User" $dbName -e $deanSeed 2>$null

Write-Host "②.7 灌入测试账号种子（lesson28-e2e-accounts.sql）..." -ForegroundColor Cyan
# init-full.sql 刻意不含 E2E 账号（那是测试数据，不属于业务初始化），
# 但 @SpringBootTest 用例要登录 secretary / counselor / stuadmin，还要靠它把班级 1 绑给辅导员 ——
# 所以只在**测试库**里补这一步（开发库本来就跑过该脚本）。
$seed = Join-Path $PSScriptRoot '..\src\main\resources\db\lesson28-e2e-accounts.sql'
cmd /c "`"$MySql`" --default-character-set=utf8mb4 -u$User $dbName < `"$seed`"" 2>$null | Select-Object -Last 3


Write-Host "③ 校验：" -ForegroundColor Cyan
& $MySql --default-character-set=utf8mb4 "-u$User" -N -B -e "SELECT CONCAT('表数量=', COUNT(*)) FROM information_schema.tables WHERE table_schema='$dbName'; SELECT CONCAT('菜单数=', COUNT(*)) FROM $dbName.sys_menu; SELECT CONCAT('角色数=', COUNT(*)) FROM $dbName.sys_role WHERE deleted=0;" 2>$null

Remove-Item $tmp -Force -ErrorAction SilentlyContinue
Write-Host ''
Write-Host "测试库 $dbName 已就绪。跑隔离测试：" -ForegroundColor Green
Write-Host "  `$env:SPRING_PROFILES_ACTIVE='test'; mvn test" -ForegroundColor Green
