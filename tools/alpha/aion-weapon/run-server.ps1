param([Parameter(Mandatory)][string]$Run,[Parameter(Mandatory)][string]$EverTerraJar,[string]$Java25=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot "../../..")).Path
Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-server-aion-$Run"
if(Test-Path -LiteralPath $dir){throw "Use a new audit directory"}
$launch=Get-Content -Raw 'build/freshwater-server-launch.json' | ConvertFrom-Json
$jdk=Join-Path $Java25 'bin'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
New-Item -ItemType Directory -Path "$dir/mods","$dir/test-classes" | Out-Null
$exact=(Resolve-Path -LiteralPath $EverTerraJar).Path
Copy-Item -LiteralPath $exact -Destination "$dir/mods/everterra-next.jar"
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"}) -join ';'
@('-cp',"$deps;$exact",'-d',"$dir/test-classes","$PSScriptRoot/AionServerAudit.java") | ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE-ne 0){exit $LASTEXITCODE}
'{"schemaVersion":1,"id":"everterra_aion_server_audit","version":"1.0","environment":"server","entrypoints":{"server":["everterra.alpha.AionServerAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/aion-audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
@"
level-seed=42
level-type=minecraft:flat
level-name=world
server-ip=127.0.0.1
server-port=25783
initial-enabled-packs=vanilla
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
max-tick-time=180000
enable-query=false
enable-rcon=false
online-mode=true
"@|Set-Content "$dir/server.properties" -Encoding Ascii
$args2=@($launch.jvm)+@('-Xmx1600M','-XX:ActiveProcessorCount=2','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/audit-stdout.txt" -RedirectStandardError "$dir/audit-stderr.txt" -PassThru
if(!$proc.WaitForExit(360000)){$proc.Kill();throw "Dedicated Aion audit timeout"}
Get-Content "$dir/audit-stdout.txt" -Tail 22
Get-Content "$dir/audit-stderr.txt" -Tail 12
if(!(Select-String "$dir/audit-stdout.txt" -Pattern 'ALPHA PASS aion-dedicated-weapon' -Quiet)){throw 'Aion dedicated audit FAIL'}
