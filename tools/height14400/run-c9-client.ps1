param([string]$Run='a',[switch]$Sodium,[switch]$Vista,[switch]$OpenGL,[switch]$VistaOnly,[switch]$Shrines,[switch]$ProfileLoad,[switch]$Exteriors,[switch]$ProgressionVisual,[string]$VerifiedSet,[switch]$Districts,[switch]$Land,[ValidateSet("land","branch","legacy-small","legacy-medium","legacy-large","legacy-great")][string]$ReviewGroup,[switch]$FrontierRoute,[string]$FrontierJar,[switch]$PrismCompatibility,[switch]$OuterSites,[switch]$Expeditions,[switch]$Nature,[switch]$Bearer,[switch]$BearerPerf,[switch]$Isolation,[long]$Seed=42)
if($Shrines -and (!$Vista -or $VistaOnly)){throw 'Use -Shrines with the full -Vista run'}
if($Run -notmatch '^[a-z0-9-]+$'){throw 'invalid run'}
$ErrorActionPreference='Stop';$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path;Set-Location -LiteralPath $root
$version=(Get-Content -Raw -LiteralPath 'src/c9/resources/fabric.mod.json'|ConvertFrom-Json).version
if($version -notmatch '^1\.0\.0-preview\.(144(?:\.[0-9]+)?)$'){throw 'Review C9 protocol and profile'}
$revision=$Matches[1]
$dir=Join-Path $root "build/c9-p$revision/client-$Run";if(Test-Path -LiteralPath $dir){throw 'choose fresh isolated test directory'}
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin';$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
New-Item -ItemType Directory -Force "$dir/mods","$dir/test-classes"|Out-Null
Copy-Item -LiteralPath 'build/alpha-client-item132-inventory-review-b/options.txt' -Destination "$dir/options.txt"
if($VerifiedSet){
    & python "$PSScriptRoot/verified_c9.py" stage $VerifiedSet "$dir/mods"
    if($LASTEXITCODE -ne 0){throw 'Invalid module set'}
}else{Copy-Item "build/c9-p$revision/modules/*.jar" -Destination "$dir/mods"}
if($PrismCompatibility){
    $actual=Join-Path $env:APPDATA 'PrismLauncher/instances/26.3/minecraft/mods'
    $li=Get-ChildItem -LiteralPath $actual -File|Where-Object {$_.Name -match '^lithium-fabric-0\.26\.4-mc26\.3\.jar(\.disabled)?$'}|Select-Object -First 1
    if(!$li){throw 'Expected actual Lithium 0.26.4'}
    Copy-Item -LiteralPath $li.FullName -Destination (Join-Path "$dir/mods" 'lithium-fabric-0.26.4-mc26.3.jar')
    Get-ChildItem -LiteralPath $actual -File -Filter '*.jar'|Where-Object {$_.Name -notmatch '^(everterra-|fabric-api-|lithium-|sodium-)'}|ForEach-Object {Copy-Item -LiteralPath $_.FullName -Destination "$dir/mods"}
    $api=Join-Path $actual 'fabric-api-0.169.4-26.3.jar'
    Copy-Item -LiteralPath $api -Destination "$dir/mods"
}
$mods=(Get-ChildItem -LiteralPath "$dir/mods" -Filter '*.jar').FullName -join ';'
if($FrontierJar){
    if(!$FrontierRoute){throw 'Choose FrontierRoute with this lab addon'}
    Copy-Item -LiteralPath $FrontierJar -Destination "$dir/mods"
}
if($Sodium){Copy-Item -LiteralPath 'build/alpha-client-olympian-weapons-preview53-better-combat-sodium/mods/sodium-fabric-0.9.3-beta.5+mc26.3.jar' -Destination "$dir/mods"}
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"})-join ';'
@('-proc:none','-cp',"$mods;$deps",'-d',"$dir/test-classes","$root/src/c9/clienttest/AlphaClientTest.java","$root/src/c9/clienttest/C9ExpeditionClientProbe.java","$root/src/c9/clienttest/C9NatureClientProbe.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item -LiteralPath "$PSScriptRoot/client.fabric.mod.json" -Destination "$dir/test-classes/fabric.mod.json"
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
$arguments=@($launch.jvm)+@('-Xmx4G','-XX:ActiveProcessorCount=4','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_alpha_client_test','-Deverterra.alpha.profile=height14400','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
if($Vista -or $VistaOnly){$arguments+='-Dc9.vista=true';$arguments+='-Dc9.auditLighting=true'}
if($VistaOnly){$arguments+='-Dc9.vistaOnly=true'}
if($FrontierRoute){$arguments+='-Dc9.frontierRoute=true'}
if($Shrines){$arguments+='-Dc9.shrines=true'}
if($ProgressionVisual){$arguments+='-Dc9.progressionVisual=true'}
if($Exteriors){$arguments+='-Dc9.exteriors=true';$arguments+='-Dc9.auditLighting=true'}
if($Districts){$arguments+='-Dc9.districts=true'}
if($Land){$arguments+='-Dc9.districts=true';$arguments+='-Dc9.land=true';$arguments+='-Dc9.auditLighting=true'}
if($OuterSites){$arguments+='-Dc9.outerSites=true';$arguments+='-Dc9.auditLighting=true'}
if($Expeditions){$arguments+='-Dc9.expeditions=true';$arguments+='-Dc9.auditLighting=true';$arguments+='-Dc9.portraits=true'}
if($Nature){$arguments+='-Dc9.nature=true';$arguments+='-Dc9.auditLighting=true'}
if($Isolation){$arguments+='-Dc9.isolationOnly=true';$arguments+='-Dc9.auditLighting=true'}
if($BearerPerf){$Bearer=$true;$arguments+='-Dc9.bearerPerf=true'}
if($Bearer){$arguments+='-Dc9.bearerTest=true';$arguments+='-Dc9.portraits=true'}
$arguments+="-Dc9.testSeed=$Seed"
if($ReviewGroup){$arguments+="-Dc9.reviewGroup=$ReviewGroup"}
if($ProfileLoad){$arguments+='-XX:StartFlightRecording=filename=load.jfr,settings=profile,dumponexit=true,maxsize=150m';$arguments+='-Xlog:gc:file=gc.log:time,uptime'}
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend',$(if($Sodium -or $OpenGL){'opengl'}else{'vulkan'}))
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
Write-Host "HEIGHT14400 NATIVE CLIENT PID $($proc.Id)"
if(!$proc.WaitForExit($(if($ReviewGroup -or $OuterSites -or $Expeditions -or $Nature -or $Land -or $Districts -or $BearerPerf){1200000}else{600000}))){$proc.Kill();throw 'Isolated native height client timeout'}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 35
Write-Host "P144 CLIENT exit $($proc.ExitCode)"
if($proc.ExitCode -ne 0){Get-Content "$dir/stderr.txt" -Tail 20;exit $proc.ExitCode}
$expected=if($ProgressionVisual){'C9 PROGRESSION VISUAL PASS'}elseif($Exteriors){'C9 EXTERIORS PASS 10 physical landmarks'}elseif($VistaOnly){'VISTA PASS P144 C9 six camera positions'}else{'ALPHA PASS P144 C9 client all realms and return'}
if($Districts){$expected='C9 DISTRICTS PASS'}
if($Land){$expected='C9 LAND PASS'}
if($ReviewGroup){$expected="C9 REVIEW PASS $ReviewGroup"}
if($FrontierRoute){$expected='C9 FRONTIER ROUTE PASS'}
if($OuterSites){$expected='C9 OUTER SITES PASS 9'}
if($Expeditions){$expected='C9 EXPEDITION CLIENT PASS 10 realms'}
if($Nature){$expected='C9 NATURE CLIENT PASS 10 realms'}
if($Isolation){$expected='C9 SKY ISOLATION RENDER PASS'}
if($Bearer){$expected='C9 BEARER MIDGARD PLAY PASS'}
if(!(Select-String -LiteralPath "$dir/logs/latest.log" -Pattern $expected -Quiet)){throw 'Missing client PASS'}
