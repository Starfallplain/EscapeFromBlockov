[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$MOD_ID = "escapefromblockov"
$ProjectRoot = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
$Root = "$ProjectRoot\src\main\resources"
$CsvPath = "$Root\items.csv"

$ModelsDir = "$Root\assets\$MOD_ID\models\item"
$LangDir   = "$Root\assets\$MOD_ID\lang"

New-Item -ItemType Directory -Force -Path $ModelsDir | Out-Null
New-Item -ItemType Directory -Force -Path $LangDir | Out-Null

$lines = Get-Content -Path $CsvPath -Encoding UTF8
$zh = [ordered]@{}

foreach ($line in $lines) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }

    # 逗号优先，Tab 兼容
    $parts = $line -split ","
    if ($parts.Count -lt 2) { $parts = $line -split "`t" }

    $cleanParts = $parts | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne "" }
    if ($cleanParts.Count -lt 2) { continue }

    $id   = $cleanParts[0]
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

# 读取旧翻译，只更新 CSV 物品；不删除协作者已有键；输出按 key 排序
foreach ($locale in "zh_cn", "en_us") {
    $path = "$LangDir\$locale.json"
    $entries = @{}

    if (Test-Path -LiteralPath $path) {
        $existing = Get-Content -Raw -Encoding UTF8 -LiteralPath $path | ConvertFrom-Json -ErrorAction Stop
        foreach ($property in $existing.PSObject.Properties) {
            $entries[$property.Name] = $property.Value
        }
    }

    foreach ($key in $zh.Keys) {
        if ($locale -eq "zh_cn" -or !$entries.ContainsKey($key)) {
            $entries[$key] = $zh[$key]
        }
    }

    $sorted = [ordered]@{}
    foreach ($key in ($entries.Keys | Sort-Object)) {
        $sorted[$key] = $entries[$key]
    }

    [System.IO.File]::WriteAllText(
        $path,
        ($sorted | ConvertTo-Json -Depth 2),
        [System.Text.UTF8Encoding]::new($false)
    )
}

Write-Host "Done. Total: $($zh.Count) items"