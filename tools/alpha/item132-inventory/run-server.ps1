param([string]$Run='native-a',[Parameter(Mandatory)][string]$EverTerraJar,[int]$CombatTicks=6000,[switch]$Concurrency,[string]$Java25='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot')
$ErrorActionPreference='Stop';$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path; Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-server-olympian127-combat-$Run";if(Test-Path -LiteralPath $dir){throw 'Choose a new isolated QA run'}
$jdk=Join-Path $Java25 'bin';$launch=Get-Content build/freshwater-server-launch.json -Raw|ConvertFrom-Json
$source=(Resolve-Path -LiteralPath "$root/build/alpha-server-native117-dedicated-a/world").Path
$allowed=(Resolve-Path -LiteralPath "$root/build").Path
if(!$source.StartsWith($allowed+'\',[StringComparison]::OrdinalIgnoreCase) -or !(Test-Path -LiteralPath "$source/level.dat")){throw 'Invalid isolated fixture'}
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
Copy-Item -LiteralPath $source -Destination "$dir/world" -Recurse
$exact=(Resolve-Path -LiteralPath $EverTerraJar).Path;Copy-Item -LiteralPath $exact -Destination "$dir/mods/everterra-next.jar"
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$audit=if($Concurrency){'Olympian120ConcurrentAudit'}else{'Olympian120ServerAudit'};@('-cp',"$exact;$deps",'-d',"$dir/test-classes","$PSScriptRoot/$audit.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
(@{schemaVersion=1;id='everterra_olympian120_audit';version='1.0';environment='server';entrypoints=@{server=@("com.everterra.next.boss.$audit")};depends=@{everterra_next='*';'fabric-api'='*'}}|ConvertTo-Json -Depth 5)|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
@('level-seed=42','level-type=everterra_next:everterra','level-name=world','server-ip=127.0.0.1','server-port=25793','initial-enabled-packs=vanilla','view-distance=3','simulation-distance=3','pause-when-empty-seconds=-1','max-tick-time=180000','enable-query=false','enable-rcon=false','online-mode=true','difficulty=normal','spawn-animals=false','spawn-monsters=false','spawn-protection=0','allow-flight=true')|Set-Content "$dir/server.properties" -Encoding Ascii
$args2=@($launch.jvm)+@('-Xmx2600M','-XX:ActiveProcessorCount=4','-XX:TieredStopAtLevel=1','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Deverterra.qa.combatTicks=$CombatTicks","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/audit-stdout.txt" -RedirectStandardError "$dir/audit-stderr.txt" -PassThru
if(!$proc.WaitForExit(1800000)){$proc.Kill();throw 'Dedicated P120 audit timeout'}
Get-Content "$dir/audit-stdout.txt" -Tail 30
Get-Content "$dir/audit-stderr.txt" -Tail 12
if(!(Select-String "$dir/audit-stdout.txt" -Pattern 'ALPHA PASS P120' -Quiet)){throw 'Dedicated P120 audit FAIL'}
