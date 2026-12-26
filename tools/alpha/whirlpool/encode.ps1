param([Parameter(Mandatory)][string]$Run, [string]$FFmpeg = "ffmpeg", [string]$FFprobe = "ffprobe")
$ErrorActionPreference = 'Stop'
$frames = @(Import-Csv -LiteralPath "$Run/timeline.csv")
$points = @()
for($i=0;$i -lt $frames.Count;$i++){
    $row = $frames[$i]
    if($i+1 -lt $frames.Count -and [long]$frames[$i+1].tick -eq [long]$row.tick){ continue }
    $points += $row
}
if($points.Count -lt 40){throw 'Insufficient samples'}
$lines = @('ffconcat version 1.0')
for($i=0;$i -lt $points.Count;$i++){
    $row = $points[$i]
    $lines += ("file 'frames/{0:d4}.png'" -f [int]$row.frame)
    $lines += 'option framerate 20'
    $dt=if($i -lt $points.Count-1){[long]$points[$i+1].tick - [long]$row.tick}else{2}
    $lines += 'duration ' + ($dt/20.0).ToString('F2',[Globalization.CultureInfo]::InvariantCulture)
}
$lines | Set-Content "$Run/motion.ffconcat" -Encoding ascii
"Frames: $($points.Count) ticks: $($points[-1].tick)"
& $FFmpeg -v error -y -f concat -safe 0 -i "$Run/motion.ffconcat" -vf fps=20 -threads 3 -an -pix_fmt yuv420p -c:v libx264 -crf 16 -movflags +faststart "$Run/vortex.mp4"
if($LASTEXITCODE -ne 0){ throw 'encoding error' }
& $FFprobe -v error -select_streams v:0 -show_entries stream=width,height,nb_frames,duration "$Run/vortex.mp4"

