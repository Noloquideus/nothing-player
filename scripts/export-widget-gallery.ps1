param(
    [Parameter(Mandatory=$true)][string]$Serial,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path "$PSScriptRoot\..").Path
$names = @('music-control-compact','music-control-expanded','audio-dna-compact','audio-dna-expanded','recognize','vinyl','dsp-quick-switch','music-radar','lyrics-live','listening-wrapped')
$adb = (Get-Command adb -ErrorAction Stop).Source
$connected = (& $adb -s $Serial get-state 2>$null)
if($LASTEXITCODE -ne 0 -or $connected -ne 'device'){ throw "ADB device $Serial is not connected/authorized" }
Push-Location $root
try {
    if(!$SkipBuild){
        & .\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
        if($LASTEXITCODE -ne 0){throw 'Android build failed'}
    }
    & $adb -s $Serial install -r app/build/outputs/apk/debug/app-debug.apk
    if($LASTEXITCODE -ne 0){throw 'Debug install failed (never uninstall or downgrade)'}
    & $adb -s $Serial install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    if($LASTEXITCODE -ne 0){throw 'Instrumentation install failed'}
    $result = & $adb -s $Serial shell am instrument -w -e class dev.noloquideus.nothingplayer.widget.WidgetGalleryAndroidTest dev.noloquideus.nothingplayer.debug.test/androidx.test.runner.AndroidJUnitRunner
    $result | Write-Output
    if($LASTEXITCODE -ne 0 -or ($result -join "`n") -notmatch 'OK \(1 test\)'){throw 'Widget gallery export test failed'}
    # Read only files created by the instrumentation test. Native stdout remains binary on Windows.
    $staging = New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) ('nothing-widget-gallery-'+[Guid]::NewGuid().ToString('N')))
    foreach($name in $names){
        $info = [Diagnostics.ProcessStartInfo]::new()
        $info.FileName = $adb
        foreach($argument in @('-s',$Serial,'exec-out','run-as','dev.noloquideus.nothingplayer.debug','cat',"cache/widget_gallery/$name.png")){$info.ArgumentList.Add($argument)}
        $info.UseShellExecute = $false
        $info.CreateNoWindow = $true
        $info.RedirectStandardOutput = $true
        $proc = [Diagnostics.Process]::Start($info)
        $target = Join-Path $staging.FullName "$name.png"
        $stream = [IO.File]::Create($target)
        try{$proc.StandardOutput.BaseStream.CopyTo($stream)}finally{$stream.Dispose()}
        $proc.WaitForExit()
        if($proc.ExitCode -ne 0){throw "Failed to read $name"}
        $bytes = [IO.File]::ReadAllBytes($target)
        if($bytes.Length -lt 100 -or [Convert]::ToHexString([byte[]]$bytes[0..7]) -ne '89504E470D0A1A0A'){throw "Invalid PNG $name"}
    }
    $out = New-Item -Path 'docs/screenshots/widgets' -ItemType Directory -Force
    foreach($name in $names){Copy-Item -LiteralPath (Join-Path $staging.FullName "$name.png") -Destination $out.FullName -Force}
    Get-ChildItem -LiteralPath $out.FullName -Filter '*.png' | Select-Object Name,Length
} finally {Pop-Location}