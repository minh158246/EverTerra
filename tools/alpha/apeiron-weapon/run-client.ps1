param(
    [Parameter(Mandatory)][ValidateSet('default','packs','both','renderer-control','new-defaults','planet','planet-smoke','relief-review','wall','rivers','terrain-survey','height-lab','coastal-forks','freshwater-scheduler','whirlpool','whirlpool-deep','swell','swell-boat','swell-entities','marine','nephrite','jade-crafting','stormvein','stormvein-density','showcase-items','relic-models','relic-motion','lightning','relic-buffs','trinket-slots','kunlun','kunlun-audit','kunlun-storm','penglai','penglai-content','regional-relics','penglai-relic-models','penglai-ao-journey','mythic-frontier','olympus','olympian-weapons','olympus-bosses','olympus-boss-ritual','basin','basin-survey','basin-baseline')][string]$Profile,
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,
    [ValidateSet('default','vulkan','opengl')][string]$Backend = 'default',
    [switch]$LimitStartup, [switch]$SpatialGateAudit, [switch]$SpatialGateFilm, [switch]$Preview92AudioAudit, [switch]$Preview92WeaponAudioAudit, [switch]$WeaponQuick, [int]$WeaponStart=0, [int]$WeaponEnd=12,
    [switch]$FilmWhirlpool,
    [switch]$FilmOlympians,
    [switch]$OlympianOceanAudit,
    [switch]$OlympianOceanReplay,
    [switch]$OlympianSourceAudit,
    [switch]$OlympianAscensionAudit,
    [switch]$OlympianTsunamiAudit,
    [switch]$OlympianQuakeAudit,
    [switch]$OlympianNoChargeAudit,
    [switch]$OlympianMythicReworkAudit,
    [switch]$OlympianCosmicAudit,
    [switch]$OlympianCosmicCloseAudit,
    [switch]$OlympianAstralAudit,
    [switch]$HeadOnly,
    [switch]$BossVisualQuick,
    [switch]$BossMotionFilm,
    [switch]$BossPlaytest,
    [switch]$BossTemplePlaytest,
    [switch]$BossVenueFilm,
    [switch]$BossMotionHighlights,
    [switch]$BossFilmWideOnly,
    [switch]$BossFilmQualityPass,
    [switch]$BossChronosAudit,
    [switch]$BossTimeAudit,
    [switch]$BossClockworkFilm,
    [switch]$BossPrismaticReview,
    [ValidateRange(600,3600)][int]$BossTrialTicks = 3000,
    [ValidateSet('both','cronus','chronos','chaos')][string]$BossFilmOnly = 'both',
    [switch]$BossArenaReplay,
    [string]$BossArenaSource = 'build/alpha-server-arena-preview84-c/world',
    [string]$Java25 = $env:JAVA_HOME,
    [string]$EverTerraJar = 'build/libs/everterra-next-1.0.0.jar',
    [string[]]$ExtraMod = @()
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $root
if (-not $Java25) { throw 'Set JAVA_HOME to a JDK 25 installation or pass -Java25.' }
$jdk = Join-Path $Java25 'bin'
$dir = Join-Path $root "build/alpha-client-$Profile-$Run"
if (Test-Path -LiteralPath $dir) { throw "Use a new run ID. Directory already exists: $dir" }
$launchFile = Join-Path $root 'build/alpha-client-launch.json'
if (-not (Test-Path -LiteralPath $launchFile)) {
    $env:JAVA_HOME = $Java25
    & .\gradlew.bat --offline --no-configuration-cache -I tools/alpha/client-launch.init.gradle alphaClientLaunch
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
$launch = Get-Content -Raw -LiteralPath $launchFile | ConvertFrom-Json
New-Item -ItemType Directory -Path "$dir/mods","$dir/test-classes" | Out-Null
if ($OlympianOceanReplay -or $OlympianTsunamiAudit) {
    $source = (Resolve-Path -LiteralPath "$root/build/alpha-server-preview57-ocean-audit/world").Path
    if (!$source.StartsWith("$root\build\", [StringComparison]::OrdinalIgnoreCase)) { throw "Unexpected replay path" }
    New-Item -ItemType Directory -Path "$dir/saves" | Out-Null
    Copy-Item -LiteralPath $source -Destination "$dir/saves/OceanAudit" -Recurse
}
if ($BossArenaReplay) {
    $source = (Resolve-Path -LiteralPath (Join-Path $root $BossArenaSource)).Path
    if (!$source.StartsWith("$root\build\", [StringComparison]::OrdinalIgnoreCase)) { throw "Unexpected arena replay source" }
    New-Item -ItemType Directory -Path "$dir/saves" -Force | Out-Null
    $names=if($BossTemplePlaytest){@("ArenaCronus","ArenaChaos")}else{@("ArenaFilm")}
    foreach($n in $names){
        Copy-Item -LiteralPath $source -Destination "$dir/saves/$n" -Recurse
        if($n -eq "ArenaChaos"){$x=-6371;$y=145;$z=5831}else{$x=-5601;$y=165;$z=5831}
        & python "$PSScriptRoot/patch-test-spawn.py" "$dir/saves/$n/level.dat" $x $y $z
        if($LASTEXITCODE -ne 0){throw "Isolated spawn patch failed"}
    }
}
if ($Profile -ne 'renderer-control') {
    Copy-Item -LiteralPath $EverTerraJar -Destination "$dir/mods/everterra-next.jar"
}
foreach ($mod in $ExtraMod) { Copy-Item -LiteralPath $mod -Destination "$dir/mods" }
if ($Profile -eq 'trinket-slots') {
    New-Item -ItemType Directory -Path "$dir/config" -Force | Out-Null
    @{
        ui_style='flat_sidebar';sidebar_height=8;show_slot_indicator=$true;show_slot_name_tooltip=$true
        show_item_tooltip=$true;highlight_compatible_slots=$true
        gameplay=@{equipment_hiding=$false;cosmetic_slots=$false}
    } | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath "$dir/config/trinkets.json" -Encoding utf8NoBOM
}
$quote = { param($value) '"' + $value.Replace('\', '\\').Replace('"', '\"') + '"' }
$testSource = if ($Profile -eq 'whirlpool') { "$PSScriptRoot/whirlpool/AlphaClientTest.java" } else { "$PSScriptRoot/AlphaClientTest.java" }
if ($Profile -eq 'height-lab') { $testSource = "$root/tools/alpha/height-lab/AlphaClientTest.java" }
if ($Profile -eq 'whirlpool-deep') { $testSource = "$PSScriptRoot/whirlpool-deep/AlphaClientTest.java" }
if ($Profile -eq 'swell') { $testSource = "$PSScriptRoot/swell/AlphaClientTest.java" }
if ($Profile -eq 'swell-boat') { $testSource = "$PSScriptRoot/swell-boat/AlphaClientTest.java" }
if ($Profile -eq 'swell-entities') { $testSource = "$PSScriptRoot/swell-entities/AlphaClientTest.java" }
if ($Profile -eq 'marine') { $testSource = "$PSScriptRoot/marine/AlphaClientTest.java" }
if ($Profile -eq 'nephrite') { $testSource = "$PSScriptRoot/nephrite/AlphaClientTest.java" }
if ($Profile -eq 'jade-crafting') { $testSource = "$PSScriptRoot/jade-crafting/AlphaClientTest.java" }
if ($Profile -eq 'kunlun-storm') { $testSource = "$PSScriptRoot/kunlun-storm/AlphaClientTest.java" }
if ($Profile -eq 'kunlun') { $testSource = "$PSScriptRoot/kunlun/AlphaClientTest.java" }
if ($Profile -eq 'olympus') { $testSource = "$PSScriptRoot/olympus/AlphaClientTest.java" }
if ($Profile -eq 'olympian-weapons') { $testSource = "$PSScriptRoot/AlphaClientTest.java" }
if ($Profile -eq 'olympus-bosses') { $testSource = "$PSScriptRoot/olympus-bosses/AlphaClientTest.java" }
if ($Profile -eq 'olympus-bosses' -and ($BossPlaytest -or $BossTemplePlaytest)) { $testSource = "$PSScriptRoot/olympus-boss-playtest/AlphaClientTest.java" }
if ($Profile -eq 'olympus-boss-ritual') { $testSource = "$PSScriptRoot/olympus-boss-ritual/AlphaClientTest.java" }
if ($Profile -eq 'mythic-frontier') { $testSource = "$PSScriptRoot/mythic-frontier/AlphaClientTest.java" }
if ($Profile -eq 'penglai-ao-journey') { $testSource = "$PSScriptRoot/penglai-ao-journey/AlphaClientTest.java" }
if ($Profile -eq 'penglai-relic-models') { $testSource = "$PSScriptRoot/penglai-relic-models/AlphaClientTest.java" }
if ($Profile -eq 'penglai-content') { $testSource = "$PSScriptRoot/penglai-content/AlphaClientTest.java" }
if ($Profile -eq 'regional-relics') { $testSource = "$PSScriptRoot/regional-relics/AlphaClientTest.java" }
if ($Profile -eq 'penglai') { $testSource = "$PSScriptRoot/penglai/AlphaClientTest.java" }
if ($Profile -eq 'kunlun-audit') { $testSource = "$PSScriptRoot/kunlun-audit/AlphaClientTest.java" }
if ($Profile -eq 'relic-buffs') { $testSource = "$PSScriptRoot/relic-buffs/AlphaClientTest.java" }
if ($Profile -eq 'trinket-slots') { $testSource = "$PSScriptRoot/trinket-slots/AlphaClientTest.java" }
if ($Profile -eq 'lightning') { $testSource = "$PSScriptRoot/lightning/AlphaClientTest.java" }
if ($Profile -eq 'stormvein-density') { $testSource = "$PSScriptRoot/stormvein-density/AlphaClientTest.java" }
if ($Profile -eq 'stormvein') { $testSource = "$PSScriptRoot/stormvein/AlphaClientTest.java" }
if ($Profile -eq 'showcase-items') { $testSource = "$PSScriptRoot/showcase-items/AlphaClientTest.java" }
if ($Profile -eq 'relic-models') { $testSource = "$PSScriptRoot/relic-models/AlphaClientTest.java" }
if ($Profile -eq 'relic-motion') { $testSource = "$PSScriptRoot/relic-motion/AlphaClientTest.java" }
if ($Profile -like 'basin*') { $testSource = "$PSScriptRoot/basin/AlphaClientTest.java" }
if ($SpatialGateAudit -or $SpatialGateFilm) { $testSource = "$PSScriptRoot/../spatial-gate/AlphaClientTest.java" }
if ($Preview92AudioAudit -or $Preview92WeaponAudioAudit) { $testSource = "$PSScriptRoot/../preview92-audio/AlphaClientTest.java" }
$compileClasspath = (($launch.classpath.Split(';') | Where-Object { $_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*" }) -join ';') + ';' + (Resolve-Path -LiteralPath $EverTerraJar).Path
if ($Profile -in @('jade-crafting','stormvein','stormvein-density','showcase-items','lightning','relic-buffs','trinket-slots','regional-relics')) { $compileClasspath += ';' + (Join-Path $root 'build/preview28-test-deps/trinkets-4.2.1+26.3.jar') }
@('-cp', $compileClasspath, '-d', "$dir/test-classes", $testSource) |
    ForEach-Object { & $quote $_ } | Set-Content -LiteralPath "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$testMod = Get-Content -Raw -LiteralPath "$PSScriptRoot/fabric.mod.json" | ConvertFrom-Json -AsHashtable
if ($Profile -eq 'renderer-control') { $testMod.depends.Remove('everterra_next') }
$testMod | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
if ($Profile -eq 'trinket-slots') { Copy-Item -LiteralPath "$PSScriptRoot/trinket-slots/resources/data" -Destination "$dir/test-classes" -Recurse }
if ($Preview92AudioAudit -or $Preview92WeaponAudioAudit) {
    $soundManifest = foreach ($group in @('boss','mythic','legendary','gate','world')) {
        $entries=Get-Content -LiteralPath "$root/tools/audio/preview92_${group}_entries.json" -Raw | ConvertFrom-Json -AsHashtable
        foreach ($id in $entries.Keys) { $group+[char]9+$id }
    }
    $soundManifest | Set-Content -LiteralPath "$dir/test-classes/preview92_expected_sounds.tsv" -Encoding utf8NoBOM
}
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$deps = ($launch.classpath.Split(';') | Where-Object {
    $_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"
}) -join ';'
$arguments = @($launch.jvm) + @(
    $(if ($Profile -eq 'olympus-bosses' -or $OlympianAscensionAudit -or $OlympianQuakeAudit -or $OlympianNoChargeAudit -or $OlympianMythicReworkAudit -or $OlympianCosmicAudit -or $OlympianCosmicCloseAudit -or $OlympianAstralAudit) { '-Xmx2G' } else { '-Xmx3G' }), '-Dfabric.client.gametest', '-Dfabric.client.gametest.modid=everterra_alpha_client_test',
    "-Deverterra.alpha.profile=$Profile", '-Deverterra.freshwater.trace=true', '-Deverterra.kunlun.trace=true',
    "-XX:ErrorFile=$dir/hs_err_pid%p.log", "-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg", '-Dfabric.dli.env=client',
    '-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient'
)
foreach ($entry in $launch.props.PSObject.Properties) {
    $arguments += "-D$($entry.Name)=$($entry.Value)"
}
if ($LimitStartup) { $arguments += @('-XX:ActiveProcessorCount=4', '-Dorg.lwjgl.system.allocator=system', "-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives") }
if ($HeadOnly) { $arguments += '-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true' }
if ($SpatialGateFilm) { $arguments += "-Deverterra.spatialGateFilm=true" }
if ($Preview92WeaponAudioAudit) { $arguments += "-Deverterra.preview92.weaponAudioAudit=true" }
$arguments += "-Deverterra.apeiron.quick=$($WeaponQuick.ToString().ToLowerInvariant())","-Deverterra.apeiron.start=$WeaponStart","-Deverterra.apeiron.end=$WeaponEnd"
if ($BossVisualQuick) { $arguments += '-Deverterra.alpha.bossVisualQuick=true' }
if ($BossMotionFilm) { $arguments += '-Deverterra.alpha.bossMotionFilm=true' }
$arguments += "-Deverterra.alpha.bossFilmOnly=$BossFilmOnly"
$arguments += "-Deverterra.alpha.chronosAudit=$($BossChronosAudit.ToString().ToLowerInvariant())"
$arguments += "-Deverterra.alpha.timeAudit=$($BossTimeAudit.ToString().ToLowerInvariant())","-Deverterra.alpha.clockworkFilm=$($BossClockworkFilm.ToString().ToLowerInvariant())","-Deverterra.alpha.prismaticReview=$($BossPrismaticReview.ToString().ToLowerInvariant())"
$arguments += "-Deverterra.alpha.bossTrialTicks=$BossTrialTicks"
if ($BossMotionHighlights) { $arguments += '-Deverterra.alpha.bossMotionHighlights=true' }
if ($BossFilmWideOnly) { $arguments += '-Deverterra.alpha.bossFilmWideOnly=true' }
if ($BossFilmQualityPass) { $arguments += '-Deverterra.alpha.bossFilmQualityPass=true' }
if ($BossTemplePlaytest) { $arguments += '-Deverterra.alpha.bossTemplePlaytest=true' }
if ($BossVenueFilm) { $arguments += '-Deverterra.alpha.bossVenueFilm=true' }
if ($BossArenaReplay) { $arguments += '-Deverterra.alpha.bossArenaReplay=true' }
if ($HeadOnly -and ($Profile -in @('olympus-bosses','olympus-boss-ritual') -or ($Profile -in @('olympian-weapons','regional-relics') -and ($ExtraMod -match 'bettercombat')))) { $arguments += '-Deverterra.alpha.lightweightStatues=true' }
if ($FilmOlympians) { $arguments += '-Deverterra.olympian.film=true' }
if ($OlympianOceanAudit) { $arguments += '-Deverterra.olympian.oceanAudit=true' }
if ($OlympianOceanReplay) { $arguments += '-Deverterra.olympian.oceanReplay=true' }
if ($OlympianSourceAudit) { $arguments += '-Deverterra.olympian.sourceAudit=true' }
if ($OlympianAscensionAudit) { $arguments += '-Deverterra.olympian.ascensionAudit=true' }
if ($OlympianTsunamiAudit) { $arguments += '-Deverterra.olympian.tsunamiAudit=true' }
if ($OlympianQuakeAudit) { $arguments += '-Deverterra.olympian.quakeAudit=true' }
if ($OlympianNoChargeAudit) { $arguments += '-Deverterra.olympian.noChargeAudit=true' }
if ($OlympianMythicReworkAudit) { $arguments += '-Deverterra.olympian.mythicReworkAudit=true' }
if ($OlympianCosmicAudit -or $OlympianCosmicCloseAudit -or $OlympianAstralAudit) { $arguments += '-Deverterra.olympian.cosmicAudit=true' }
if ($OlympianCosmicCloseAudit) { $arguments += '-Deverterra.olympian.cosmicCloseAudit=true' }
if ($OlympianAstralAudit) { $arguments += '-Deverterra.olympian.astralAudit=true' }
if ($Profile -eq 'whirlpool' -and $FilmWhirlpool) { $arguments += '-Deverterra.whirlpool.film=true' }
$arguments += @('-cp', $deps, $launch.main) + @($launch.args) + @(
    '--gameDir', $dir, '--username', 'AlphaPlaytest', '--accessToken', '0', '--width', '1280', '--height', '720'
)
if ($Backend -ne 'default') { $arguments += @('--graphicsBackend', $Backend) }
$arguments | ForEach-Object { & $quote $_ } | Set-Content -LiteralPath "$dir/client.args" -Encoding utf8NoBOM
$process = Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
$timeoutMs=if ($Profile -in @('olympus','olympian-weapons','olympus-bosses','olympus-boss-ritual')) { 1200000 } else { 600000 }; if (!$process.WaitForExit($timeoutMs)) {
    $process.Kill()
    throw "Client exceeded configured test timeout. See $dir/logs/latest.log"
}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 30
if ($process.ExitCode -ne 0) { Write-Output "Client process exit code $($process.ExitCode)"; Get-Content -LiteralPath "$dir/stderr.txt" -Tail 24; Get-Content -LiteralPath "$dir/stdout.txt" -Tail 24; exit $process.ExitCode }
if (-not (Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS' -Quiet)) { throw "Missing success marker in $dir" }
if ($Profile -eq 'both' -and -not (Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS packs' -Quiet)) {
    throw "Missing success marker for the pack profile in $dir"
}



























