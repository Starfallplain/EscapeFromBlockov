[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$MOD_ID = "escapefromblockov"
$Root = "src\main\resources"
$CsvPath = "$Root\items.csv"
$TargetDir = "$Root\assets\$MOD_ID\textures\item"
$SourceDir = "G:\project\EscapeFromBlockov\raw_textures"

New-Item -ItemType Directory -Force -Path $TargetDir | Out-Null

$lines = Get-Content -Path $CsvPath -Encoding UTF8
$copied = 0
$skipped = 0
$missing = @()

foreach ($line in $lines) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }

    $parts = $line -split "`t"
    if ($parts.Count -lt 2) { $parts = $line -split "," }

    $cleanParts = $parts | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne "" }
    if ($cleanParts.Count -lt 2) { continue }

    $id = $cleanParts[0]
    if ($id -eq "ID" -or $id -eq "id") { continue }

    $target = Join-Path $TargetDir "$id.png"

    if (Test-Path $target) {
        $skipped++
        continue
    }

    # 找任意扩展名的同名文件
    $src = Get-ChildItem -Path $SourceDir -File | Where-Object {
        $_.BaseName -eq $id
    } | Select-Object -First 1

    if ($null -ne $src) {
        Copy-Item $src.FullName $target -Force
        $copied++
    } else {
        $missing += $id
    }
}

Write-Host "Copied: $copied, Skipped(existing): $skipped"
if ($missing.Count -gt 0) {
    Write-Host "Missing textures for:"
    $missing | ForEach-Object { Write-Host "  $_" }
}