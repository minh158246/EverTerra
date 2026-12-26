param(
    [Parameter(Mandatory)][string]$Run,
    [string]$FFmpeg = "ffmpeg",
    [string]$FFprobe = "ffprobe",
    [string]$Font = "$env:WINDIR/Fonts/segoeuib.ttf"
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath "$Run/storm-lit.png")) { throw "Use -FilmWhirlpool for both passes" }
if (-not (Select-String -LiteralPath "$Run/stdout.txt" -SimpleMatch 'ALPHA PASS whirlpool' -Quiet)) {
    throw "Only compare completed test runs"
}
foreach ($dir in @($Run, "$Run/storm")) {
    & "$PSScriptRoot/encode.ps1" -Run $dir -FFmpeg $FFmpeg -FFprobe $FFprobe
}
# The two clips use the same camera and physical tick rate. Align the first sampled server ticks.
$clear = @(Import-Csv -LiteralPath "$Run/timeline.csv")
$storm = @(Import-Csv -LiteralPath "$Run/storm/timeline.csv")
$start = [Math]::Max([int]$clear[0].tick,[int]$storm[0].tick)
$left = $start - [int]$clear[0].tick
$right = $start - [int]$storm[0].tick
$face = (Resolve-Path -LiteralPath $Font).Path.Replace('\','/').Replace(':','\:')
$style = "fontfile='$face':fontsize=26:fontcolor=white:y=16"
$layout = "[0:v]trim=start_frame=$left,setpts=PTS-STARTPTS[a];[1:v]trim=start_frame=$right,setpts=PTS-STARTPTS[b];" +
    "[a][b]hstack=inputs=2:shortest=1,pad=iw:ih+58:0:58:color=0x101F30," +
    "drawtext=$style" + ":text='Trời quang':x=24," +
    "drawtext=$style" + ":text='Dông   /   Bật Night Vision':x=w/2+24"
& $FFmpeg -v error -y -i "$Run/vortex.mp4" -i "$Run/storm/vortex.mp4" -filter_complex $layout -threads 3 -an -pix_fmt yuv420p -c:v libx264 -crf 17 -movflags +faststart "$Run/comparison.mp4"
if ($LASTEXITCODE -ne 0) { throw "Could not encode the side-by-side comparison" }
& $FFprobe -v error -select_streams v:0 -show_entries stream=width,height,nb_frames,duration "$Run/comparison.mp4"
