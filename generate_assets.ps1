[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$MOD_ID = "escapefromblockov"
$Root = "src\main\resources"
$CsvPath = "$Root\items.csv"

$ModelsDir = "$Root\assets\$MOD_ID\models\item"
$LangDir = "$Root\assets\$MOD_ID\lang"

New-Item -ItemType Directory -Force -Path $ModelsDir | Out-Null
New-Item -ItemType Directory -Force -Path $LangDir | Out-Null

$lines = Get-Content -Path $CsvPath -Encoding UTF8
$zh = @{}

foreach ($line in $lines) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }

    $parts = $line -split "`t"
    if ($parts.Count -lt 2) { $parts = $line -split "," }

    $cleanParts = $parts | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne "" }
    if ($cleanParts.Count -lt 2) { continue }

    $id = $cleanParts[0]
    $name = $cleanParts[1]

    if ($id -eq "ID" -or $id -eq "id") { continue }

    $model = @"
{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "${MOD_ID}:item/$id"
  }
}
"@
    Set-Content -Path "$ModelsDir\$id.json" -Value $model -Encoding UTF8

    $zh["item.$MOD_ID.$id"] = $name
}

$json = $zh | ConvertTo-Json -Depth 2
[System.IO.File]::WriteAllText((Join-Path (Get-Location) "$LangDir\zh_cn.json"), $json, [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText((Join-Path (Get-Location) "$LangDir\en_us.json"), $json, [System.Text.UTF8Encoding]::new($false))

Write-Host "Done. Total: $($zh.Count) items"