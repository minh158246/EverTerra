"""Original moonlight material and six non-musical sound effects for Moonfall."""
from pathlib import Path
import math, struct, zlib, wave, random, subprocess, json, io
root=Path(__file__).resolve().parents[2]
assets=root/"src/main/resources/assets/everterra_next"
n=512; tile=n//4; buf=bytearray(n*n*4)
palette=[(32,37,56),(44,58,83),(50,98,118),(48,56,75),(94,112,140),(114,132,162),(107,88,150),(158,177,199),(164,153,204),(146,191,208),(247,250,255),(214,221,240),(144,121,183),(131,167,191),(128,115,169),(18,24,35)]
for j,base in enumerate(palette):
 for y in range(tile):
  for x in range(tile):
   u=x/tile;v=y/tile
   mott=.88+.06*math.cos(u*21+v*8)+.035*math.cos(u*77-v*38)
   sheen=.04*max(0,math.cos((u-v)*math.pi*8))**7
   light=tuple(max(0,min(255,round(c*mott+255*sheen))) for c in base)
   i=((j//4*tile+y)*n+j%4*tile+x)*4;buf[i:i+4]=bytes((*light,255))
def chunk(tag,body):return struct.pack(">I",len(body))+tag+body+struct.pack(">I",zlib.crc32(tag+body)&0xffffffff)
raw=b"".join(b"\0"+buf[y*n*4:(y+1)*n*4] for y in range(n))
(assets/"textures/effect/artemis98_moonfall_material.png").write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",n,n,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
dest=assets/"sounds/artemis_moonfall"
dest.mkdir(parents=True,exist_ok=True);entries={}; rate=32000
for i,(name,dur) in enumerate([("invoke",1.15),("moonrise",1.85),("volley",.68),("arrow_impact",.38),("judgment",1.50),("aftermath",1.8)]):
 rng=random.Random(9840+i); count=int(dur*rate); a=[];low=0;last=0
 for k in range(count):
  t=k/rate;f=t/dur;nse=rng.uniform(-1,1);h=nse-last;last=nse;low=low*.92+nse*.08
  if i==0:
   v=.22*h*(.2+f)+.09*math.sin(2*math.pi*(82*t+90*t*t))*math.sin(math.pi*f)**2
  elif i==1:
   v=.18*math.sin(2*math.pi*104*t)*math.exp(-t*2.8)+.22*math.sin(2*math.pi*264*t)*math.exp(-t*3.9)+.09*math.sin(2*math.pi*829*t)*math.exp(-t*5)+.09*low*math.sin(math.pi*f)
  elif i==2:
   v=.24*h*math.exp(-t*8)+.19*math.sin(2*math.pi*(430*t-185*t*t))*math.exp(-t*11)
  elif i==3:
   v=.22*h*math.exp(-t*32)+.31*math.sin(2*math.pi*(732*t-142*t*t))*math.exp(-t*17)
  elif i==4:
   v=.30*h*math.exp(-t*15)+.35*math.sin(2*math.pi*(89*t-16*t*t))*math.exp(-t*5)+.16*math.sin(2*math.pi*312*t)*math.exp(-t*8)+.19*low*math.exp(-t*3)
  else:
   v=.23*low*math.sin(math.pi*f)+.06*math.sin(2*math.pi*540*t)*math.exp(-t*3.5)+.04*h*math.exp(-t*4)
  a.append(v*min(1,t/.006)*min(1,(dur-t)/.04))
 peak=max(abs(x) for x in a);pcm=struct.pack("<"+"h"*count,*[round(x/peak*24100) for x in a]);b=io.BytesIO()
 with wave.open(b,"wb") as w:w.setparams((1,2,rate,count,"NONE",""));w.writeframes(pcm)
 out=dest/(name+".ogg")
 subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","wav","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(out)],input=b.getvalue(),check=True)
 entries["artemis_moonfall."+name]={"sounds":[{"name":"everterra_next:artemis_moonfall/"+name,"attenuation_distance":64}]}
(root/"tools/audio/preview98_moonfall_entries.json").write_text(json.dumps(entries,indent=2)+"\n",encoding="utf-8")