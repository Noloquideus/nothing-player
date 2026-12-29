param(
    [switch]$SkipNative,
    [switch]$NoAudioDevice,
    [string]$Version = $(if($env:DESKTOP_VERSION){$env:DESKTOP_VERSION}else{'0.10.55'})
)
$ErrorActionPreference='Stop'
# jpackage's Windows installers require a numeric, three-part MSI product version.
if($Version -notmatch '^(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,4})\z'){
    throw "Invalid Windows package version: $Version (expected major.minor.patch)"
}
$parts=$Version.Split('.') | ForEach-Object {[int]$_}
if($parts[0] -gt 255 -or $parts[1] -gt 255 -or $parts[2] -gt 65535){throw "Windows package version exceeds MSI limits: $Version"}
$root=(Resolve-Path "$PSScriptRoot\..").Path
$previousVersion=$env:DESKTOP_VERSION
$env:DESKTOP_VERSION=$Version
Push-Location $root
try {
    if(!$SkipNative){& "$PSScriptRoot\prepare-desktop.ps1"}
    $env:Path="$root\desktop\build\vendor\wix;$env:Path"
    $tasks=@('-PdesktopOnly=true',':core:audio:test',':core:library:test',':core:playback:test',':core:visualization:test',':core:network:test',':desktop:test',':desktop:desktopSmoke',':desktop:createDistributable',':desktop:packageExe',':desktop:packageMsi','--console=plain','--max-workers=4')
    if($NoAudioDevice){$tasks+='-PnoAudioDevice'}
    & .\gradlew.bat @tasks
    if($LASTEXITCODE -ne 0){throw 'Windows build or verification failed'}
    $output=Join-Path $root 'desktop\build\compose\binaries\main'
    $app=Join-Path $output 'app\Nothing Player'
    $launcher=Join-Path $app 'Nothing Player.exe'
    $exe=Join-Path $output "exe\Nothing Player-$Version.exe"
    $msi=Join-Path $output "msi\Nothing Player-$Version.msi"
    foreach($file in @($launcher,$exe,$msi)){
        if(!(Test-Path -LiteralPath $file -PathType Leaf) -or (Get-Item -LiteralPath $file).Length -eq 0){throw "Missing or empty Windows package: $file"}
    }
    # Verify native resources, not just the presence of the source ICO file.
    Add-Type -AssemblyName System.Drawing
    foreach($file in @($launcher,$exe)){
        $icon=[Drawing.Icon]::ExtractAssociatedIcon((Resolve-Path -LiteralPath $file).Path)
        if(!$icon){throw "Missing native icon: $file"}
        $bitmap=$icon.ToBitmap()
        try {
            $red=0; $white=0; $dark=0
            for($y=0;$y -lt $bitmap.Height;$y++){
                for($x=0;$x -lt $bitmap.Width;$x++){
                    $c=$bitmap.GetPixel($x,$y)
                    if($c.R -gt 190 -and $c.G -lt 100 -and $c.B -lt 100){$red++}
                    if($c.R -gt 210 -and $c.G -gt 210 -and $c.B -gt 210){$white++}
                    if($c.R -lt 45 -and $c.G -lt 45 -and $c.B -lt 45 -and $c.A -gt 200){$dark++}
                }
            }
            if($red -lt 2 -or $white -lt 8 -or $dark -lt 25){throw "Unexpected native icon: $file"}
        } finally { $bitmap.Dispose(); $icon.Dispose() }
    }
    # Exercise the shipped app image rather than only the Gradle development classpath.
    $smokeArguments=@('--self-test')
    if($NoAudioDevice){$smokeArguments+='--no-device'}
    $smoke=Start-Process -FilePath $launcher -ArgumentList $smokeArguments -WorkingDirectory $env:TEMP -WindowStyle Hidden -PassThru -Wait
    if($smoke.ExitCode -ne 0){throw "Packaged Windows launcher self-test failed: $($smoke.ExitCode)"}
    $portable=Join-Path $output 'NothingPlayer-Windows-x64-portable.zip'
    & tar.exe -a -cf $portable -C (Split-Path $app -Parent) (Split-Path $app -Leaf)
    if($LASTEXITCODE -ne 0){throw 'Portable ZIP failed'}
    $archiveEntries=@(& tar.exe -tf $portable)
    if($LASTEXITCODE -ne 0){throw 'Portable ZIP cannot be read'}
    foreach($entry in @('Nothing Player/Nothing Player.exe','Nothing Player/runtime/bin/java.dll','Nothing Player/app/resources/ffmpeg.exe','Nothing Player/app/resources/nothing_windows_audio.dll','Nothing Player/app/resources/nothing_browser_host.exe')){
        if($entry -notin $archiveEntries){throw "Portable ZIP missing required file: $entry"}
    }
    Get-Item -LiteralPath @($exe,$msi,$portable) | Select-Object Name,Length,FullName
} finally {
    $env:DESKTOP_VERSION=$previousVersion
    Pop-Location
}
