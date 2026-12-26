param(
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,
    [string]$Java25 = $env:JAVA_HOME,
    [int]$Port = 25701,
    [ValidateSet('minecraft:normal','everterra_next:everterra')][string]$WorldType = 'minecraft:normal',
    [long]$Seed = 12345
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location -LiteralPath $root
if (-not $Java25) { throw 'Set JAVA_HOME to a JDK 25 installation or pass -Java25.' }
$launchFile = Join-Path $root 'build/freshwater-server-launch.json'
if (-not (Test-Path -LiteralPath $launchFile)) {
    $env:JAVA_HOME = $Java25
    & .\gradlew.bat --offline --no-configuration-cache -I tools/alpha/server-launch.init.gradle freshwaterServerLaunch
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
$launch = Get-Content -Raw -LiteralPath $launchFile | ConvertFrom-Json
$deps = ($launch.classpath.Split(';') | Where-Object {
    $_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"
}) -join ';'
$allPacks = 'agriculture','construction','forestry','freshwater','human_impact','husbandry','marine','mining','settlements','survival'
$stats = foreach ($profile in @('default','packs')) {
    $dir = Join-Path $root "build/alpha-server-$profile-$Run"
    if (Test-Path -LiteralPath $dir) { throw "Use a new run ID. Directory already exists: $dir" }
    New-Item -ItemType Directory -Path "$dir/mods" | Out-Null
    Copy-Item -LiteralPath "$root/build/libs/everterra-next-1.0.0.jar" -Destination "$dir/mods/everterra-next.jar"
    $packs = if ($profile -eq 'packs') { 'vanilla,' + (($allPacks | ForEach-Object { "everterra_next:$_" }) -join ',') } else { 'vanilla' }
    'eula=true' | Set-Content -LiteralPath "$dir/eula.txt" -Encoding Ascii
@"
level-seed=$Seed
level-type=$WorldType
level-name=world
server-ip=127.0.0.1
server-port=$Port
initial-enabled-packs=$packs
view-distance=4
simulation-distance=4
pause-when-empty-seconds=-1
enable-query=false
enable-rcon=false
online-mode=true
"@ | Set-Content -LiteralPath "$dir/server.properties" -Encoding Ascii
    $arguments = @($launch.jvm) + @('-Xmx3G', "-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg", '-Dfabric.dli.env=server',
        '-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
    foreach ($entry in $launch.props.PSObject.Properties) { $arguments += "-D$($entry.Name)=$($entry.Value)" }
    $arguments += @('-cp', $deps, $launch.main) + @($launch.args) + @('nogui')
    $arguments | ForEach-Object { '"' + $_.Replace('\', '\\').Replace('"', '\"') + '"' } |
        Set-Content -LiteralPath "$dir/server.args" -Encoding utf8NoBOM
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = Join-Path $Java25 'bin/java.exe'
    $info.Arguments = '@server.args'
    $info.WorkingDirectory = $dir
    $info.UseShellExecute = $false
    $info.RedirectStandardInput = $true
    $info.CreateNoWindow = $true
    $server = [System.Diagnostics.Process]::Start($info)
    $log = "$dir/logs/latest.log"
    function Wait-ForLog([string]$pattern, [int]$seconds, [int]$prior = 0) {
        $until = [DateTime]::UtcNow.AddSeconds($seconds)
        do {
            if (Test-Path -LiteralPath $log) {
                $found = @(Select-String -LiteralPath $log -Pattern $pattern)
                if ($found.Count -gt $prior) { return $found[-1] }
            }
            Start-Sleep -Milliseconds 200
        } while ([DateTime]::UtcNow -lt $until -and !$server.HasExited)
        throw "Missing marker $pattern. See $log"
    }
    try {
        $null = Wait-ForLog 'Done \(' 180
        $server.StandardInput.WriteLine('everterra integration')
        $packPattern = if ($profile -eq 'packs') { 'active optional packs .*everterra_next:freshwater' } else { 'active optional packs none' }
        $null = Wait-ForLog $packPattern 12
        $server.StandardInput.WriteLine('weather clear')
        for ($repeat = 1; $repeat -le 3; $repeat++) {
            $x = 2048 * $repeat
            $marker = "alpha_server_chunk_$repeat"
            $clock = [Diagnostics.Stopwatch]::StartNew()
            $server.StandardInput.WriteLine("forceload add $x 2048 $($x+31) 2079")
            $deadline = [DateTime]::UtcNow.AddSeconds(90)
            do {
                $server.StandardInput.WriteLine("execute if loaded $x 64 2048 if loaded $($x+16) 64 2048 if loaded $x 64 2064 if loaded $($x+16) 64 2064 run say $marker")
                Start-Sleep -Milliseconds 250
            } until ((Select-String -LiteralPath $log -Pattern "\[Server\] $marker" -Quiet) -or $server.HasExited -or [DateTime]::UtcNow -ge $deadline)
            $null = Wait-ForLog "\[Server\] $marker" 1
            [pscustomobject]@{ profile=$profile; phase='cold-four-chunks'; trial=$repeat; unit='ms'; value=$clock.ElapsedMilliseconds }
        }
        $server.StandardInput.WriteLine('tick sprint 600')
        $pattern = 'Sprint completed.* ([\d.]+) ms per tick'
        $null = Wait-ForLog $pattern 40
        for ($repeat = 1; $repeat -le 3; $repeat++) {
            $server.StandardInput.WriteLine('tick sprint 2400')
            $result = Wait-ForLog $pattern 40 $repeat
            [pscustomobject]@{ profile=$profile; phase='warm-empty-sprint'; trial=$repeat; unit='mspt'; value=[double]::Parse($result.Matches[0].Groups[1].Value, [cultureinfo]::InvariantCulture) }
        }
        $server.StandardInput.WriteLine('save-all flush')
        $null = Wait-ForLog 'Saved the game' 50
    } finally {
        if (!$server.HasExited) {
            $server.StandardInput.WriteLine('stop')
            if (!$server.WaitForExit(45000)) { $server.Kill() }
        }
    }
}
$stats | Export-Csv -Path "build/alpha-server-perf-$Run.csv" -NoTypeInformation
$stats | Format-Table -AutoSize
