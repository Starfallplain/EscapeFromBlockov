$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$Root = "G:\project\EscapeFromBlockov"
$CsvPath = Join-Path $Root "src\main\resources\items.csv"
$HelperPath = Join-Path $Root "src\main\java\cn\starfallplain\escapefromblockov\ModItemsRegistryHelper.java"
$ItemsPath  = Join-Path $Root "src\main\java\cn\starfallplain\escapefromblockov\ModItems.java"

# 1. 从 CSV 读全部 id
$lines = Get-Content -Path $CsvPath -Encoding UTF8
$allIds = @()
foreach ($line in $lines) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }
    $parts = $line -split "`t"
    if ($parts.Count -lt 2) { $parts = $line -split "," }
    $cleanParts = $parts | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne "" }
    if ($cleanParts.Count -lt 1) { continue }
    $id = $cleanParts[0]
    if ($id -eq "ID" -or $id -eq "id") { continue }
    $allIds += $id
}

# 2. 扫描 ModItems.java 里单独注册的 id（registerSimpleItem("xxx") 或 registerItem("xxx"）
$itemsContent = Get-Content -Path $ItemsPath -Raw -Encoding UTF8
$manualIds = [regex]::Matches($itemsContent, 'register(?:Simple)?Item\s*\(\s*"([^"]+)"') | ForEach-Object { $_.Groups[1].Value }

# 3. 排除已手动注册的，得到 MISC_IDS
$miscIds = $allIds | Where-Object { $manualIds -notcontains $_ } | Select-Object -Unique

Write-Host "Total CSV: $($allIds.Count), Manual: $($manualIds.Count), Misc: $($miscIds.Count)"
Write-Host "Manual IDs: $($manualIds -join ', ')"

# 4. 生成新数组块
$indent = "        "
$itemsLines = $miscIds | ForEach-Object { "$indent`"$_`"" }
$newArray = "public static final String[] MISC_IDS = {`n" + ($itemsLines -join ",`n") + "`n    };"

# 5. 替换 ModItemsRegistryHelper.java 中的数组块
$helperContent = Get-Content -Path $HelperPath -Raw -Encoding UTF8
$pattern = 'public\s+static\s+final\s+String\[\]\s+MISC_IDS\s*=\s*\{[\s\S]*?\};'
if ($helperContent -notmatch $pattern) {
    throw "在 ModItemsRegistryHelper.java 中没找到 MISC_IDS = { ... }; 块，请检查格式"
}

$updated = [regex]::Replace($helperContent, $pattern, $newArray)
[System.IO.File]::WriteAllText($HelperPath, $updated, [System.Text.UTF8Encoding]::new($false))

Write-Host "已更新 ModItemsRegistryHelper.java"