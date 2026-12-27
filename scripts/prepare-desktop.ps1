$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot\..").Path
$build=Join-Path $root 'desktop\build'
$vendor=Join-Path $build 'vendor'
$runtime=Join-Path $build 'runtime\windows-x64'
New-Item -ItemType Directory -Force $vendor,$runtime | Out-Null
function Fetch-Verified($url,$file,$sha) {
    if(!(Test-Path -LiteralPath $file)){Invoke-WebRequest $url -OutFile $file}
    if((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant() -ne $sha){throw "Hash mismatch: $file"}
}
$ffzip=Join-Path $vendor 'ffmpeg-8.1.2.zip'
Fetch-Verified 'https://github.com/GyanD/codexffmpeg/releases/download/8.1.2/ffmpeg-8.1.2-full_build-shared.zip' $ffzip '274923c68904a9b76c73b908f57923dafba81155856cd742138515ded570d066'
$ff=Join-Path $vendor 'ffmpeg-8.1.2-full_build-shared'
if(!(Test-Path "$ff\bin\avfilter-11.dll")){Expand-Archive -LiteralPath $ffzip -DestinationPath $vendor -Force}
$wixzip=Join-Path $vendor 'wix314-binaries.zip'
Fetch-Verified 'https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip' $wixzip '6ac824e1642d6f7277d0ed7ea09411a508f6116ba6fae0aa5f2c7daa2ff43d31'
$wix=Join-Path $vendor 'wix'
if(!(Test-Path "$wix\candle.exe")){Expand-Archive -LiteralPath $wixzip -DestinationPath $wix -Force}
Copy-Item "$ff\bin\*.dll" $runtime -Force
Copy-Item "$ff\bin\ffmpeg.exe","$ff\bin\ffprobe.exe" $runtime -Force
Copy-Item "$ff\LICENSE" (Join-Path $runtime "FFMPEG-LICENSE.txt") -Force
# Official whisper.cpp CPU runtime is optional at execution time; model weights are not bundled.
$whisperZip=Join-Path $vendor 'whisper-v1.8.2-x64.zip'
Fetch-Verified 'https://github.com/ggml-org/whisper.cpp/releases/download/v1.8.2/whisper-bin-x64.zip' $whisperZip 'b1514ebc099765e39fa37eb780b92a140a94c86bb0b3b3d98226b38825979732'
$whisperVendor=Join-Path $vendor 'whisper-1.8.2'
if(!(Test-Path "$whisperVendor\Release\whisper-cli.exe")){Expand-Archive -LiteralPath $whisperZip -DestinationPath $whisperVendor -Force}
$whisperRuntime=Join-Path $runtime 'whisper'
New-Item -ItemType Directory -Force $whisperRuntime | Out-Null
Copy-Item "$whisperVendor\Release\whisper-cli.exe","$whisperVendor\Release\ggml*.dll","$whisperVendor\Release\whisper.dll" $whisperRuntime -Force
Copy-Item "$root\desktop\third-party\WHISPER-MIT.txt" $whisperRuntime -Force
$vswhere=Join-Path ([Environment]::GetEnvironmentVariable('ProgramFiles(x86)')) 'Microsoft Visual Studio\Installer\vswhere.exe'
$vs=& $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
if(!$vs){throw 'Visual Studio C++ Build Tools missing'}
# Import MSVC environment into this process only.
$vc=Join-Path $vs 'VC\Auxiliary\Build\vcvars64.bat'
$envLines=cmd.exe /d /c ('call "'+$vc+'" >nul && set')
foreach($line in $envLines){if($line -match '^([^=]+)=(.*)$'){[Environment]::SetEnvironmentVariable($Matches[1],$Matches[2],'Process')}}
$jdk=$env:JAVA_HOME
if(!$jdk){$jdk=Split-Path (Split-Path (Get-Command java.exe).Source -Parent) -Parent}
if(!(Test-Path "$jdk\include\jni.h")){throw 'JDK headers missing'}
$cpp=Join-Path $root 'app\src\main\cpp'
$native=Join-Path $root 'desktop\src\main\cpp'
$obj=Join-Path $build 'native-objects'
New-Item -ItemType Directory -Force $obj | Out-Null
function Compile($name,$source,$include,$linkFlags) {
    $artifact=Join-Path $runtime "$name.dll"
    $args=@('/nologo','/LD','/O2','/std:c++17','/EHsc','/MD','/D_CRT_SECURE_NO_WARNINGS','/D_USE_MATH_DEFINES',"/I$jdk\include","/I$jdk\include\win32","/Fo$obj\$name.obj",$source)
    foreach($d in $include){$args+="/I$d"}
    $args+=@('/link',"/OUT:$artifact","/IMPLIB:$obj\$name.lib")
    $args+=$linkFlags
    & cl.exe @args
    if($LASTEXITCODE -ne 0){throw "Native compile failed: $name"}
}
Compile 'nothing_windows_audio' "$native\WindowsAudio.cpp" @() @('ole32.lib','uuid.lib','propsys.lib','crypt32.lib')
Compile 'nothing_faust_dsp' "$cpp\FaustDspJni.cpp" @($cpp) @()
Compile 'nothing_sotf_dsp' "$cpp\SotfDspJni.cpp" @($cpp) @()
$ebur=Join-Path $cpp 'vendor\libebur128'
& cl.exe /nologo /c /O2 /MD /TC /D_USE_MATH_DEFINES /D_CRT_SECURE_NO_WARNINGS "/I$ebur\queue" "/Fo$obj\ebur128.obj" "$ebur\ebur128.c"
if($LASTEXITCODE -ne 0){throw 'libebur128 compile failed'}
Compile 'nothing_loudness' "$cpp\LoudnessMeterJni.cpp" @($ebur) @("$obj\ebur128.obj")
Copy-Item "$ebur\COPYING" (Join-Path $runtime 'LIBEBUR128-LICENSE.txt') -Force
Compile 'nothing_ffmpeg'  "$cpp\FfmpegAudioEngineJni.cpp" @("$ff\include") @()
$rust=Join-Path $root 'app\src\main\rust\sotfbridge\Cargo.toml'
$env:CARGO_TARGET_DIR=Join-Path $build 'rust-target'
cargo build --manifest-path $rust --target x86_64-pc-windows-msvc --release --locked
if($LASTEXITCODE -ne 0){throw 'SotF Rust build failed'}
Copy-Item "$env:CARGO_TARGET_DIR\x86_64-pc-windows-msvc\release\nothing_sotf_bridge.dll" $runtime -Force
$browserHost=Join-Path $root 'desktop\src\main\rust\browserhost\Cargo.toml'
cargo test --manifest-path $browserHost --target x86_64-pc-windows-msvc --locked
if($LASTEXITCODE -ne 0){throw 'Browser native host tests failed'}
cargo build --manifest-path $browserHost --target x86_64-pc-windows-msvc --release --locked
if($LASTEXITCODE -ne 0){throw 'Browser native host build failed'}
Copy-Item "$env:CARGO_TARGET_DIR\x86_64-pc-windows-msvc\release\nothing_browser_host.exe" $runtime -Force
Copy-Item "$root\LICENSE","$root\THIRD_PARTY_NOTICES.md" $runtime -Force
Write-Output "Windows runtime prepared at $runtime"
