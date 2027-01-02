param([Parameter(Mandatory)][string]$Tag,[Parameter(Mandatory)][string]$Trial)
$ErrorActionPreference='Stop'
if($Tag -notmatch '^[a-z]+[0-9]+$' -or $Trial -notmatch '^[a-z0-9-]+$'){throw 'Choose fresh test labels'}
$project=(Resolve-Path "$PSScriptRoot/..").Path
Set-Location -LiteralPath $project
$dir=Join-Path $project "build/zhulong/$Tag/client-$Trial"
if(Test-Path -LiteralPath $dir){throw 'Fresh C9 fixture only'}
New-Item -ItemType Directory -Path "$dir/mods","$dir/test-classes" | Out-Null
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin'
$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
Copy-Item -LiteralPath 'build/alpha-client-item132-inventory-review-b/options.txt' -Destination "$dir/options.txt"
(Get-Content "$dir/options.txt") -replace "^mipmapLevels:.*","mipmapLevels:0" | Set-Content "$dir/options.txt" -Encoding utf8NoBOM
Get-ChildItem -LiteralPath 'build/c9-mythic-realms-dev3-nidhogg-legendary-alpha41/release' -Filter 'everterra-*.jar' | Copy-Item -Destination "$dir/mods"
Copy-Item -LiteralPath 'build/zhulong/deps/geckolib-fabric-26.3-5.5.7.jar' -Destination "$dir/mods"
Copy-Item -LiteralPath "$PSScriptRoot/build/$Tag/zhulong-taixu-$Tag+mc26.3.jar" -Destination "$dir/mods"
$mods=(Get-ChildItem "$dir/mods/*.jar").FullName -join ';'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$project\build\classes\*" -and $_ -notlike "$project\build\resources\*"})-join ';'
@('-proc:none','-cp',"$mods;$deps",'-d',"$dir/test-classes","$PSScriptRoot/video-test/ZhuTest.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"
if($LASTEXITCODE){throw 'Failed to compile test'}
'{"schemaVersion":1,"id":"zhulong_trial","version":"1","environment":"client","entrypoints":{"fabric-client-gametest":["bell.ZhuTest"]}}' | Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/zhu-test.jar" -C "$dir/test-classes" .
if($LASTEXITCODE){throw 'Failed to pack test'}
$arguments=@($launch.jvm)+@('-Xmx5G','-XX:ActiveProcessorCount=4','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=zhulong_trial','-Deverterra.alpha.profile=height14400','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$project/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend','opengl')
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(900000)){$proc.Kill();throw 'Isolated client timeout'}
Get-Content "$dir/stdout.txt" -Tail 18
if($proc.ExitCode -or !(Select-String -LiteralPath "$dir/stdout.txt" -SimpleMatch 'ZHU CLIENT PASS' -Quiet)){throw "Zhulong client exit $($proc.ExitCode). Check $dir."}
