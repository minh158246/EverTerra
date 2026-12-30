param([string]$Run='pack-a',[switch]$Integrated)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path;Set-Location -LiteralPath $root
$dir=Join-Path $root "build/perf419-final/client-$Run";if(Test-Path -LiteralPath $dir){throw 'choose fresh QA directory'}
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin'
$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes","$dir/resourcepacks"|Out-Null
$modDir=if($Integrated){'build/perf419-final/modules'}else{'build/c9-p144.14/modules'}
$modules=Get-ChildItem $modDir -Filter '*.jar';if($modules.Count -ne 6){throw 'Need six base modules'}
$modules|Copy-Item -Destination "$dir/mods"
Copy-Item -LiteralPath "build/perf419-final/sound-events.txt","build/perf419-final/sound-resources.txt","build/perf419-final/removed-assets.txt" -Destination $dir
if(!$Integrated){
 Copy-Item -LiteralPath 'build/art418-final/EverTerra-Art418-Tiered-Textures.zip' -Destination "$dir/resourcepacks"
 @('resourcePacks:["file/EverTerra-Art418-Tiered-Textures.zip"]','incompatibleResourcePacks:[]','guiScale:3','chatVisibility:2','soundCategory_music:0')|Set-Content -LiteralPath "$dir/options.txt" -Encoding utf8NoBOM
}
$manifest=Get-Content build/art418-final/manifest.json -Raw|ConvertFrom-Json
$manifest|ForEach-Object {$rel=$_.path.Split('/resources/')[1];$id=$rel.Substring(7).Replace('everterra_next/','everterra_next:');$id+"\t"+$_.sha256After}|ForEach-Object {$_.Replace('\t',"`t")}|Set-Content "$dir/art415-hashes.tsv" -Encoding utf8NoBOM
(Get-Content build/art418-final/item-ids.json -Raw|ConvertFrom-Json)|Set-Content "$dir/art415-ids.txt" -Encoding utf8NoBOM
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$cp=($modules.FullName -join ';')+';'+$deps
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
@('-proc:none','--release','25','-encoding','UTF-8','-cp',$cp,'-d',"$dir/test-classes","$root/tools/alpha/perf419-final/AlphaClientTest.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item tools/alpha/fabric.mod.json "$dir/test-classes/fabric.mod.json"
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
$arguments=@($launch.jvm)+@('-Xmx3G','-XX:ActiveProcessorCount=4','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_alpha_client_test','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1600','--height','900','--graphicsBackend','opengl')
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(600000)){$proc.Kill();throw 'Isolated Art418 client timeout'}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 20
Write-Host "ART415 native exit $($proc.ExitCode)"
if($proc.ExitCode -ne 0){exit $proc.ExitCode}
if(!(Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'MYTHBENCH PASS' -Quiet)){throw 'Missing native visual PASS'}




