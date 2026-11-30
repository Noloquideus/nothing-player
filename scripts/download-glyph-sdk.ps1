param(
    [string]$Destination = (Join-Path $PSScriptRoot "..\app\libs\glyph-matrix-sdk-2.0.aar")
)

$ErrorActionPreference = "Stop"
$commit = "999b1143a6bff0dd79db11d21b92c15c56a346b1"
$expectedHash = "BE00EE9CD7115F6B11984C6E31FE98E298FB726940D1555063610685EF3BBF29"
$url = "https://raw.githubusercontent.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit/$commit/glyph-matrix-sdk-2.0.aar"
$resolvedDestination = [System.IO.Path]::GetFullPath($Destination)
$destinationDirectory = Split-Path -Parent $resolvedDestination
$temporary = "$resolvedDestination.download"

New-Item -ItemType Directory -Force -Path $destinationDirectory | Out-Null
try {
    Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $temporary
    $actualHash = (Get-FileHash -Algorithm SHA256 $temporary).Hash
    if ($actualHash -ne $expectedHash) {
        throw "Glyph SDK checksum mismatch. Expected $expectedHash, got $actualHash"
    }
    Move-Item -Force -LiteralPath $temporary -Destination $resolvedDestination
    Write-Output "Verified Glyph Matrix SDK: $resolvedDestination"
} finally {
    Remove-Item -Force -LiteralPath $temporary -ErrorAction SilentlyContinue
}
