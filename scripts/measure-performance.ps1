param(
    [string]$Adb = "$env:USERPROFILE\Documents\Apps\platform-tools\adb.exe",
    [string]$Package = "dev.noloquideus.nothingplayer",
    [int]$Iterations = 5
)

$ErrorActionPreference = "Stop"
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb not found: $Adb" }

Write-Host "Connected devices"
& $Adb devices

Write-Host "Cold-start samples (ms)"
1..$Iterations | ForEach-Object {
    & $Adb shell am force-stop $Package
    $result = & $Adb shell am start -W -n "$Package/.MainActivity"
    $total = ($result | Select-String '^TotalTime:').ToString()
    Write-Output $total
}

Write-Host "Frame summary"
& $Adb shell dumpsys gfxinfo $Package | Select-String 'Stats since|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile'
