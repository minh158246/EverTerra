param([string]$Run='a',[switch]$Sodium)
$ErrorActionPreference='Stop';$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path;Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-client-height133-$Run";if(Test-Path -LiteralPath $dir){throw 'choose fresh isolated test directory'}
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin';$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
Copy-Item -LiteralPath 'build/alpha-client-item132-inventory-review-b/options.txt' -Destination "$dir/options.txt"
$base=Join-Path $root 'build/preview132-inventory-a/everterra-next-1.0.0-preview-132-inventory-art.jar'
Copy-Item 'build/preview133-height14400-c/modules/*.jar' -Destination "$dir/mods"
'EverTerra-Height14400-v1:24/16/24;section-int;X/Z=8000000' | Set-Content "$dir/everterra-height14400.profile" -Encoding Ascii
if($Sodium){Copy-Item -LiteralPath 'build/alpha-client-olympian-weapons-preview53-better-combat-sodium/mods/sodium-fabric-0.9.3-beta.5+mc26.3.jar' -Destination "$dir/mods"}
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
@('-proc:none','-cp',"$base;$deps",'-d',"$dir/test-classes","$PSScriptRoot/AlphaClientTest.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item -LiteralPath "$PSScriptRoot/client.fabric.mod.json" -Destination "$dir/test-classes/fabric.mod.json"
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
$arguments=@($launch.jvm)+@('-Xmx3G','-XX:ActiveProcessorCount=4','-XX:TieredStopAtLevel=1','-Deverterra.height14400=true','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_alpha_client_test','-Deverterra.alpha.profile=height14400','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend',$(if($Sodium){'opengl'}else{'vulkan'}))
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
Write-Host "HEIGHT14400 NATIVE CLIENT PID $($proc.Id)"
if(!$proc.WaitForExit(600000)){$proc.Kill();throw 'Isolated native height client timeout'}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 35
if($proc.ExitCode -ne 0){Get-Content "$dir/stderr.txt" -Tail 20;exit $proc.ExitCode}
if(!(Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS P133 HEIGHT' -Quiet)){throw 'Missing client PASS'}



