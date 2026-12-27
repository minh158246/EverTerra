param([Parameter(Mandatory)][string]$Run,[int]$Step=6,[ValidateSet('first','second','both')][string]$Part='both',[string]$BuildLabel='Ascendant')
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
Set-Location -LiteralPath $root
$frames=(Resolve-Path "build/alpha-client-olympian-weapons-$Run/film").Path
$dest="Output/alpha/$BuildLabel-Apeiron-Weapon-Showcase"
$tmp="build/apeiron-weapon-encoded-$Run"
New-Item -ItemType Directory $tmp,$dest -Force|Out-Null
$names=@('Astral Rupture','Primordial Disorder','Event Horizon','Cosmic Unmaking','World Seam','Primordial Genesis','Chaos Sea','Law Dissolution','Causality Break','Probability Collapse','Primordial Convergence','Before Existence')
$keys=@('V','B','R','Z','X','V','B','R','Z','X','V','B')
$dirs=@(Get-ChildItem $frames -Directory|Sort Name)
$parts=if($Part -eq 'both'){@('first','second')}else{@($Part)}
foreach($group in $parts){
 $selected=if($group-eq 'first'){@($dirs|Where-Object {[int]$_.Name.Substring(0,2)-le 6})}else{@($dirs|Where-Object {[int]$_.Name.Substring(0,2)-gt 6})}
 if($selected.Count-ne 6){throw "Expected six complete skill folders for $group, found $($selected.Count)"}
 $clips=@()
 foreach($dir in $selected){
  $idx=[int]$dir.Name.Substring(0,2)-1;$page=[int][Math]::Floor($idx/5)+1
  foreach($angle in 'first-person','third-person','overhead'){
    $src=Join-Path $dir.FullName $angle
    $n=@(Get-ChildItem $src -Filter 'frame-*.png').Count
    if($n-lt 5){throw "Insufficient frames $src"}
    $clip=Join-Path (Resolve-Path $tmp).Path "$($dir.Name)-$angle.mp4"
    $view=$angle.ToUpper().Replace('-',' ')
    $label="APEIRON  |  PAGE $page  $($keys[$idx])  |  $($names[$idx])  |  $view"
    $f="fps=30,drawbox=x=0:y=0:w=iw:h=54:color=black@0.68:t=fill,drawtext=fontfile='C\:/Windows/Fonts/arialbd.ttf':text='$label':fontsize=25:fontcolor=white:x=16:y=13"
    & ffmpeg -hide_banner -loglevel error -y -framerate "20/$Step" -i "$src/frame-%03d.png" -vf $f -c:v libx264 -threads 2 -preset fast -crf 20 -pix_fmt yuv420p -an -movflags +faststart $clip
    if($LASTEXITCODE-ne 0){throw "Encode failed $clip"}
    $clips+="file '$($clip.Replace('\','/'))'"
  }
 }
 $list=Join-Path (Resolve-Path $tmp).Path "$group-concat.txt";$clips|Set-Content $list -Encoding utf8NoBOM
 $suffix=if($group -eq 'first'){'01-Skills-01-06'}else{'02-Skills-07-12'}
 $out=Join-Path (Resolve-Path $dest).Path "Apeiron-$suffix-$BuildLabel.mp4"
 & ffmpeg -hide_banner -loglevel error -y -f concat -safe 0 -i $list -c copy -movflags +faststart $out
 if($LASTEXITCODE-ne 0){throw "Concat failed $out"}
 & ffmpeg -hide_banner -v error -i $out -f null NUL
 if($LASTEXITCODE-ne 0){throw "Decode audit failed $out"}
 Get-Item $out|Select FullName,Length
 & ffprobe -v error -show_entries format=duration:stream=width,height,r_frame_rate,codec_name -of default=noprint_wrappers=1 $out
}
