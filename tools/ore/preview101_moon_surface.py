"""Bake Artemis R from actual public-domain NASA SVS lunar imagery and topography.

Inputs: 2019 LROC 4K map and LOLA 16-pixels/degree DEM, downloaded separately.
This creates game-ready grayscale 4K and filtered 1K PNGs, no runtime DEM.
Source citation: NASA Scientific Visualization Studio, CGI Moon Kit (SVS 4720),
Ernie Wright (STC), Noah Petro (NASA/GSFC), LROC WAC/LOLA teams.
https://svs.gsfc.nasa.gov/4720 ; https://science.nasa.gov/svs/svs-faq/
No NASA logo/endorsement.
"""
from pathlib import Path
from array import array
from math import cos, pi
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
SRC = Path(sys.argv[1]) if len(sys.argv)>1 else ROOT/'build/preview101-r'
DST = ROOT/'src/main/resources/assets/everterra_next/textures/effect'
W,H=4096,2048
def decode(path,pix,scale=None):
    cmd=['ffmpeg','-v','error','-i',str(path)]
    if scale: cmd+=['-vf',scale]
    return subprocess.check_output(cmd+['-frames:v','1','-f','rawvideo','-pix_fmt',pix,'-'])

# Use full source luminance and true terrain normals (half-metre elevation units).
# Neither is synthetic noise nor an upsampled lower-resolution pattern.
albedo=decode(SRC/'lroc_color_poles_4k.tif','gray')
assert len(albedo)==W*H
elevation=array('H'); elevation.frombytes(decode(SRC/'ldem_16_uint.tif','gray16le',f'scale={W}:{H}:flags=area'))
if sys.byteorder!='little': elevation.byteswap()
assert len(elevation)==W*H
out=bytearray(W*H)
# Moon circumference ~10916 km: samples approx 2.665 km.
spacing=2*pi*1737400/W
for y in range(H):
    yy=y*W; up=max(y-1,0)*W; down=min(y+1,H-1)*W
    latitude=(0.5-y/(H-1))*pi
    sx=spacing*max(0.15,cos(latitude))
    for x in range(W):
        i=yy+x;l=yy+(x-1)%W;r=yy+(x+1)%W
        g=albedo[i]
        # Shadow highlights from actual topographic slopes; baked into luminance
        # at a gentle fixed lighting accent; the 3D renderer provides globe light.
        dx=(elevation[r]-elevation[l])*0.25/sx
        dy=(elevation[down+x]-elevation[up+x])*0.25/spacing
        relief=max(-0.22,min(0.22,(0.55*dx+0.80*dy)*1.60))
        # Crater edge/mare contrast retained without harsh pixel noise or flattening.
        detail=(g-(albedo[l]+albedo[r]+albedo[up+x]+albedo[down+x])*0.25)*0.32
        value=(0.11+0.94*(g/255)**0.85+relief)*255+detail
        out[i]=max(0,min(255,round(value)))
def save(path):
    subprocess.run(['ffmpeg','-v','error','-y','-f','rawvideo','-pixel_format','gray',
                    '-video_size',f'{W}x{H}','-i','-','-frames:v','1','-compression_level','9',
                    '-pred','mixed',str(path)],input=out,check=True)
full=DST/'artemis99_moon_surface.png'
save(full)
low=DST/'artemis101_moon_surface_low.png'
subprocess.run(['ffmpeg','-v','error','-y','-i',str(full),'-vf','scale=1024:512:flags=area',
                '-frames:v','1','-compression_level','9','-pred','mixed',str(low)],check=True)
for path in (full,low):
    path.with_name(path.name+'.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}\n',encoding='utf-8')
print(f"Real lunar map: {W} x {H}, gray, {full.stat().st_size:,} bytes; LOW variant 1024x512, {low.stat().st_size:,} bytes")

