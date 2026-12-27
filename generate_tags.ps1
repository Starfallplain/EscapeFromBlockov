[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$MOD_ID = "escapefromblockov"
$ProjectRoot = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path }
$Root = "$ProjectRoot\src\main\resources"
$CsvPath = "$Root\items.csv"
$TagsDir = "$Root\data\$MOD_ID\tags\item"

New-Item -ItemType Directory -Force -Path $TagsDir | Out-Null

$byType = @{}
$allIds = @()

$lines = Get-Content -Path $CsvPath -Encoding UTF8
foreach ($line in $lines) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }

    $parts = $line -split ","
    if ($parts.Count -lt 2) { $parts = $line -split "`t" }

    $clean = $parts | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne "" }
    if ($clean.Count -lt 2) { continue }

    $id = $clean[0]
    if ($id -eq "ID" -or $id -eq "id") { continue }

    $type = if ($clean.Count -ge 3) { $clean[2] } else { "misc" }
    $allIds += $id

    if (-not $byType.ContainsKey($type)) { $byType[$type] = @() }
    $byType[$type] += "${MOD_ID}:$id"
}

# pc_cpu 已在 CSV，无需手动补；若以后从 CSV 删掉，再这里补

# 1. 按 Type 自动生成大类 tag
foreach ($type in $byType.Keys) {
    $values = @($byType[$type] | Sort-Object -Unique)
    $json = @{ values = $values } | ConvertTo-Json -Depth 3
    $tagFile = Join-Path $TagsDir "$type.json"
    [System.IO.File]::WriteAllText($tagFile, $json, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Tag written: $type.json ($($values.Count))"
}

# 2. 正交产出/分类 tag
$extraTags = @{
    "hardware" = @(
        "pc_cpu","ram_stick","graphics_card","power_cord","bundle_of_wires",
        "capacitor","electronic_components","electric_motor","radiator_helix",
        "flash_storage_module","usb_adapter","uhf_rfid_reader","server_ram_module"
    )
    "tool" = @(
        "electric_drill"
    )
    "daily" = @(
        "light_bulb"
    )
    "valuable" = @(
        "golden_smartphone","graphics_card","game_console","flash_storage_module"
    )
}

foreach ($tagName in $extraTags.Keys) {
    $values = @($extraTags[$tagName] | ForEach-Object { "${MOD_ID}:$_" } | Sort-Object -Unique)
    $json = @{ values = $values } | ConvertTo-Json -Depth 3
    $tagFile = Join-Path $TagsDir "$tagName.json"
    [System.IO.File]::WriteAllText($tagFile, $json, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Tag written: $tagName.json ($($values.Count))"
}
# 按分类 + Level 生成组合 tag
$idToLevel = @{}
foreach ($line in $lines) {
    if ([string]::IsNullOrWhiteSpace($line)) { continue }
    $parts = $line -split ","
    if ($parts.Count -lt 2) { $parts = $line -split "`t" }
    $clean = $parts | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne "" }
    if ($clean.Count -lt 2) { continue }
    $id = $clean[0]
    if ($id -eq "ID" -or $id -eq "id") { continue }
    $level = if ($clean.Count -ge 5) { $clean[4].ToLower() } else { "common" }
    $idToLevel[$id] = $level
}

foreach ($category in $extraTags.Keys) {
    $groups = @{}
    foreach ($id in $extraTags[$category]) {
        $level = if ($idToLevel.ContainsKey($id)) { $idToLevel[$id] } else { "common" }
        if (-not $groups.ContainsKey($level)) { $groups[$level] = @() }
        $groups[$level] += "${MOD_ID}:$id"
    }

    foreach ($level in $groups.Keys) {
        $tagName = "${category}_$level"
        $values = @($groups[$level] | Sort-Object -Unique)
        $json = @{ values = $values } | ConvertTo-Json -Depth 3
        $tagFile = Join-Path $TagsDir "$tagName.json"
        [System.IO.File]::WriteAllText($tagFile, $json, [System.Text.UTF8Encoding]::new($false))
        Write-Host "Tag written: $tagName.json ($($values.Count))"
    }
}
Write-Host "Done."