param()
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Set-Location -LiteralPath $root
$base='src/main/resources/assets/everterra_next'
$palette='["#9FBD91","#376B55","#77A884","#D2E6B9","#AE8C50","#6A5135","#964941","#3C7774","#769AC7","#374D84","#7667A6","#D6F3EC","#9ACBDD","#E9FFFA","#56615C","#6D9FAE"]'|ConvertFrom-Json
Add-Type -AssemblyName System.Drawing
$atlas=[Drawing.Bitmap]::new(64,64)
$rng=[Random]::new(301)
for($t=0;$t -lt 16;$t++){
 $c=[Drawing.ColorTranslator]::FromHtml($palette[$t]);$ox=($t%4)*16;$oy=[Math]::Floor($t/4)*16
 for($y=0;$y -lt 16;$y++){for($x=0;$x -lt 16;$x++){
  $noise=if($t -eq 13){0}else{[int]([Math]::Sin(($x+$y*.44)*.52)*3+[Math]::Cos(($x*.3-$y*.7))*2+$rng.Next(-3,4))}
  $red=[Math]::Clamp($c.R+$noise,0,255);$green=[Math]::Clamp($c.G+$noise,0,255);$blue=[Math]::Clamp($c.B+$noise,0,255)
  $atlas.SetPixel($ox+$x,$oy+$y,[Drawing.Color]::FromArgb($red,$green,$blue))
 }}
}
# Animated atlas (8 64x64 frames). All ordinary jade remains a subtle stone sheen;
# cold crystal and emissive lightning tiles have staggered pulses.
$animated=[Drawing.Bitmap]::new(64,512)
for($frame=0;$frame -lt 8;$frame++){
 for($y=0;$y -lt 64;$y++){for($x=0;$x -lt 64;$x++){
  $c=$atlas.GetPixel($x,$y);$tile=[int]([Math]::Floor($x/16)+4*[Math]::Floor($y/16))
  $phase=($frame/8.0)*2*[Math]::PI
  $wave=[Math]::Sin($phase+($x%16)*.34+($y%16)*.15+$tile*.5)
  $pulse=if($tile -eq 13){[int](14*$wave)}elseif($tile -in @(8,9,10,11,12,15)){[int](6*$wave)}elseif($tile -in @(0,1,2,3,7)){[int](3*$wave)}else{0}
  $animated.SetPixel($x,$y+64*$frame,[Drawing.Color]::FromArgb([Math]::Clamp($c.R+$pulse,0,255),[Math]::Clamp($c.G+$pulse,0,255),[Math]::Clamp($c.B+$pulse,0,255)))
 }}
}
$animated.Save((Join-Path $root "$base/textures/item/relic_material_atlas.png"),[Drawing.Imaging.ImageFormat]::Png);$animated.Dispose();$atlas.Dispose()
[IO.File]::WriteAllText((Join-Path $root "$base/textures/item/relic_material_atlas.png.mcmeta"),'{"animation":{"frametime":2,"width":64,"height":64,"interpolate":true}}',[Text.UTF8Encoding]::new($false))
function WriteJson($path,$data){[IO.File]::WriteAllText((Join-Path $root $path),($data|ConvertTo-Json -Depth 25 -Compress),[Text.UTF8Encoding]::new($false))}
$models=@{}
foreach($file in Get-ChildItem -LiteralPath $PSScriptRoot -Filter 'three_d_model_*.json'){$batch=Get-Content -LiteralPath $file.FullName -Raw|ConvertFrom-Json -AsHashtable;foreach($id in $batch.Keys){$models[$id]=$batch[$id]}}
foreach($id in $models.Keys){
 $m=$models[$id];$elements=@();$seen=[Collections.Generic.HashSet[string]]::new()
 foreach($box in $m.boxes){
  $key=$box -join ',';if(!$seen.Add($key)){continue}
  $tile=[int]$box[6];$uu=($tile%4)*4;$vv=[Math]::Floor($tile/4)*4
  $uv=@(($uu+.1),($vv+.1),($uu+3.9),($vv+3.9));$faces=[ordered]@{}
  foreach($face in @('down','up','north','south','west','east')){$faces[$face]=@{uv=$uv;texture='#material'}}
  $e=[ordered]@{from=@($box[0],$box[1],$box[2]);to=@($box[3],$box[4],$box[5]);faces=$faces}
  if([int]$box[7] -gt 0){$e.light_emission=[int]$box[7];$e.shade=$false};if($box.Count -gt 8){$e.rotation=@{axis=$box[8];angle=$box[9];origin=@($box[10],$box[11],$box[12]);rescale=$false}}
  $elements+= $e
 }
 $ring=$m.pose -eq 'ring';$orb=$m.pose -eq 'orb';$rightRot=if($ring){@(56,-35,18)}elseif($orb){@(15,-30,0)}else{@(18,-25,10)};$leftRot=if($ring){@(56,35,-18)}elseif($orb){@(15,30,0)}else{@(18,25,-10)}
 $fixedRot=if($ring){@(58,25,0)}elseif($orb){@(15,30,0)}else{@(8,25,0)}
 $model=[ordered]@{ambientocclusion=$false;textures=@{material='everterra_next:item/relic_material_atlas';particle='everterra_next:item/relic_material_atlas'};gui_light='side';elements=$elements;display=@{
    firstperson_righthand=@{rotation=$rightRot;translation=@(0,2.3,1.4);scale=@(.72,.72,.72)}
    firstperson_lefthand=@{rotation=$leftRot;translation=@(0,2.3,1.4);scale=@(.72,.72,.72)}
    thirdperson_righthand=@{rotation=@(20,-45,10);translation=@(0,3,1);scale=@(.62,.62,.62)}
    thirdperson_lefthand=@{rotation=@(20,45,-10);translation=@(0,3,1);scale=@(.62,.62,.62)}
    ground=@{rotation=@(0,0,0);translation=@(0,2.5,0);scale=@(.45,.45,.45)}
    fixed=@{rotation=$fixedRot;translation=@(0,0,0);scale=@(.82,.82,.82)}
    head=@{rotation=@(0,180,0);translation=@(0,11,0);scale=@(.6,.6,.6)}
 }}
 WriteJson "$base/models/item/${id}_3d.json" $model
 WriteJson "$base/items/$id.json" @{model=@{type='minecraft:select';property='minecraft:display_context';cases=@(@{when='gui';model=@{type='minecraft:model';model="everterra_next:item/$id"}});fallback=@{type='minecraft:model';model="everterra_next:item/${id}_3d"}}}
 Write-Output "$id : $($elements.Count) native elements"
}
if(Test-Path (Join-Path $PSScriptRoot 'relic-aura.ps1')){ & (Join-Path $PSScriptRoot 'relic-aura.ps1') }
