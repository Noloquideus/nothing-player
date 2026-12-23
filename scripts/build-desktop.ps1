param([switch]$SkipNative,[switch]$NoAudioDevice)
$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot\..").Path
Push-Location $root
try {
    if(!$SkipNative){& "$PSScriptRoot\prepare-desktop.ps1"}
    $env:Path="$root\desktop\build\vendor\wix;$env:Path"
    $tasks=@('-PdesktopOnly=true',':core:audio:test',':core:library:test',':core:playback:test',':core:visualization:test',':core:network:test',':desktop:desktopSmoke',':desktop:createDistributable',':desktop:packageExe',':desktop:packageMsi','--console=plain','--max-workers=4')
    if($NoAudioDevice){$tasks+='-PnoAudioDevice'}
    & .\gradlew.bat @tasks
    if($LASTEXITCODE -ne 0){throw 'Windows build or verification failed'}
    $output=Join-Path $root 'desktop\build\compose\binaries\main'
    $app=Join-Path $output 'app\Nothing Player'
    if(!(Test-Path "$app\Nothing Player.exe")){throw 'Missing Windows executable'}
    $portable=Join-Path $output 'NothingPlayer-Windows-x64-portable.zip'
    & tar.exe -a -cf $portable -C (Split-Path $app -Parent) (Split-Path $app -Leaf)
    if($LASTEXITCODE -ne 0){throw 'Portable ZIP failed'}
    Get-ChildItem "$output\exe\*.exe","$output\msi\*.msi",$portable | Select-Object Name,Length,FullName
} finally {Pop-Location}
