$ErrorActionPreference = "Stop"

$Root = "G:\project\EscapeFromTarkov"
$OldModId = "escapefromblockov"
$NewModId = "escapefromblockov"
$OldDisplay = "escapefromblockov"
$NewDisplay = "EscapeFromBlockov"
$OldDisplaySpace = "Escape From Blockov"
$NewDisplaySpace = "Escape From Blockov"
$OldPkg = "cn.starfallplain.escapefromblockov"
$NewPkg = "cn.starfallplain.escapefromblockov"

Set-Location $Root

$files = Get-ChildItem -Recurse -File | Where-Object {
    $_.FullName -notmatch '\\(\.gradle|build|run|\.git|\.idea)\\' -and
    @(".java",".json",".toml",".properties",".gradle",".md",".ps1") -contains $_.Extension
}

foreach ($file in $files) {
    $content = Get-Content -Path $file.FullName -Raw -Encoding UTF8
    if ($null -eq $content) { continue }
    $new = $content `
        -replace [regex]::Escape($OldModId), $NewModId `
        -replace [regex]::Escape($OldDisplay), $NewDisplay `
        -replace [regex]::Escape($OldDisplaySpace), $NewDisplaySpace `
        -replace [regex]::Escape($OldPkg), $NewPkg `
        -replace [regex]::Escape($OldPkg.Replace(".", "/")), $NewPkg.Replace(".", "/")
    if ($new -ne $content) {
        [System.IO.File]::WriteAllText($file.FullName, $new, [System.Text.UTF8Encoding]::new($false))
        Write-Host "�����ļ�: $($file.FullName)"
    }
}

$javaRoot = Join-Path $Root "src\main\java"
Get-ChildItem $javaRoot -Recurse -File | ForEach-Object {
    if ($_.Name -eq "escapefromblockov.java") { Rename-Item $_.FullName "EscapeFromBlockov.java" }
    if ($_.Name -eq "escapefromblockovClient.java") { Rename-Item $_.FullName "EscapeFromBlockovClient.java" }
}

$oldPkgPath = Join-Path $javaRoot ($OldPkg.Replace(".", "\"))
$newPkgPath = Join-Path $javaRoot ($NewPkg.Replace(".", "\"))
if (Test-Path $oldPkgPath) {
    Move-Item $oldPkgPath $newPkgPath
    Write-Host "��������Ŀ¼: $oldPkgPath -> $newPkgPath"
}

$oldAsset = Join-Path $Root "src\main\resources\assets\$OldModId"
$newAsset = Join-Path $Root "src\main\resources\assets\$NewModId"
if (Test-Path $oldAsset) {
    Move-Item $oldAsset $newAsset
    Write-Host "��������ԴĿ¼: $oldAsset -> $newAsset"
}

$oldData = Join-Path $Root "src\main\resources\data\$OldModId"
$newData = Join-Path $Root "src\main\resources\data\$NewModId"
if (Test-Path $oldData) {
    Move-Item $oldData $newData
    Write-Host "����������Ŀ¼: $oldData -> $newData"
}

Write-Host "ȫ����ɣ�"