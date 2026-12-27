param([Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,[Parameter(Mandatory)][string]$EverTerraJar,[string]$Java25=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $root
$jar=(Resolve-Path -LiteralPath $EverTerraJar).Path
$dir=Join-Path $root "build/alpha-server-height-$Run"
if(Test-Path -LiteralPath $dir){throw "Existing height audit directory"}
$launch=Get-Content -Raw 'build/freshwater-server-launch.json'|ConvertFrom-Json
$jdk=Join-Path $Java25 'bin'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
Copy-Item -LiteralPath $jar -Destination "$dir/mods/everterra-next.jar"
@('-cp',($jar+';'+$launch.classpath),'-d',"$dir/test-classes","$root/tools/alpha/height-lab/HeightLabServerAudit.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
'{"schemaVersion":1,"id":"everterra_height_lab_audit","version":"1.0","environment":"server","entrypoints":{"server":["com.everterra.next.worldgen.HeightLabServerAudit"]},"depends":{"everterra_next":"*","fabric-api":"*"}}'|Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/height-audit.jar" -C "$dir/test-classes" .
'eula=true'|Set-Content "$dir/eula.txt" -Encoding Ascii
@"
level-seed=42
level-type=everterra_next:nine_heavens
level-name=world
server-ip=127.0.0.1
server-port=25793
initial-enabled-packs=vanilla
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
enable-query=false
enable-rcon=false
online-mode=true
"@|Set-Content "$dir/server.properties" -Encoding Ascii
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
foreach($pass in @('create','reload')){
    $args2=@($launch.jvm)+@('-Xmx2400M','-XX:ActiveProcessorCount=2','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer',"-Deverterra.height.audit.reload=$(([string]($pass -eq 'reload')).ToLowerInvariant())")
    foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
    $args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
    $args2|ForEach-Object {& $quote $_}|Set-Content "$dir/server.args" -Encoding utf8NoBOM
    $proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@server.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/$pass-stdout.txt" -RedirectStandardError "$dir/$pass-stderr.txt" -PassThru
    if(!$proc.WaitForExit(420000)){$proc.Kill();throw "Height audit timeout $pass"}
    Get-Content "$dir/$pass-stdout.txt" -Tail 30
    Get-Content "$dir/$pass-stderr.txt" -Tail 10
    if(!(Select-String "$dir/$pass-stdout.txt" -Pattern 'HEIGHT LAB PASS' -Quiet)){throw "Height audit failed $pass"}
}

