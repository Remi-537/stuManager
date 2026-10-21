$ErrorActionPreference = 'Stop'
$src = 'D:\Remi\Desktop\DocumentInDesktop\document\大学资料\2027届 开题材料模板(1)\分布式在线评测系统 任务书.doc'
$dst = 'D:\Remi\Desktop\Temp\stuManager\.tmp\thesis\base.docx'
$word = New-Object -ComObject Word.Application
$attached = $word.Documents.Count -gt 0
if (-not $attached) { $word.Visible = $false }
$word.DisplayAlerts = 0
$doc = $word.Documents.Open($src, $false, $true)
$doc.SaveAs2($dst, 12)
$doc.Close($false)
if (-not $attached) { $word.Quit() }
[System.Runtime.InteropServices.Marshal]::ReleaseComObject($word) | Out-Null
Write-Output ('saved ' + $dst + ' size=' + (Get-Item $dst).Length)