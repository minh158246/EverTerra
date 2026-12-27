param([Parameter(Mandatory)][string]$Run,[ValidateRange(4,12)][int]$Step=6,[string]$TailRun="",[ValidateRange(0,9)][int]$TailStart=3,[string]$Destination="Output/alpha/Preview89-Aion",[string]$Prefix="Aion",[switch]$CompactOverhead,[string[]]$Angles=@("first-person","third-person","overhead"),[int[]]$SkillIds=@())
$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$frames="build/alpha-client-olympian-weapons-$Run/film"
$dest=$Destination
$tmp="build/aionfilm-isolated/encoded-$Run"
New-Item -ItemType Directory -Path $tmp,$dest -Force|Out-Null
$names=@('Moment of Decay','Temporal Lock','Temporal Paradox','Epoch Acceleration','End of Ages','Temporal Reversal','Chrono Step','Future Severance','Eternal Recurrence','Absolute Time Zero')
$keys=@('V','B','R','Z','X','G page 2 | V','G page 2 | B','G page 2 | R','G page 2 | Z','G page 2 | X')
$dirs=@(Get-ChildItem $frames -Directory|Sort Name)
if($TailRun){$tail="build/alpha-client-olympian-weapons-$TailRun/film"; $dirs=@($dirs|Where-Object {[int]$_.Name.Substring(0,2)-le $TailStart})+@(Get-ChildItem $tail -Directory|Where-Object {[int]$_.Name.Substring(0,2)-gt $TailStart}|Sort Name)}
if($SkillIds.Count){$dirs=@($dirs|Where-Object {[int]$_.Name.Substring(0,2)-in $SkillIds});if($dirs.Count-ne $SkillIds.Count){throw "Missing targeted skill frames"}}elseif($dirs.Count-ne 10){throw "Expected all 10 skills, got $($dirs.Count)"}
$allParts=@()
foreach($angle in $Angles){
    $parts=@()
    foreach($dir in $dirs){
        $idx=[int]$dir.Name.Substring(0,2)-1
        $src=Join-Path $dir.FullName $angle
        $count=@(Get-ChildItem $src -Filter 'frame-*.png').Count
        if($count-lt 5){throw "Insufficient frame coverage $src ($count)"}
        $view=$angle.ToUpperInvariant()
        $label="AION  |  $($keys[$idx])  $($names[$idx])  |  $view"
        $clip=Join-Path (Resolve-Path $tmp).Path "$($dir.Name)-$angle.mp4"
        $crop=if($angle -eq "overhead" -and $CompactOverhead -and $idx -in @(5,6)){"crop=1000:562:140:158,"}elseif($angle -eq "overhead" -and $CompactOverhead -and $idx -in @(0,3)){"crop=800:450,"}elseif($angle -eq "overhead" -and $TailRun -and $idx -lt $TailStart){"crop=720:405,"}else{""}
        $f="${crop}scale=1280:720:flags=lanczos,drawbox=x=0:y=0:w=iw:h=52:color=black@0.72:t=fill,drawtext=fontfile='C\:/Windows/Fonts/arialbd.ttf':text='$label':fontsize=24:fontcolor=white:x=18:y=13,drawtext=fontfile='C\:/Windows/Fonts/arial.ttf':text='$Step-tick sampled gameplay | 20 TPS | no interpolation':fontsize=16:fontcolor=white:box=1:boxcolor=black@0.55:boxborderw=5:x=w-tw-12:y=h-th-12,fps=30"
        & ffmpeg -hide_banner -loglevel error -y -framerate "20/$Step" -i "$src/frame-%04d.png" -vf $f -c:v libx264 -threads 2 -preset fast -crf 22 -pix_fmt yuv420p -an -movflags +faststart $clip
        if($LASTEXITCODE-ne 0){throw "Encoding failed $clip"}
        $parts+="file '$($clip.Replace('\','/'))'"
        $allParts+="file '$($clip.Replace('\','/'))'"
    }
    $list=Join-Path (Resolve-Path $tmp).Path "concat-$angle.txt";$parts|Set-Content -LiteralPath $list -Encoding utf8NoBOM
    $out=Join-Path (Resolve-Path $dest).Path "$Prefix-$($dirs.Count)-Skills-$angle.mp4"
    & ffmpeg -hide_banner -loglevel error -y -f concat -safe 0 -i $list -c copy -movflags +faststart $out
    if($LASTEXITCODE-ne 0){throw "Concatenating failed $angle"}
    & ffprobe -v error -show_entries format=duration:stream=width,height,r_frame_rate,codec_name -of default=noprint_wrappers=1 $out
    & ffmpeg -v error -i $out -f null -
    if($LASTEXITCODE-ne 0){throw "Decode validation failed $angle"}
    if((Get-Item $out).Length -gt 19MB -and $dirs.Count-eq 10){
        for($group=0;$group -lt 2;$group++){
            $lo=$group*5;$hi=$lo+4
            $smallList=Join-Path (Resolve-Path $tmp).Path "concat-$angle-part$($group+1).txt"
            $parts[$lo..$hi] | Set-Content -LiteralPath $smallList -Encoding utf8NoBOM
            $small=Join-Path (Resolve-Path $dest).Path "$Prefix-Skills-$($lo+1)-$($hi+1)-$angle.mp4"
            & ffmpeg -hide_banner -loglevel error -y -f concat -safe 0 -i $smallList -c copy -movflags +faststart $small
            if($LASTEXITCODE-ne 0){throw "Split failed $small"}
            & ffmpeg -v error -i $small -f null -
            if($LASTEXITCODE-ne 0){throw "Split decode failed $small"}
            if((Get-Item $small).Length -gt 19MB){Write-Warning "Split still above 19MB: $small"}
        }
    }
}
Get-ChildItem $dest -File -Filter '*.mp4' | Select Name,Length,FullName
