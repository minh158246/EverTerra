param([Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,[Parameter(Mandatory)][string]$EverTerraJar,[string]$Java25=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
Set-Location -LiteralPath $root
$jar=(Resolve-Path -LiteralPath $EverTerraJar).Path
$dir=Join-Path $root "build/alpha-server-arena-$Run"
if(Test-Path -LiteralPath $dir){throw "Existing arena audit directory"}
$launch=Get-Content -Raw 'build/freshwater-server-launch.json'|ConvertFrom-Json
$jdk=Join-Path $Java25 'bin'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
Copy-Item -LiteralPath $jar -Destination "$dir/mods/everterra-next.jar"
@('-cp',($jar+';'+$launch.classpath),'-d',"$dir/test-classes","$root/tools/alpha/olympus-arena/OlympusArenaServerAudit.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
'{"schemaVersion":1,"id":"everterra_arena_server_audit","version":"1.0","environment":"server","entrypoints":{"server":["com.everterra.next.worldgen.OlympusArenaServerAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/arena-audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
@"
level-seed=42
level-type=everterra_next:everterra
level-name=world
server-ip=127.0.0.1
server-port=25782
initial-enabled-packs=vanilla
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
enable-query=false
enable-rcon=false
online-mode=true
"@|Set-Content "$dir/server.properties" -Encoding Ascii
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$args2=@($launch.jvm)+@('-Xmx1800M','-XX:ActiveProcessorCount=2','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/audit-stdout.txt" -RedirectStandardError "$dir/audit-stderr.txt" -PassThru
if(!$proc.WaitForExit(720000)){$proc.Kill();throw "Arena audit timeout"}
Get-Content "$dir/audit-stdout.txt" -Tail 25
Get-Content "$dir/audit-stderr.txt" -Tail 12
if(!(Select-String "$dir/audit-stdout.txt" -Pattern 'ALPHA PASS olympus-boss-arenas' -Quiet)){throw 'Arena audit FAIL'}
