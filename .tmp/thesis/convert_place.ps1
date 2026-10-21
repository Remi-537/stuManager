$ErrorActionPreference = 'Stop'
$tmp = 'D:\Remi\Desktop\Temp\stuManager\.tmp\thesis'
$dir = 'D:\Remi\Desktop\DocumentInDesktop\document\大学资料\2027届 开题材料模板(1)'
$target = Join-Path $dir '分布式在线评测系统 任务书.doc'
$fallback = Join-Path $dir '分布式在线评测系统 任务书(定稿).doc'
# 清理 stale owner 文件（Word 未运行）
$owner = Join-Path $dir '~$式在线评测系统 任务书.doc'
if (Test-Path -LiteralPath $owner) { Remove-Item -LiteralPath $owner -Force; Write-Output 'removed stale owner file' }
$word = New-Object -ComObject Word.Application
$attached = $word.Documents.Count -gt 0
if (-not $attached) { $word.Visible = $false }
$word.DisplayAlerts = 0
$doc = $word.Documents.Open((Join-Path $tmp 'out.docx'), $false, $false)
$doc.SaveAs2((Join-Path $tmp 'out.doc'), 0)
$doc.Close($false)
if (-not $attached) { $word.Quit() }
[System.Runtime.InteropServices.Marshal]::ReleaseComObject($word) | Out-Null
Write-Output ('converted size=' + (Get-Item (Join-Path $tmp 'out.doc')).Length)
$final = $null
try { Copy-Item -LiteralPath (Join-Path $tmp 'out.doc') -Destination $target -Force -ErrorAction Stop; $final = $target; Write-Output 'RESULT=overwritten' }
catch { Copy-Item -LiteralPath (Join-Path $tmp 'out.doc') -Destination $fallback -Force; $final = $fallback; Write-Output ('RESULT=fallback: ' + $_.Exception.Message) }
Write-Output ('FINAL=' + $final)
Write-Output ('SIZE=' + (Get-Item -LiteralPath $final).Length)
# 校验：重新打开最终文件，输出首尾摘录
$w2 = New-Object -ComObject Word.Application
$a2 = $w2.Documents.Count -gt 0
if (-not $a2) { $w2.Visible = $false }
$w2.DisplayAlerts = 0
$d2 = $w2.Documents.Open($final, $false, $true)
$txt = $d2.Content.Text
Write-Output ('VERIFY_CHARS=' + $txt.Length)
Write-Output ('VERIFY_HEAD=' + $txt.Substring(0, [Math]::Min(260, $txt.Length)))
Write-Output ('VERIFY_TAIL=' + $txt.Substring([Math]::Max(0, $txt.Length - 160)))
Write-Output ('VERIFY_TABLES=' + $d2.Tables.Count)
$d2.Close($false)
if (-not $a2) { $w2.Quit() }
[System.Runtime.InteropServices.Marshal]::ReleaseComObject($w2) | Out-Null