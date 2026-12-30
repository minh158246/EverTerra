param([string]$Run='a')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path;Set-Location -LiteralPath $root
$dir=Join-Path $root "build/c9-p144.14/heavenstorm-$Run";if(Test-Path -LiteralPath $dir){throw 'choose fresh QA directory'}
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin'
$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
$modules=Get-ChildItem build/c9-p144.14/modules -Filter '*.jar';if($modules.Count -ne 6){throw 'Need six modules including Height Engine'}
$modules|Copy-Item -Destination "$dir/mods"
$trinkets=Resolve-Path build/preview28-test-deps/trinkets-4.2.1+26.3.jar;Copy-Item -LiteralPath $trinkets -Destination "$dir/mods"
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$cp=($modules.FullName -join ';')+';'+$trinkets.Path+';'+$deps
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
@('-proc:none','--release','25','-encoding','UTF-8','-cp',$cp,'-d',"$dir/test-classes","$root/tools/alpha/heavenstorm-zeus/AlphaClientTest.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item tools/alpha/fabric.mod.json "$dir/test-classes/fabric.mod.json"
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
$arguments=@($launch.jvm)+@('-Xmx3G','-XX:ActiveProcessorCount=4','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_alpha_client_test','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend','opengl')
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(600000)){$proc.Kill();throw 'Isolated Heavenstorm client timeout'}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 30
Write-Host "HEAVENSTORM native exit $($proc.ExitCode)"
if($proc.ExitCode -ne 0){exit $proc.ExitCode}
if(!(Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS heavenstorm-zeus' -Quiet)){throw 'Missing Heavenstorm PASS'}
