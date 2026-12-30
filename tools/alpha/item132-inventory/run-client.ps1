param([string]$Run='native-a',[Parameter(Mandatory)][string]$EverTerraJar,[int]$Start=0,[int]$End=3,[int]$FilmTicks=1560,[ValidateSet('LOW','MEDIUM','HIGH','ULTRA')][string]$Quality='ULTRA',[switch]$Sodium,[switch]$Modular,[switch]$ForceOnly,[switch]$WhirlpoolOnly,[string]$Java25='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot')
$ErrorActionPreference='Stop';$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path; Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-client-item132-inventory-$Run";if(Test-Path -LiteralPath $dir){throw 'Choose a new isolated QA run'}
$jdk=Join-Path $Java25 'bin';$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
$source=(Resolve-Path -LiteralPath "$root/build/alpha-server-native117-dedicated-a/world").Path
$allowed=(Resolve-Path -LiteralPath "$root/build").Path
if(!$source.StartsWith($allowed+'\',[StringComparison]::OrdinalIgnoreCase) -or !(Test-Path -LiteralPath "$source/level.dat")){throw 'Invalid isolated fixture'}
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes","$dir/saves","$dir/config"|Out-Null
Copy-Item -LiteralPath $source -Destination "$dir/saves/ArenaFilm" -Recurse
@("soundCategory_music:0.0","soundCategory_record:0.0","soundCategory_master:1.0","soundCategory_hostile:1.0")|Set-Content "$dir/options.txt" -Encoding Ascii
& python "$PSScriptRoot/patch-test-spawn.py" "$dir/saves/ArenaFilm/level.dat" -54684 265 -5418
if($LASTEXITCODE -ne 0){throw 'isolated spawn patch failed'}
@("quality=$Quality","cameraShake=1.0")|Set-Content "$dir/config/everterra-olympian-client.properties" -Encoding Ascii
$exact=(Resolve-Path -LiteralPath $EverTerraJar).Path
if($Modular){
 $moduleDir=Join-Path (Split-Path -Parent $exact) 'modules';$manifest=Get-Content -LiteralPath (Join-Path $moduleDir 'manifest.json') -Raw|ConvertFrom-Json
 if($manifest.modules.Count -ne 4){throw 'Expected exactly 4 modules'}
 foreach($m in $manifest.modules){$file=Join-Path $moduleDir $m.file;if((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant() -ne $m.sha256){throw 'Module checksum mismatch'};Copy-Item -LiteralPath $file -Destination "$dir/mods"}
}else{Copy-Item -LiteralPath $exact -Destination "$dir/mods/everterra-next.jar"}
$mods=@('build/preview28-test-deps/trinkets-4.2.1+26.3.jar','build/better-combat-test-deps/bettercombat-fabric-3.2.2+26.3.jar','build/better-combat-test-deps/cloth-config-fabric-26.3.172.jar','build/better-combat-test-deps/PlayerAnimationLibMerged-1.2.10+mc.26.3.jar')
if($Sodium){$mods+=@('build/alpha-client-olympian-weapons-preview53-better-combat-sodium/mods/sodium-fabric-0.9.3-beta.5+mc26.3.jar')}
foreach($m in $mods){Copy-Item -LiteralPath $m -Destination "$dir/mods"}
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
@('-cp',"$exact;$deps",'-d',"$dir/test-classes","$PSScriptRoot/AlphaClientTest.java","$PSScriptRoot/ArenaReviewCamera.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item -LiteralPath "$PSScriptRoot/fabric.mod.json" -Destination "$dir/test-classes/fabric.mod.json"
Copy-Item -LiteralPath "$PSScriptRoot/p127-camera.mixins.json" -Destination "$dir/test-classes/p127-camera.mixins.json"
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
$arguments=@($launch.jvm)+@('-Xmx3G','-XX:ActiveProcessorCount=4','-XX:TieredStopAtLevel=1','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_alpha_client_test','-Deverterra.alpha.profile=item132-inventory','-Deverterra.qa.audioKeyframes=true',"-Deverterra.qa.audioProbe=$root/build/preview128-audio-probe/process_audio_probe.exe",'-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Deverterra.qa.filmTicks=$FilmTicks","-Deverterra.qa.start=$Start","-Deverterra.qa.end=$End",'-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
if($ForceOnly){$arguments+='-Deverterra.qa.forceOnly=true'}
if($WhirlpoolOnly){$arguments+='-Deverterra.qa.whirlpoolOnly=true'}
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend','opengl')
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(2400000)){$proc.Kill();throw 'Isolated native combat client exceeded timeout'}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 30
if($proc.ExitCode -ne 0){Get-Content "$dir/stderr.txt" -Tail 20;exit $proc.ExitCode}
if(!(Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS P132 INVENTORY MODEL REVIEW' -Quiet)){throw 'Missing P120 client showcase PASS'}
