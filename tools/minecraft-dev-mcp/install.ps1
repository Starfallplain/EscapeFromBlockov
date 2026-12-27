$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$csc = Join-Path $env:WINDIR "Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if (-not (Test-Path $csc)) {
    throw "csc.exe not found at $csc (requires Windows .NET Framework 4.x)"
}
$bin = Join-Path $root "bin"
New-Item -ItemType Directory -Force -Path $bin | Out-Null
$out = Join-Path $bin "Win32Helper.exe"
$src = Join-Path $root "win32\Win32Helper.cs"
$refs = @(
    "/r:System.dll",
    "/r:System.Core.dll",
    "/r:System.Drawing.dll",
    "/r:System.Management.dll",
    "/r:System.Web.Extensions.dll"
)
& $csc /nologo /platform:x64 /optimize+ /target:exe "/out:$out" @refs $src
if ($LASTEXITCODE -ne 0) {
    throw "Win32Helper compilation failed with exit code $LASTEXITCODE"
}
Write-Host "Built $out"
