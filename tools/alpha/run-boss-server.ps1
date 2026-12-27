param([Parameter(Mandatory)][string]$Run,[Parameter(Mandatory)][string]$EverTerraJar,[string]$Java25=$env:JAVA_HOME,[switch]$Reopen,[switch]$SkillOnly,[switch]$ChronosTailOnly,[switch]$ChronosLawOnly,[switch]$ChaosOriginOnly,[switch]$ChaosRitualOnly,[switch]$CentralOnly,[string]$SeedWorld)
if($ChaosRitualOnly){$ChaosOriginOnly=$true}
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
Set-Location -LiteralPath $root
$dir=Join-Path $root "build/alpha-server-boss-$Run"
$launch=Get-Content -Raw 'build/freshwater-server-launch.json'|ConvertFrom-Json
$jdk=Join-Path $Java25 'bin'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
if(!$Reopen){
 if(Test-Path -LiteralPath $dir){throw "Existing audit directory"}
 New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
 if($SeedWorld){
   $seed=(Resolve-Path -LiteralPath $SeedWorld).Path
   $allowed=(Resolve-Path -LiteralPath (Join-Path $root 'build')).Path
   if(!$seed.StartsWith($allowed+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase) -or !(Test-Path -LiteralPath (Join-Path $seed 'level.dat'))){throw 'SeedWorld must be a generated isolated test world under build'}
   Copy-Item -LiteralPath $seed -Destination "$dir/world" -Recurse
 }
 Copy-Item -LiteralPath $EverTerraJar -Destination "$dir/mods/everterra-next.jar"
 @('-cp',$launch.classpath,'-d',"$dir/test-classes",$(if($ChaosOriginOnly){"$root/tools/alpha/olympus-boss-server/ChaosOriginAudit.java"}elseif($SkillOnly){"$root/tools/alpha/olympus-boss-server/BossSkillServerAudit.java"}else{"$root/tools/alpha/olympus-boss-server/BossServerAudit.java"}))|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
 & "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
 $(if($ChaosOriginOnly){'{"schemaVersion":1,"id":"everterra_boss_server_audit","version":"1.0","environment":"server","entrypoints":{"server":["com.everterra.next.boss.ChaosOriginAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'}elseif($SkillOnly){'{"schemaVersion":1,"id":"everterra_boss_server_audit","version":"1.0","environment":"server","entrypoints":{"server":["com.everterra.next.boss.BossSkillServerAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'}else{'{"schemaVersion":1,"id":"everterra_boss_server_audit","version":"1.0","environment":"server","entrypoints":{"server":["com.everterra.next.boss.BossServerAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'})|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
 & "$jdk/jar.exe" --create --file "$dir/mods/boss-audit.jar" -C "$dir/test-classes" .
 'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
 @"
level-seed=42
level-type=$(if($SkillOnly -or $ChaosOriginOnly){'minecraft:flat'}else{'everterra_next:everterra'})
level-name=world
server-ip=127.0.0.1
server-port=25781
initial-enabled-packs=vanilla
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
max-tick-time=180000
enable-query=false
enable-rcon=false
online-mode=true
"@|Set-Content "$dir/server.properties" -Encoding Ascii
}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$args2=@($launch.jvm)+@('-Xmx1800M','-XX:ActiveProcessorCount=2',"-Deverterra.bossAudit.chaosRitualOnly=$($ChaosRitualOnly.ToString().ToLowerInvariant())","-Deverterra.bossAudit.reopen=$($Reopen.ToString().ToLowerInvariant())","-Deverterra.bossAudit.centralOnly=$($CentralOnly.ToString().ToLowerInvariant())","-Deverterra.bossAudit.chronosLawOnly=$($ChronosLawOnly.ToString().ToLowerInvariant())","-Deverterra.bossAudit.chronosTailOnly=$($ChronosTailOnly.ToString().ToLowerInvariant())",'-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+=" -D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$log=if($Reopen){'reopen'}else{'audit'}
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/$log-stdout.txt" -RedirectStandardError "$dir/$log-stderr.txt" -PassThru
if(!$proc.WaitForExit(720000)){$proc.Kill();throw "Dedicated audit timeout"}
Get-Content "$dir/$log-stdout.txt" -Tail 20
Get-Content "$dir/$log-stderr.txt" -Tail 12
if($Reopen){if(!(Select-String "$dir/$log-stdout.txt" -Pattern 'BOSS SERVER LEDGER REOPEN PASS' -Quiet)){throw 'Ledger reopen FAIL'}}
elseif($SkillOnly -or $ChaosOriginOnly){if(!(Select-String "$dir/$log-stdout.txt" -Pattern 'ALPHA PASS olympus-boss-mechanics' -Quiet)){throw 'Boss mechanics audit FAIL'}}else{if(!(Select-String "$dir/$log-stdout.txt" -Pattern 'ALPHA PASS olympus-boss-dedicated' -Quiet)){throw 'Boss audit FAIL'}}

