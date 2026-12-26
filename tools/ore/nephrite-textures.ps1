param()
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root=(Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$block=Join-Path $root 'src/main/resources/assets/everterra_next/textures/block'
$item=Join-Path $root 'src/main/resources/assets/everterra_next/textures/item'
$launch=Get-Content -Raw -LiteralPath (Join-Path $root 'build/alpha-client-launch.json')|ConvertFrom-Json
$clientJar=$launch.classpath.Split(';')|Where-Object {$_ -match 'minecraft-clientOnly.*\.jar$'}
$zip=[IO.Compression.ZipFile]::OpenRead($clientJar)
function Base($name){
    $entry=$zip.GetEntry("assets/minecraft/textures/block/$name.png")
    if($null -eq $entry){throw "Missing base $name"}
    $stream=$entry.Open();$bmp=[Drawing.Bitmap]::new($stream);$copy=[Drawing.Bitmap]::new($bmp);$bmp.Dispose();$stream.Dispose();return $copy
}
$stone=Base 'stone'
$deep=Base 'deepslate'
$zip.Dispose()
function Color($r,$g,$b){[Drawing.Color]::FromArgb(255,[Math]::Clamp([int]$r,0,255),[Math]::Clamp([int]$g,0,255),[Math]::Clamp([int]$b,0,255))}
$mask1=@(
'................'
'.......sJJss....'
'......sJHHJs....'
'..s..sJHWWJs....'
'.sJJsJJWWHJss...'
'..sJHHHWJJJJs...'
'...sJJHJJ..sJs..'
'....sJHJs.......'
'.....sJJss......'
'.....sJWJJs.....'
'.....sJWHJs.....'
'....sJHJs.......'
'..sJHJJs...sJs..'
'.sJJJs.....sJJs.'
'..ss........s...'
'................'
)
$mask2=@(
'................'
'...sJs..........'
'..sJHJs.........'
'..JHWJs....s....'
'..sJWJJss.sJJs..'
'...sJHWJJJHWHJs.'
'....sJJHWWHJJJs.'
'.....ssJWWJJs...'
'.......sJHJs....'
'........sJJJs...'
'.........sHJs...'
'............s...'
'..sJJs..........'
'.sJHJs..........'
'..sJs...........'
'................'
)
$icon=@(
'................'
'................'
'......dd........'
'.....dWHd.......'
'....dWHLJd......'
'...dHHWJJJd.....'
'..dHLLLJJHJd....'
'..dHLWJJJHJd....'
'..dLJJJJJJMd....'
'..dLJJJHMMMd....'
'...dJJMMMMSd....'
'...dJMMSSSd.....'
'....dSSSSd......'
'.....dddd.......'
'................'
'................'
)
function MakeOre($name,$matrix,$mask,$seed){
    $rng=[Random]::new($seed);$bmp=[Drawing.Bitmap]::new(16,16)
    for($y=0;$y -lt 16;$y++){for($x=0;$x -lt 16;$x++){
        $base=$matrix.GetPixel($x,$y);$v=$mask[$y][$x];$n=$rng.Next(-8,9)
        $c=$base
        switch($v){
            's' {$c=Color ($base.R*.60+99*.40+$n*.4) ($base.G*.60+124*.40+$n*.4) ($base.B*.60+107*.40+$n*.4)}
            'J' {$c=Color (137+$n) (170+$n) (145+$n)}
            'H' {$c=Color (177+$n) (203+$n) (174+$n)}
            'W' {$c=Color (217+$n) (230+$n) (205+$n)}
        }
        $bmp.SetPixel($x,$y,$c)
    }}
    $bmp.Save((Join-Path $block ($name+'.png')),[Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
}
MakeOre 'nephrite_ore' $stone $mask1 637
MakeOre 'nephrite_ore_2' $stone $mask2 638
MakeOre 'deepslate_nephrite_ore' $deep $mask1 639
MakeOre 'deepslate_nephrite_ore_2' $deep $mask2 640
$stone.Dispose();$deep.Dispose()
$bmp=[Drawing.Bitmap]::new(16,16,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$palette=@{'d'=(Color 62 82 70);'H'=(Color 206 225 198);'W'=(Color 228 235 215);'L'=(Color 189 216 182);'J'=(Color 155 188 151);'M'=(Color 120 158 126);'S'=(Color 86 122 96)}
for($y=0;$y -lt 16;$y++){for($x=0;$x -lt 16;$x++){
    $v=[string]$icon[$y][$x];if($palette.ContainsKey($v)){$bmp.SetPixel($x,$y,$palette[$v])}
}}
$bmp.Save((Join-Path $item 'raw_nephrite.png'),[Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
