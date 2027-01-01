param([Parameter(Mandatory)][string]$Tag,[Parameter(Mandatory)][string]$Trial)
$ErrorActionPreference='Stop'
if($Tag -notmatch '^[a-z]+[0-9]+$' -or $Trial -notmatch '^[a-z0-9-]+$'){throw 'Choose fresh test labels'}
$project=(Resolve-Path "$PSScriptRoot/..").Path
Set-Location -LiteralPath $project
$dir=Join-Path $project "build/mythic-split/$Tag/client-$Trial"
if(Test-Path -LiteralPath $dir){throw 'Fresh C9 fixture only'}
New-Item -ItemType Directory -Path "$dir/mods","$dir/test-classes" | Out-Null
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin'
$launch=Get-Content build/alpha-client-launch.json -Raw|ConvertFrom-Json
Copy-Item -LiteralPath 'build/alpha-client-item132-inventory-review-b/options.txt' -Destination "$dir/options.txt"
$release="$PSScriptRoot/build/$Tag"
if($Trial -like 'explore*' -or $Trial -like 'both*'){
    Copy-Item -LiteralPath "$release/everterra-structures-$Tag+mc26.3.jar" -Destination "$dir/mods"
}
if($Trial -notlike 'explore*'){
    Copy-Item -LiteralPath "$release/everterra-bosses-$Tag+mc26.3.jar" -Destination "$dir/mods"
}
$check=if($Trial -like 'explore*' -or $Trial -like 'both*'){'ExploreCheck'}elseif($Trial -like 'dragon*'){'DragonCheck'}else{'AlphaClientTest'}
$mods=(Get-ChildItem "$dir/mods/*.jar").FullName -join ';'
$quote={param($s) '"'+$s.Replace('\','\\').Replace('"','\"')+'"'}
$deps=($launch.classpath.Split(';')|Where-Object {$_ -notlike "$project\build\classes\*" -and $_ -notlike "$project\build\resources\*"})-join ';'
@('-proc:none','-cp',"$mods;$deps",'-d',"$dir/test-classes","$PSScriptRoot/test/$check.java")|ForEach-Object {& $quote $_}|Set-Content "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"
if($LASTEXITCODE){throw 'Failed to compile test'}
('{"schemaVersion":1,"id":"duel_client_test","version":"1","environment":"client","entrypoints":{"fabric-client-gametest":["everterra.alpha.AlphaClientTest"]}}' -replace 'everterra.alpha.AlphaClientTest',$(if($check -eq 'DragonCheck'){'abyss.DragonCheck'}else{'everterra.alpha.'+$check})) | Set-Content "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
& "$jdk/jar.exe" --create --file "$dir/mods/abyss-test.jar" -C "$dir/test-classes" .
if($LASTEXITCODE){throw 'Failed to pack test'}
$arguments=@($launch.jvm)+@('-Xmx4G','-XX:ActiveProcessorCount=4','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=duel_client_test','-Dorg.lwjgl.system.allocator=system',"-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives","-XX:ErrorFile=$dir/hs_err_pid%p.log","-Dfabric.dli.config=$project/.gradle/loom-cache/launch.cfg",'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient')
foreach($entry in $launch.props.PSObject.Properties){$arguments+="-D$($entry.Name)=$($entry.Value)"}
$arguments+=@('-cp',$deps,$launch.main)+@($launch.args)+@('--gameDir',$dir,'--username','AlphaPlaytest','--accessToken','0','--width','1280','--height','720','--graphicsBackend','opengl')
$arguments|ForEach-Object {& $quote $_}|Set-Content "$dir/client.args" -Encoding utf8NoBOM
$proc=Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
if(!$proc.WaitForExit(900000)){$proc.Kill();throw 'Isolated client timeout'}
Get-Content "$dir/stdout.txt" -Tail 18
if($proc.ExitCode -or !(Select-String -LiteralPath "$dir/stdout.txt" -SimpleMatch 'DUEL CLIENT PASS' -Quiet)){throw 'Check duel test log'}
