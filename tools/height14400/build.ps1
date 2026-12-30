param([Parameter(Mandatory)][ValidatePattern("^[a-zA-Z0-9-]+$")][string]$Run)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location -LiteralPath $root
$d=Join-Path $root "build/preview133-height14400-$Run"
if(Test-Path -LiteralPath $d){throw "Choose a new build directory"}
New-Item -ItemType Directory -Force "$d/classes","$d/modules"|Out-Null
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin'
$launch=Get-Content -Raw 'build/alpha-client-launch.json'|ConvertFrom-Json
$base=(Resolve-Path 'build/preview132-inventory-a/everterra-next-1.0.0-preview-132-inventory-art.jar').Path
if((Get-FileHash $base -Algorithm SHA256).Hash.ToLowerInvariant() -ne '5da73061fc77e8f3c91a84453a352405b83722bf296624e186a2a440fe913b65'){throw 'Unexpected P132 source'}
$prod=@('HeightPlugin.java','HeightProfileGuard.java','HeightPreLaunch.java','SaveGuardMixin.java','WorldBorderMixin.java','BlockPosMarker.java','ChunkDataMarker.java','LevelMarker.java','NetworkMarker.java','ConnectGuardMixin.java','LanGuardMixin.java')|ForEach-Object {Join-Path $PSScriptRoot $_}
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
@('-proc:none','-cp',($base+';'+$launch.classpath),'-d',"$d/classes")+$prod|ForEach-Object {& $quote $_}|Set-Content "$d/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$d/compile.args";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
Copy-Item "$PSScriptRoot/fabric.mod.json","$PSScriptRoot/height14400.mixins.json" "$d/classes"
& "$jdk/jar.exe" --create --file "$d/modules/everterra-height14400-1.0.0-preview.133.jar" -C "$d/classes" .;if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
& python "$PSScriptRoot/package_modules.py" "$d/modules";if($LASTEXITCODE -ne 0){exit $LASTEXITCODE}
'EverTerra-Height14400-v1:24/16/24;section-int;X/Z=8000000'|Set-Content "$d/everterra-height14400.profile" -Encoding Ascii
Write-Host "Built $d. Run the native tests before packaging or installing."
