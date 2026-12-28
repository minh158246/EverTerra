param([string]$Run='native-a',[string]$EverTerraJar='build/preview119-artemis-combat/everterra-p119-artemis-test.jar',[string]$Java25='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot',[switch]$Sodium)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-client-artemis119-$Run"
if(Test-Path -LiteralPath $dir){throw 'Choose a new isolated QA run'}
$jdk=Join-Path $Java25 'bin'
$launch=Get-Content 'build/alpha-client-launch.json' -Raw|ConvertFrom-Json
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
$exact=(Resolve-Path -LiteralPath $EverTerraJar).Path
Copy-Item -LiteralPath $exact -Destination "$dir/mods/everterra-next.jar"
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$mods=@('build/preview28-test-deps/trinkets-4.2.1+26.3.jar')
if($Sodium){$mods+=@('build/alpha-client-olympian-weapons-preview53-better-combat-sodium/mods/sodium-fabric-0.9.3-beta.5+mc26.3.jar','build/better-combat-test-deps/bettercombat-fabric-3.2.2+26.3.jar','build/better-combat-test-deps/cloth-config-fabric-26.3.172.jar','build/better-combat-test-deps/PlayerAnimationLibMerged-1.2.10+mc.26.3.jar')}
foreach($m in $mods){Copy-Item -LiteralPath $m -Destination "$dir/mods"}
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
@('-cp',"$exact;$deps",'-d',"$dir/test-classes","$PSScriptRoot/AlphaClientTest.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"
if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item -LiteralPath "$PSScriptRoot/../fabric.mod.json" -Destination "$dir/test-classes/fabric.mod.json"
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
$arguments=@($launch.jvm)+@('-Xmx2300M','-XX:ActiveProcessorCount=4','-XX:TieredStopAtLevel=1','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_alpha_client_test','-Deverterra.alpha.profile=artemis119','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend','opengl')
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(900000)){$proc.Kill();throw 'Isolated Artemis native client exceeded timeout'}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 30
if($proc.ExitCode -ne 0){Get-Content "$dir/stderr.txt" -Tail 20; exit $proc.ExitCode}
if(!(Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS ARTEMIS119 CLIENT' -Quiet)){throw 'Missing Artemis client smoke PASS'}
