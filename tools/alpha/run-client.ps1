param(
    [Parameter(Mandatory)][ValidateSet('default','packs','both','renderer-control','new-defaults','planet','planet-smoke','relief-review','wall','rivers','terrain-survey','coastal-forks','freshwater-scheduler','whirlpool','whirlpool-deep','swell','swell-boat','swell-entities','marine','nephrite','jade-crafting','stormvein','stormvein-density','showcase-items','relic-models','relic-motion','lightning','relic-buffs','trinket-slots','kunlun','kunlun-audit','kunlun-storm','penglai','penglai-content','regional-relics','penglai-relic-models','penglai-ao-journey','mythic-frontier','region115','olympian117','olympian117-film','olympus','olympian-weapons','legendary94','olympian96','olympian97','artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes','olympus-bosses','olympus-boss-ritual','basin','basin-survey','basin-baseline')][string]$Profile,
    [Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9-]+$')][string]$Run,
    [ValidateSet('default','vulkan','opengl')][string]$Backend = 'default',
    [switch]$LimitStartup,
    [switch]$FilmWhirlpool,
    [switch]$FilmOlympians,
    [switch]$OlympianOceanAudit,
    [switch]$OlympianOceanReplay,
    [switch]$OceanSurfaceSquareAudit,
    [switch]$OceanSkywalkAudit,
    [switch]$OlympianSourceAudit,
    [switch]$OlympianAscensionAudit,
    [switch]$OlympianTsunamiAudit,
    [switch]$OlympianQuakeAudit,
    [switch]$OlympianNoChargeAudit,
    [switch]$OlympianMythicReworkAudit,
    [switch]$OlympianCosmicAudit,
    [switch]$OlympianCosmicCloseAudit,
    [switch]$OlympianAstralAudit,
    [switch]$LegendaryStormCrownOnly,
    [switch]$Olympian96AfterTrinkets,
    [switch]$HeadOnly,
    [switch]$ArtemisAuraQuick,
    [switch]$ArtemisPursuitOnly,
    [switch]$ArtemisPursuitFast,
    [switch]$Artemis102, [switch]$Artemis101, [switch]$Artemis100BowAndMoon, [switch]$Artemis100MoonOnly, [switch]$Artemis100PursuitBowOnly,
    [switch]$BossVisualQuick,
    [switch]$BossMotionFilm,[switch]$BossMotionOnly,[switch]$BossTrackMotion,[switch]$BossCastMotion,[switch]$BossReferenceDay,[switch]$BossFallingFilm,[switch]$BossLiveCast,[ValidateRange(640,1920)][int]$CaptureWidth=960,[ValidateRange(360,1080)][int]$CaptureHeight=540,
    [switch]$BossPlaytest,
    [switch]$BossTemplePlaytest,
    [switch]$BossCreativeRitual,
    [switch]$BossSoundAudit,
    [switch]$BossVenueFilm,
    [switch]$BossMotionHighlights,
    [switch]$BossFilmWideOnly,
    [switch]$BossFilmQualityPass,
    [switch]$BossChronosAudit,
    [switch]$BossTimeAudit,
    [switch]$BossClockworkFilm,
    [switch]$BossPrismaticReview,
    [switch]$BossChaosOriginReview,[switch]$BossChaosOriginFilm,[ValidateRange(0,23)][int]$BossChaosFilmStart=0,[ValidateRange(1,24)][int]$BossChaosFilmEnd=24,
    [ValidateRange(600,3600)][int]$BossTrialTicks = 3000,
    [ValidateSet('both','cronus','chronos','chaos')][string]$BossFilmOnly = 'both',
    [switch]$BossArenaReplay,
    [string]$BossArenaSource = 'build/alpha-server-arena-preview84-c/world',
    [string]$Java25 = $env:JAVA_HOME,
    [string]$EverTerraJar = 'build/libs/everterra-next-1.0.0.jar',
    [string[]]$ExtraMod = @()
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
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
        if($Profile -eq 'olympian117-film'){$x=-54684;$y=265;$z=-5418}elseif($n -eq "ArenaChaos"){$x=-6371;$y=145;$z=5831}else{$x=-5601;$y=165;$z=5831}
        & python "$PSScriptRoot/patch-test-spawn.py" "$dir/saves/$n/level.dat" $x $y $z
        if($LASTEXITCODE -ne 0){throw "Isolated spawn patch failed"}
    }
}
if ($Profile -ne 'renderer-control') {
    Copy-Item -LiteralPath $EverTerraJar -Destination "$dir/mods/everterra-next.jar"
}
foreach ($mod in $ExtraMod) { Copy-Item -LiteralPath $mod -Destination "$dir/mods" }
if ($Profile -eq 'olympian97') {
    New-Item -ItemType Directory -Path "$dir/config" -Force | Out-Null
    @{render_trinkers_in_first_person=$true;gameplay=@{equipment_hiding=$false;cosmetic_slots=$false}} | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath "$dir/config/trinkets.json" -Encoding utf8NoBOM
}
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
if ($Profile -eq 'olympian-weapons') { $testSource = "$PSScriptRoot/olympian-weapons/AlphaClientTest.java" }
if ($Profile -eq 'legendary94') { $testSource = "$PSScriptRoot/legendary94/AlphaClientTest.java" }
if ($Profile -eq 'olympian96') { $testSource = "$PSScriptRoot/olympian96/AlphaClientTest.java" }
if ($Profile -eq 'olympian97') { $testSource = "$PSScriptRoot/olympian97/AlphaClientTest.java" }
if ($Profile -in @('artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes')) { $testSource = "$PSScriptRoot/$Profile/AlphaClientTest.java" }
if ($Profile -eq 'olympus-bosses') { $testSource = "$PSScriptRoot/olympus-bosses/AlphaClientTest.java" }
if ($Profile -eq 'olympus-bosses' -and ($BossPlaytest -or $BossTemplePlaytest)) { $testSource = "$PSScriptRoot/olympus-boss-playtest/AlphaClientTest.java" }
if ($Profile -eq 'olympus-boss-ritual') { $testSource = "$PSScriptRoot/olympus-boss-ritual/AlphaClientTest.java" }
if ($BossCreativeRitual) { $testSource = "$PSScriptRoot/olympus-boss-creative/AlphaClientTest.java" }
if ($Profile -eq 'mythic-frontier') { $testSource = "$PSScriptRoot/mythic-frontier/AlphaClientTest.java" }
if ($Profile -eq 'region115') { $testSource = "$PSScriptRoot/region115/AlphaClientTest.java" }
if ($Profile -eq 'olympian117') { $testSource = "$PSScriptRoot/olympian117/AlphaClientTest.java" }
if ($Profile -eq 'olympian117-film') { $testSource = "$PSScriptRoot/olympian117-film/AlphaClientTest.java" }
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
$compileClasspath = $launch.classpath
if ($Profile -in @('region115','olympian117','olympian117-film','legendary94','olympian96','olympian97','artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes') -or $OceanSurfaceSquareAudit) { $compileClasspath = (Resolve-Path -LiteralPath $EverTerraJar).Path + ';' + $compileClasspath }
if ($Profile -in @('olympian96','olympian97','artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes')) { $compileClasspath += ';' + (Join-Path $root 'build/preview28-test-deps/trinkets-4.2.1+26.3.jar') }
if ($Profile -in @('jade-crafting','stormvein','stormvein-density','showcase-items','lightning','relic-buffs','trinket-slots','regional-relics')) { $compileClasspath += ';' + (Join-Path $root 'build/preview28-test-deps/trinkets-4.2.1+26.3.jar') }
@('-cp', $compileClasspath, '-d', "$dir/test-classes", $testSource) |
    ForEach-Object { & $quote $_ } | Set-Content -LiteralPath "$dir/compile.args" -Encoding utf8NoBOM
& "$jdk/javac.exe" "@$dir/compile.args"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$testMod = Get-Content -Raw -LiteralPath "$PSScriptRoot/fabric.mod.json" | ConvertFrom-Json -AsHashtable
if ($Profile -eq 'renderer-control') { $testMod.depends.Remove('everterra_next') }
$testMod | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath "$dir/test-classes/fabric.mod.json" -Encoding utf8NoBOM
if ($Profile -eq 'trinket-slots') { Copy-Item -LiteralPath "$PSScriptRoot/trinket-slots/resources/data" -Destination "$dir/test-classes" -Recurse }
& "$jdk/jar.exe" --create --file "$dir/mods/alpha-client-test.jar" -C "$dir/test-classes" .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$deps = ($launch.classpath.Split(';') | Where-Object {
    $_ -notlike "$root\build\classes\*" -and $_ -notlike "$root\build\resources\*"
}) -join ';'
$arguments = @($launch.jvm) + @(
    $(if ($Profile -in @('olympus-bosses','legendary94','olympian96','olympian97','artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes') -or $OceanSurfaceSquareAudit -or $OlympianAscensionAudit -or $OlympianQuakeAudit -or $OlympianNoChargeAudit -or $OlympianMythicReworkAudit -or $OlympianCosmicAudit -or $OlympianCosmicCloseAudit -or $OlympianAstralAudit) { '-Xmx2G' } else { '-Xmx3G' }), '-Dfabric.client.gametest', '-Dfabric.client.gametest.modid=everterra_alpha_client_test',
    "-Deverterra.alpha.profile=$Profile", '-Deverterra.freshwater.trace=true', '-Deverterra.kunlun.trace=true',
    "-XX:ErrorFile=$dir/hs_err_pid%p.log", "-Dfabric.dli.config=$root/.gradle/loom-cache/launch.cfg", '-Dfabric.dli.env=client',
    '-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient'
)
foreach ($entry in $launch.props.PSObject.Properties) {
    $arguments += "-D$($entry.Name)=$($entry.Value)"
}
if ($LimitStartup) { $arguments += @('-XX:ActiveProcessorCount=4', '-Dorg.lwjgl.system.allocator=system', "-Dorg.lwjgl.system.SharedLibraryExtractPath=$dir/natives") }
if ($HeadOnly) { $arguments += '-Deverterra.alpha.headOnly=true' }
if ($ArtemisAuraQuick) { $arguments += '-Deverterra.artemis98.auraOnly=true' }
if ($ArtemisPursuitOnly) { $arguments += '-Deverterra.artemis99.pursuitOnly=true' }
if ($ArtemisPursuitFast) { $arguments += '-Deverterra.artemis99.pursuitFast=true' }
if ($Artemis102) { $arguments += @('-Deverterra.artemis102=true','-Deverterra.artemis101=true','-Deverterra.artemis100.moonAfter=true') }
if ($Artemis101) { $arguments += @('-Deverterra.artemis101=true','-Deverterra.artemis100.moonAfter=true') }
if ($Artemis100BowAndMoon) { $arguments += @('-Deverterra.artemis100.pursuitBowOnly=true','-Deverterra.artemis100.moonAfter=true') }
if ($Artemis100MoonOnly) { $arguments += @('-Deverterra.artemis100.moonOnly=true','-Deverterra.artemis100.moonAfter=true') }
if ($Artemis100PursuitBowOnly) { $arguments += '-Deverterra.artemis100.pursuitBowOnly=true' }
if ($Profile -in @('legendary94','olympian96','olympian97','artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes')) { $arguments += '-Deverterra.alpha.lightweightStatues=true' }
if ($LegendaryStormCrownOnly) { $arguments += '-Deverterra.legendary95.stormOnly=true' }
if ($Olympian96AfterTrinkets) { $arguments += '-Deverterra.olympian96.afterTrinkets=true' }
if ($BossVisualQuick) { $arguments += '-Deverterra.alpha.bossVisualQuick=true' }
if ($BossCastMotion) { $arguments += '-Deverterra.alpha.bossCastMotion=true' }
if ($BossReferenceDay) { $arguments += '-Deverterra.alpha.bossReferenceDay=true' }
if ($BossFallingFilm) { $arguments += '-Deverterra.alpha.bossFallingFilm=true' }
if ($BossSoundAudit) { $arguments += '-Deverterra.alpha.bossSoundAudit=true' }
if ($BossLiveCast) { $arguments += '-Deverterra.alpha.bossLiveCast=true' }
if ($BossMotionFilm -or $BossMotionOnly) { $arguments += '-Deverterra.alpha.bossMotionFilm=true' };if($BossMotionOnly){$arguments += '-Deverterra.alpha.bossMotionOnly=true'}
$arguments += "-Deverterra.alpha.bossFilmOnly=$BossFilmOnly"
$arguments += "-Deverterra.alpha.chronosAudit=$($BossChronosAudit.ToString().ToLowerInvariant())"
$arguments += "-Deverterra.alpha.timeAudit=$($BossTimeAudit.ToString().ToLowerInvariant())","-Deverterra.alpha.clockworkFilm=$($BossClockworkFilm.ToString().ToLowerInvariant())","-Deverterra.alpha.prismaticReview=$($BossPrismaticReview.ToString().ToLowerInvariant())","-Deverterra.alpha.chaosOriginReview=$($BossChaosOriginReview.ToString().ToLowerInvariant())","-Deverterra.alpha.chaosOriginFilm=$($BossChaosOriginFilm.ToString().ToLowerInvariant())","-Deverterra.alpha.chaosFilmStart=$BossChaosFilmStart","-Deverterra.alpha.chaosFilmEnd=$BossChaosFilmEnd"
$arguments += "-Deverterra.alpha.bossTrialTicks=$BossTrialTicks"
if ($BossTrackMotion) { $arguments += '-Deverterra.alpha.bossTrackMotion=true' }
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
if ($OceanSurfaceSquareAudit) { $arguments += @('-Deverterra.ocean.squareAudit=true','-Deverterra.alpha.lightweightStatues=true') }
if ($OceanSkywalkAudit) { $arguments += '-Deverterra.ocean.skywalkAudit=true' }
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
    '--gameDir', $dir, '--username', 'AlphaPlaytest', '--accessToken', '0', '--width', [string]$CaptureWidth, '--height', [string]$CaptureHeight
)
if ($Backend -ne 'default') { $arguments += @('--graphicsBackend', $Backend) }
$arguments | ForEach-Object { & $quote $_ } | Set-Content -LiteralPath "$dir/client.args" -Encoding utf8NoBOM
$process = Start-Process -FilePath "$jdk/java.exe" -ArgumentList '@client.args' -WorkingDirectory $dir -WindowStyle Hidden -RedirectStandardOutput "$dir/stdout.txt" -RedirectStandardError "$dir/stderr.txt" -PassThru
$timeoutMs=if ($Profile -eq 'olympian117-film') { 2100000 } elseif ($Profile -in @('region115','olympian117','olympian117-film','olympus','olympian-weapons','legendary94','olympian96','olympian97','artemis98','artemis100-homing','armor98-athena-ares','armor98-forge-hermes','olympus-bosses','olympus-boss-ritual')) { 1200000 } else { 600000 }; if (!$process.WaitForExit($timeoutMs)) {
    $process.Kill()
    throw "Client exceeded configured test timeout. See $dir/logs/latest.log"
}
Get-Content -LiteralPath "$dir/logs/latest.log" -Tail 30
if ($process.ExitCode -ne 0) { Write-Output "Client process exit code $($process.ExitCode)"; Get-Content -LiteralPath "$dir/stderr.txt" -Tail 24; Get-Content -LiteralPath "$dir/stdout.txt" -Tail 24; exit $process.ExitCode }
if (-not (Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS' -Quiet)) { throw "Missing success marker in $dir" }
if ($Profile -eq 'both' -and -not (Select-String -LiteralPath "$dir/logs/latest.log" -Pattern 'ALPHA PASS packs' -Quiet)) {
    throw "Missing success marker for the pack profile in $dir"
}






















