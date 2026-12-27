param([Parameter(Mandatory)][string]$Run,[Parameter(Mandatory)][string]$EverTerraJar,[switch]$HorizonOnly,[string]$Java25='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-server-apeiron-$Run"
if(Test-Path -LiteralPath $dir){throw 'Use a new unique audit run name'}
$launch=Get-Content -Raw 'build/freshwater-server-launch.json'|ConvertFrom-Json
$jdk=Join-Path $Java25 'bin'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
$jar=(Resolve-Path -LiteralPath $EverTerraJar).Path
Copy-Item -LiteralPath $jar -Destination "$dir/mods/everterra-next.jar"
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$cp=$deps+';'+$jar
@('-cp',$cp,'-d',"$dir/test-classes","$PSScriptRoot/ApeironServerAudit.java","$PSScriptRoot/ApeironVisualAuditMixin.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE-ne 0){exit $LASTEXITCODE}
'{"schemaVersion":1,"id":"everterra_apeiron_server_audit","version":"1.0","environment":"server","entrypoints":{"server":["everterra.alpha.ApeironServerAudit"]},"mixins":["apeiron-audit.mixins.json"],"depends":{"everterra_next":"*","fabric-api":"*"}}'|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
'{"required":true,"package":"everterra.alpha.mixin","mixins":["ApeironVisualAuditMixin"],"injectors":{"defaultRequire":1}}'|Set-Content "$dir/test-classes/apeiron-audit.mixins.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/apeiron-audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
@"
level-seed=42
level-type=minecraft:flat
level-name=world
server-ip=127.0.0.1
server-port=25792
initial-enabled-packs=vanilla
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
max-tick-time=180000
enable-query=false
enable-rcon=false
online-mode=true
"@|Set-Content "$dir/server.properties" -Encoding Ascii
$args2=@($launch.jvm)+@('-Xmx1500M','-XX:ActiveProcessorCount=2','-Deverterra.alpha.headOnly=true',"-Deverterra.apeiron.horizonOnly=$($HorizonOnly.ToString().ToLowerInvariant())",'-Deverterra.alpha.lightweightStatues=true',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/audit-stdout.txt" -RedirectStandardError "$dir/audit-stderr.txt" -PassThru
if(!$proc.WaitForExit(540000)){$proc.Kill();throw 'Dedicated Apeiron audit timeout'}
Get-Content "$dir/audit-stdout.txt" -Tail 25
Get-Content "$dir/audit-stderr.txt" -Tail 10
if(!(Select-String "$dir/audit-stdout.txt" -Pattern 'ALPHA PASS apeiron-dedicated' -Quiet)){throw 'Apeiron dedicated audit FAIL'}



