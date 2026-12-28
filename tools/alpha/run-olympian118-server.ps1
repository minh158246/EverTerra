param([string]$Run='native118-dedicated',[string]$Java25='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot',[string]$SeedWorld)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path; Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-server-$Run";if(Test-Path -LiteralPath $dir){throw 'Choose a new QA run'}
$jdk=Join-Path $Java25 'bin';$launch=Get-Content build/freshwater-server-launch.json -Raw|ConvertFrom-Json
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
if($SeedWorld){
 $seed=(Resolve-Path -LiteralPath $SeedWorld).Path;$allow=(Resolve-Path -LiteralPath "$root/build").Path
 if(!$seed.StartsWith($allow+'\',[StringComparison]::OrdinalIgnoreCase) -or !(Test-Path -LiteralPath "$seed/level.dat")){throw 'Only isolated QA worlds'}
 Copy-Item -LiteralPath $seed -Destination "$dir/world" -Recurse
}
$m=Join-Path $root 'build/preview118-server-qa/modules'
if(!(Test-Path -LiteralPath $m)){$m=Join-Path $root 'playable/Preview118-modular'}
Get-ChildItem $m -Filter '*.jar'|Copy-Item -Destination "$dir/mods"
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$cp=(Join-Path $m 'everterra-core-1.0.0-preview.118.jar')+';'+$deps
@('-cp',$cp,'-d',"$dir/test-classes","$root/tools/alpha/olympian117-film/Olympian118ServerAudit.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"; if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
'{"schemaVersion":1,"id":"everterra_olympian118_audit","version":"1.0","environment":"server","entrypoints":{"server":["com.everterra.next.boss.Olympian118ServerAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
@'
level-seed=42
level-type=everterra_next:everterra
level-name=world
server-ip=127.0.0.1
server-port=25782
initial-enabled-packs=vanilla
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
max-tick-time=180000
enable-query=false
enable-rcon=false
online-mode=true
difficulty=normal
'@|Set-Content "$dir/server.properties" -Encoding Ascii
$args2=@($launch.jvm)+@('-Xmx2400M','-XX:ActiveProcessorCount=3','-XX:TieredStopAtLevel=1','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+=" -D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/audit-stdout.txt" -RedirectStandardError "$dir/audit-stderr.txt" -PassThru
if(!$proc.WaitForExit(1200000)){$proc.Kill();throw 'Dedicated audit timeout'}
Get-Content "$dir/audit-stdout.txt" -Tail 20
Get-Content "$dir/audit-stderr.txt" -Tail 12
if(!(Select-String "$dir/audit-stdout.txt" -Pattern 'ALPHA PASS PREVIEW118 ONE PHASE' -Quiet)){throw 'Dedicated audit FAIL'}
