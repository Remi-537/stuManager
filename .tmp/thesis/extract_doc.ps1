$ErrorActionPreference = 'Stop'
$dir = 'D:\Remi\Desktop\DocumentInDesktop\document\大学资料\2027届 开题材料模板(1)'
$out = 'D:\Remi\Desktop\Temp\stuManager\.tmp\thesis'
$jobs = @(
  @{ n='kaiti';  i=Join-Path $dir '分布式在线评测系统 开题报告.doc'; o=Join-Path $out 'kaiti.txt' },
  @{ n='wenxian';i=Join-Path $dir '分布式在线评测系统 文献综述.doc'; o=Join-Path $out 'wenxian.txt' },
  @{ n='renwu';  i=Join-Path $dir '分布式在线评测系统 任务书.doc'; o=Join-Path $out 'renwu_existing.txt' }
)
$word = New-Object -ComObject Word.Application
$attached = $word.Documents.Count -gt 0
Write-Output ('attached_to_running=' + $attached)
if (-not $attached) { $word.Visible = $false }
$word.DisplayAlerts = 0
foreach ($j in $jobs) {
  try {
    $doc = $word.Documents.Open($j.i, $false, $true)
    $t = $doc.Content.Text
    [System.IO.File]::WriteAllText($j.o, $t, (New-Object System.Text.UTF8Encoding($false)))
    $doc.Close($false)
    Write-Output ('OK ' + $j.n + ' chars=' + $t.Length)
  } catch { Write-Output ('FAIL ' + $j.n + ': ' + $_.Exception.Message) }
}
if (-not $attached) { $word.Quit() }
[System.Runtime.InteropServices.Marshal]::ReleaseComObject($word) | Out-Null