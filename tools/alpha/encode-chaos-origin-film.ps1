param([Parameter(Mandatory)][string]$Run,[ValidateRange(1,4)][int]$Phase=1)
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path;Set-Location $root
$src=Join-Path $root "build/alpha-client-olympus-bosses-$Run/chaos-film"
$out=Join-Path $root 'Output/alpha/Preview89-Chaos-Boss-Film'
New-Item -ItemType Directory -Force $out|Out-Null
$work=Join-Path $out ("phase-"+$Phase+"-segments");New-Item -ItemType Directory -Force $work|Out-Null
$names=@('Primordial Genesis','Celestial Ruin','Unstable Creation','Primordial Pulse','Eightfold Chaos','Genesis Cataclysm','Reality Fracture','Abyssal Singularity','Dimensional Inversion','Spatial Cataclysm','Mirror of Possibilities','World Devourer','Chaos Sea','Law Dissolution','Causality Break','Probability Collapse','Entropy Storm','Formless Incarnation','Return to Origin','Void Bloom','Primordial Convergence','Annihilation of Laws','Rebirth of Cosmos','Before Existence')
$list=@()
for($k=($Phase-1)*6;$k -lt $Phase*6;$k++){
 $d=Join-Path $src ('{0:00}' -f ($k+1));$fps=if($k -eq 23){'5/2'}else{'10/3'}
 for($view=0;$view -lt 2;$view++){
  $frames=@(Get-ChildItem -LiteralPath $d -Filter ('view'+$view+'-*.png')|Sort Name)
  if($frames.Count -lt 3){throw "Incomplete skill $($k+1) view $view"}
  $file=Join-Path $work ('{0:00}-{1}.mp4' -f ($k+1),$view)
  $cam=if($view -eq 0){'PLAYER VIEW'}else{'OVERHEAD'}
  $label=('{0:00}  {1}  |  {2}' -f ($k+1),$names[$k],$cam)
  $vf="scale=1280:720:flags=lanczos,fps=30,drawtext=fontfile='C\:/Windows/Fonts/segoeui.ttf':text='$label':fontsize=30:fontcolor=white:box=1:boxcolor=black@0.72:boxborderw=9:x=22:y=54"
  & ffmpeg -v error -y -framerate $fps -start_number 0 -i (Join-Path $d ('view'+$view+'-%04d.png')) -vf $vf -c:v libx264 -threads 2 -crf 24 -preset fast -pix_fmt yuv420p -movflags +faststart -an $file
  if($LASTEXITCODE -ne 0){throw "encode failed: $file"}
  $list+="file '$($file.Replace('\','/'))'"
 }
}
$concat=Join-Path $work 'concat.txt';$list|Set-Content $concat -Encoding utf8NoBOM
$final=Join-Path $out ("Chaos-Boss-Phase-$Phase-Full-Skills.mp4")
& ffmpeg -v error -y -f concat -safe 0 -i $concat -c copy -movflags +faststart $final
if($LASTEXITCODE -ne 0){throw "concat failed"}
& ffmpeg -v error -i $final -f null -
if($LASTEXITCODE -ne 0){throw "decode failed"}
& ffprobe -v error -show_entries format=duration,size:stream=width,height,codec_name -of json $final
