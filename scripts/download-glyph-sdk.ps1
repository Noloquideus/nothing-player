param(
    [string]$Destination = (Join-Path $PSScriptRoot "..\app\libs\glyph-matrix-sdk-2.0.aar")
)

$ErrorActionPreference = "Stop"
$commit = "8ee807a9312a640b0d43051450924e3446bc1d78"
$expectedHash = "329393019DB5F0F987C6245855D13FA273D06756C68829CA0F6AE686BA336DA1"
$url = "https://raw.githubusercontent.com/Nothing-Developer-Programme/Glyph-Developer-Kit/$commit/sdk/glyph-matrix-sdk-2.0.aar"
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
