$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path;Set-Location -LiteralPath $root
$base='src/main/resources/assets/everterra_next'
Add-Type -AssemblyName System.Drawing
function WriteJson($p,$data){[IO.File]::WriteAllText((Join-Path $root $p),($data|ConvertTo-Json -Depth 30 -Compress),[Text.UTF8Encoding]::new($false))}
function Put($b,$x,$y,$frame,$hex){$xx=[int][Math]::Round($x);$yy=[int][Math]::Round($y);if($xx -ge 0 -and $xx -lt 64 -and $yy -ge 0 -and $yy -lt 64){$b.SetPixel($xx,$yy+64*$frame,[Drawing.ColorTranslator]::FromHtml($hex))}}
function Spark($b,$x,$y,$frame,$core,$edge){Put $b ($x-1) $y $frame $edge;Put $b ($x+1) $y $frame $edge;Put $b $x ($y-1) $frame $edge;Put $b $x ($y+1) $frame $edge;Put $b $x $y $frame $core}
for($f=0;$f -lt 3;$f++){
 $kind=@('jade','storm','frost')[$f];$b=[Drawing.Bitmap]::new(64,1024)
 for($frame=0;$frame -lt 16;$frame++){
   $phase=$frame/16.0*2*[Math]::PI
   if($kind -eq 'storm'){
    for($j=0;$j -lt 4;$j++){
      $a=$phase+$j*2*[Math]::PI/4
      # jagged 4-segment arc following moving sections of the virtual sphere
      for($k=0;$k -lt 12;$k++){
        $t=$k/11.0;$theta=$a+$t*.72;$r=26+3*[Math]::Sin($t*9.42+$j*2)
        $x=32+$r*[Math]::Cos($theta);$y=32+$r*[Math]::Sin($theta)
        Put $b $x $y $frame $(if($k%4 -eq 0){'#EFFDFF'}else{'#98C3FC'})
        if($k%3 -eq 0){Put $b ($x+1) $y $frame '#826BDD'}
      }
      $theta=$a+.73;Spark $b (32+28*[Math]::Cos($theta)) (32+28*[Math]::Sin($theta)) $frame '#F7FFFF' '#ADBFFC'
    }
   }elseif($kind -eq 'frost'){
    for($j=0;$j -lt 5;$j++){$a=-$phase*.92+$j*2*[Math]::PI/5;$r=25+2*[Math]::Sin($phase*2+$j)
      $x=32+$r*[Math]::Cos($a);$y=32+$r*[Math]::Sin($a);Spark $b $x $y $frame '#E8FFFF' '#89C8E7';Put $b ($x+2) ($y+2) $frame '#A9ECED';Put $b ($x-2) ($y-2) $frame '#A9ECED'
    }
   }else{
    for($j=0;$j -lt 4;$j++){$a=$phase+$j*2*[Math]::PI/4;$r=25+2*[Math]::Cos($phase+$j);$x=32+$r*[Math]::Cos($a);$y=32+$r*[Math]::Sin($a);Spark $b $x $y $frame '#E5FAD0' '#82C49D';Put $b (32+$r*[Math]::Cos($a-.21)) (32+$r*[Math]::Sin($a-.21)) $frame '#B8DB91'}
   }
 }
 $filename="$base/textures/item/relic_aura_$kind.png";$b.Save((Join-Path $root $filename),[Drawing.Imaging.ImageFormat]::Png);$b.Dispose();WriteJson "$filename.mcmeta" @{animation=@{frametime=2;width=64;height=64;interpolate=$false}}
}
$groups=@{jade=@('jade_pendant','jade_ring','jade_bracelet','jade_bowl','jade_seal');storm=@('thunder_decree','thunder_pendant','stormshard');frost=@('frostcore_ring')}
foreach($kind in $groups.Keys){foreach($id in $groups[$kind]){
 $p="$base/models/item/${id}_3d.json";$j=Get-Content -LiteralPath $p -Raw|ConvertFrom-Json -AsHashtable
 $j.textures.aura="everterra_next:item/relic_aura_$kind"
 $keep=@();foreach($e in $j.elements){$isAura=$false;foreach($v in $e.faces.Values){if($v.texture -eq '#aura'){$isAura=$true;break}};if(!$isAura){$keep+=$e}}
 $face=@{uv=@(0,0,16,16);texture='#aura'}
 $planes=@(
 @{from=@(-1,-1,8);to=@(17,17,8);shade=$false;light_emission=15;faces=@{north=$face;south=$face}},
 @{from=@(8,-1,-1);to=@(8,17,17);shade=$false;light_emission=15;faces=@{west=$face;east=$face}}
 )
 if($kind -eq 'storm' -or $kind -eq 'frost'){$planes+=@{from=@(-1,8,-1);to=@(17,8,17);shade=$false;light_emission=15;faces=@{up=$face;down=$face}}}
 $j.elements=@($keep)+@($planes);WriteJson $p $j
 Write-Output "$id : $kind animated aura ($($planes.Count) intersecting 3D planes)"
}}
