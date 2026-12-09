$ErrorActionPreference = 'Stop'

$version = '4.0'
$expectedSha256 = '3DF5124D5AD3A98312FFD7BA6A9B36230E4F8A3E66D3CE0F425E336C32D216EB'
$url = "https://sourceforge.net/projects/lame/files/lame/$version/lame-$version.tar.gz/download"
$repoRoot = Split-Path -Parent $PSScriptRoot
$vendorRoot = Join-Path $repoRoot 'app\src\main\cpp\vendor'
$destination = Join-Path $vendorRoot 'lame'
$tempRoot = Join-Path ([System.IO.Path]::GetTempPath()) ("nothing-player-lame-" + [Guid]::NewGuid().ToString('N'))
$archive = Join-Path $tempRoot "lame-$version.tar.gz"
$extractRoot = Join-Path $tempRoot 'extract'

try {
    New-Item -ItemType Directory -Force -Path $tempRoot, $extractRoot, $vendorRoot | Out-Null
    $curl = Get-Command curl.exe -ErrorAction SilentlyContinue
    if (-not $curl) { $curl = Get-Command curl -ErrorAction Stop }
    & $curl.Source -L --fail --retry 3 $url -o $archive
    if ($LASTEXITCODE -ne 0) { throw "LAME download failed with exit code $LASTEXITCODE" }
    $actual = (Get-FileHash -Algorithm SHA256 -LiteralPath $archive).Hash
    if ($actual -ne $expectedSha256) { throw "LAME checksum mismatch: $actual" }
    tar -xzf $archive -C $extractRoot
    if ($LASTEXITCODE -ne 0) { throw 'Unable to extract LAME source' }
    $source = Join-Path $extractRoot "lame-$version"
    if (-not (Test-Path -LiteralPath (Join-Path $source 'COPYING'))) { throw 'LAME license file is missing' }
    if (Test-Path -LiteralPath $destination) { Remove-Item -LiteralPath $destination -Recurse -Force }
    Move-Item -LiteralPath $source -Destination $destination
    Write-Output "Installed LAME $version at $destination"
} finally {
    if (Test-Path -LiteralPath $tempRoot) { Remove-Item -LiteralPath $tempRoot -Recurse -Force }
}
