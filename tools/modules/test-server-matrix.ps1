param([Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,
      [Parameter(Mandatory)][string]$Modules,
      [string]$Java25=$env:JAVA_HOME,
      [string[]]$Profiles=@('core','world','ocean','mythology','all'),
      [string]$MigrationSource='', [string]$WorldSource='', [int]$StartupTimeout=480, [switch]$LightweightStatueAudit)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location -LiteralPath $root
$modulesPath=(Resolve-Path -LiteralPath $Modules).Path
$manifest=Get-Content -Raw (Join-Path $modulesPath 'manifest.json') | ConvertFrom-Json
$files=@{}
foreach($mod in $manifest.modules){$files[$mod.id]=Join-Path $modulesPath $mod.file}
$launch=Get-Content -Raw (Join-Path $root 'build/freshwater-server-launch.json') | ConvertFrom-Json
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"}) -join ';'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$results=@()
foreach($profile in $Profiles){
 $dir=Join-Path $root "build/alpha-modules-$Run-$profile"
 if(Test-Path -LiteralPath $dir){throw "Use new Run value: $dir"}
 New-Item -ItemType Directory -Path "$dir/mods" | Out-Null
 $selected=@('everterra_next')
 if($profile -in @('world','world-ocean','world-mythology','all','migration')){$selected+='everterra_world'}
 if($profile -in @('ocean','world-ocean','ocean-mythology','all','migration')){$selected+='everterra_ocean_weather'}
 if($profile -in @('mythology','world-mythology','ocean-mythology','all','migration')){$selected+='everterra_mythology'}
 foreach($id in $selected){Copy-Item -LiteralPath $files[$id] -Destination "$dir/mods"}
 if($profile -eq 'migration' -or ($profile -eq 'world' -and $WorldSource)){
   $copyFrom=if($profile -eq 'migration'){$MigrationSource}else{$WorldSource}
   if(!$copyFrom){throw 'Specify a test-only migration source world'}
   $source=(Resolve-Path -LiteralPath $copyFrom).Path
   if(!$source.StartsWith("$root\build\",[StringComparison]::OrdinalIgnoreCase)){throw 'Migration must use existing isolated test-world under build'}
   Copy-Item -LiteralPath $source -Destination "$dir/world" -Recurse
 }
 'eula=true' | Set-Content -LiteralPath "$dir/eula.txt" -Encoding Ascii
 $worldType=if($profile -eq 'world'){'everterra_next:everterra'}elseif($profile -eq 'all'){'minecraft:flat'}else{'minecraft:normal'}
 @"
level-seed=12345
level-type=$worldType
level-name=world
server-ip=127.0.0.1
server-port=25850
view-distance=2
simulation-distance=2
pause-when-empty-seconds=-1
enable-query=false
enable-rcon=false
online-mode=true
"@ | Set-Content -LiteralPath "$dir/server.properties" -Encoding Ascii
 $args2=@($launch.jvm)+@('-Xmx1800M','-XX:ActiveProcessorCount=2',"-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer')
 if($LightweightStatueAudit){$args2+=@('-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true')}
 foreach($entry in $launch.props.PSObject.Properties){$args2+="-D$($entry.Name)=$($entry.Value)"}
 $args2+=@('-cp',$deps,$launch.main)+@($launch.args)+@('nogui')
 $args2 | ForEach-Object {& $quote $_} | Set-Content -LiteralPath "$dir/server.args" -Encoding utf8NoBOM
 $info=New-Object System.Diagnostics.ProcessStartInfo
 $info.FileName=Join-Path $Java25 'bin/java.exe'
 $info.Arguments='@server.args';$info.WorkingDirectory=$dir
 $info.UseShellExecute=$false;$info.RedirectStandardInput=$true;$info.CreateNoWindow=$true
 $server=[Diagnostics.Process]::Start($info);$log="$dir/logs/latest.log"
 function Wait-ForLog([string]$pattern,[int]$seconds) {
   $until=[DateTime]::UtcNow.AddSeconds($seconds)
   do {
     if((Test-Path -LiteralPath $log) -and (Select-String -LiteralPath $log -Pattern $pattern -Quiet)){return}
     if($server.HasExited){break}
     Start-Sleep -Milliseconds 300
   }while([DateTime]::UtcNow -lt $until)
   throw "Missing $pattern (profile $profile); inspect $log"
 }
 $start=[Diagnostics.Stopwatch]::StartNew()
 try {
   Wait-ForLog 'Done \(' $StartupTimeout
   $startup=$start.ElapsedMilliseconds
   $w=($selected -contains 'everterra_world').ToString().ToLowerInvariant()
   $o=($selected -contains 'everterra_ocean_weather').ToString().ToLowerInvariant()
   $m=($selected -contains 'everterra_mythology').ToString().ToLowerInvariant()
   Wait-ForLog "Modules: world=$w, ocean_weather=$o, mythology=$m" 10
   $server.StandardInput.WriteLine('everterra integration')
   Wait-ForLog 'EverTerra integration' 15
   $server.StandardInput.WriteLine('everterra simulation')
   Wait-ForLog 'Simulation game tick' 15
   $server.StandardInput.WriteLine('everterra overview')
   Wait-ForLog 'EverTerra overview' 15
   $server.StandardInput.WriteLine('datapack list enabled')
   Wait-ForLog 'data pack(?:\(s\)|s)? enabled|enabled data pack' 15
   $server.StandardInput.WriteLine('tick sprint 200')
   Wait-ForLog 'Sprint completed' 90
   $server.StandardInput.WriteLine('save-all flush')
   Wait-ForLog 'Saved the game' 45
   $errors=@(Select-String -LiteralPath $log -Pattern 'Failed to load|Error loading registry|Failed to parse|Exception ticking|Mixin apply failed|Error while loading|Couldn.t load tag' )
   if($errors.Count){$errors|ForEach-Object {$_.Line}; throw "Resource/registry errors in $profile"}
   $sprint=(Select-String -LiteralPath $log -Pattern 'Sprint completed' | Select-Object -Last 1).Line
   $result=[pscustomobject]@{profile=$profile;modules=($selected -join ',');startup_ms=$startup;tick=$sprint;status='PASS'}
   $result|ConvertTo-Json -Compress
   $results+=$result
 }finally{
   if(!$server.HasExited){$server.StandardInput.WriteLine('stop');if(!$server.WaitForExit(45000)){$server.Kill()}}
 }
}
$results|ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $root "build/alpha-modules-$Run-results.json") -Encoding utf8
