param([Parameter(Mandatory)][string]$EverTerraJar,[string]$Run='animation-audit')
$ErrorActionPreference='Stop';$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path;Set-Location -LiteralPath $root
if($Run -notmatch '^[a-zA-Z0-9_-]+$'){throw 'Invalid run name'}
$d="build/preview120-$Run";if(Test-Path -LiteralPath $d){throw 'Choose a new run name'};New-Item -ItemType Directory -Path $d|Out-Null
$jdk='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin';$launch=Get-Content 'build/alpha-client-launch.json' -Raw|ConvertFrom-Json;$jar=(Resolve-Path -LiteralPath $EverTerraJar).Path
$cp=$jar+';'+$launch.classpath; $quote={param($s) '"'+$s.Replace('\','/')+'"'}
@('-encoding','UTF-8','-proc:none','-cp',(& $quote $cp),'-d',(& $quote ((Resolve-Path $d).Path)),(& $quote (Join-Path $PSScriptRoot 'AnimationAudit.java')))|Set-Content -Encoding ascii "$d/compile.args"
& "$jdk/javac.exe" "@$d/compile.args";if($LASTEXITCODE -ne 0){throw 'Animation audit compile failed'}
@('-cp',(& $quote ((Resolve-Path $d).Path+';'+$cp)),'com.everterra.next.client.AnimationAudit')|Set-Content -Encoding ascii "$d/run.args"
& "$jdk/java.exe" "@$d/run.args";if($LASTEXITCODE -ne 0){throw 'Animation audit failed'}
