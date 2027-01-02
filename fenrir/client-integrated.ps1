param([Parameter(Mandatory)][string]$Tag,[Parameter(Mandatory)][string]$Trial)
$ErrorActionPreference='Stop'
if($Tag -notmatch '^[a-z]+[0-9]+$' -or $Trial -notmatch '^[a-z0-9-]+$'){throw 'Choose fresh test labels'}
$project=(Resolve-Path "$PSScriptRoot/..").Path
Set-Location -LiteralPath $project
$dir=Join-Path $project "build/fenrir/$Tag/client-$Trial"
if(Test-Path -LiteralPath $dir){throw 'Fresh C9 fixture only'}
New-Item -ItemType Directory -Path "$dir/mods","$dir/test-classes" | Out-Null
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin'
$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
Copy-Item -LiteralPath 'build/alpha-client-item132-inventory-review-b/options.txt' -Destination "$dir/options.txt"
$mode=if($Trial -like 'c9*'){'c9'}else{'solo'}
if ($mode -eq 'c9'){
   $release=if($Tag -eq 'alpha26'){'build/c9-mythic-realms-dev2-fenrir-sfxfix1/release'}else{'build/c9-mythic-realms-dev2-fenrir/release'}
   Get-ChildItem -LiteralPath $release -Filter 'everterra-*.jar' | Copy-Item -Destination "$dir/mods" 
   if ($LASTEXITCODE){throw 'Invalid C9'}
}
if ($Trial -like 'split*'){
   Copy-Item -LiteralPath "mythic-split/build/dev4/everterra-bosses-dev4+mc26.3.jar" -Destination "$dir/mods"
}
if($mode -ne 'c9'){throw 'Embedded profile requires a c9 trial'}
# The approved Fenrir JAR is only on javac's classpath. It is never copied
# into the runtime mods directory; Fabric discovers it inside the C9 JAR.
$wolfCompile="$PSScriptRoot/build/$Tag/fenrir-c9-$Tag+mc26.3.jar"
$mods=(Get-ChildItem "$dir/mods/*.jar").FullName -join ';'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$project\build\classes\*" -and $_ -notlike "$project\build\resources\*"})-join ';'
@('-proc:none','-cp',"$mods;$wolfCompile;$deps",'-d',"$dir/test-classes","$PSScriptRoot/test/TrialPlay.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"
if($LASTEXITCODE){throw 'Failed to compile test'}
'{"schemaVersion":1,"id":"wolf_client_test","version":"1","environment":"client","entrypoints":{"fabric-client-gametest":["wolf.TrialPlay"]}}' | Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/abyss-test.jar" -C "$dir/test-classes" .
if($LASTEXITCODE){throw 'Failed to pack test'}
$arguments=@($launch.jvm)+@('-Xmx4G','-XX:ActiveProcessorCount=4','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=wolf_client_test','-Deverterra.alpha.profile=height14400','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$project/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend','opengl')
if($mode -eq 'c9'){$arguments=@('-Dwolf.c9=true','-Dwolf.embedded=true')+$arguments}
if($Trial -like '*duel'){
   New-Item -ItemType Directory -Path "$dir/config" | Out-Null
   "health=500`ndamage=0.10`nquality=low" | Set-Content "$dir/config/fenrir.properties" -Encoding ascii
   $arguments=@('-Dwolf.duel=true')+$arguments
}
if($Trial -like '*film'){
   Copy-Item -LiteralPath 'C:/Windows/Fonts/arialbd.ttf' -Destination "$dir/arialbd.ttf"
   $arguments=@('-Dwolf.film=true')+$arguments
}
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(900000)){$proc.Kill();throw 'Isolated client timeout'}
Get-Content "$dir/stdout.txt" -Tail 18
if($proc.ExitCode -or !(Select-String -LiteralPath "$dir/stdout.txt" -SimpleMatch 'WOLF CLIENT PASS' -Quiet)){throw "Wolf client exit $($proc.ExitCode). Check $dir."}

