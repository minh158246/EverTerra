param([Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,
      [Parameter(Mandatory)][string]$Modules,[string]$Java25=$env:JAVA_HOME,[int]$TimeoutSeconds=420)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location -LiteralPath $root
$moduleDir=(Resolve-Path -LiteralPath $Modules).Path
$manifest=Get-Content -Raw (Join-Path $moduleDir 'manifest.json') | ConvertFrom-Json
$files=@{};foreach($mod in $manifest.modules){$files[$mod.id]=Join-Path $moduleDir $mod.file}
$dir=Join-Path $root "build/alpha-ocean-standalone-$Run"
if(Test-Path -LiteralPath $dir){throw 'Use a new Run value'}
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes" | Out-Null
Copy-Item -LiteralPath $files['everterra_next'],$files['everterra_ocean_weather'] -Destination "$dir/mods"
$launch=Get-Content -Raw 'build/freshwater-server-launch.json' | ConvertFrom-Json
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$cp=$files['everterra_next']+';'+$deps
@('-proc:none','-cp',$cp,'-d',"$dir/test-classes","$root/tools/modules/StandaloneOceanAudit.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$Java25/bin/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
'{"schemaVersion":1,"id":"everterra_ocean_standalone_audit","version":"1.0","environment":"server","entrypoints":{"server":["everterra.modules.audit.StandaloneOceanAudit"]},"depends":{"everterra_next":"*","everterra_ocean_weather":"*","fabric-api":"*"}}'|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$Java25/bin/jar.exe" --create --file "$dir/mods/ocean-standalone-audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
# Deliberately leave initial-enabled-packs UNSET, so dedicated server defaults are tested.
@"
level-seed=12345
level-type=minecraft:normal
level-name=world
server-ip=127.0.0.1
server-port=25849
view-distance=2
simulation-distance=2
pause-when-empty-seconds=-1
max-tick-time=180000
enable-query=false
enable-rcon=false
online-mode=true
"@|Set-Content "$dir/server.properties" -Encoding Ascii
$args2=@($launch.jvm)+@('-Xmx1800M','-XX:ActiveProcessorCount=2',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
$args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
$args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$Java25/bin/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/audit-stdout.txt" -RedirectStandardError "$dir/audit-stderr.txt" -PassThru
if(!$proc.WaitForExit($TimeoutSeconds*1000)){$proc.Kill();throw 'Ocean standalone native audit timeout'}
Get-Content "$dir/audit-stdout.txt" -Tail 30
Get-Content "$dir/audit-stderr.txt" -Tail 12
if(!(Select-String "$dir/audit-stdout.txt" -Pattern 'OCEAN STANDALONE NATIVE PASS' -Quiet)){throw 'Ocean standalone native audit failed'}
