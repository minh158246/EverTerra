"""Original spectral hound material atlas and five nonmusical gameplay cues."""
from pathlib import Path
import math,struct,zlib,random,subprocess,io,wave,json
root=Path(__file__).resolve().parents[2]
asset=root/"src/main/resources/assets/everterra_next"
n=256;tile=n//4;buf=bytearray(n*n*4)
palette=[(60,86,130),(72,107,150),(85,129,168),(95,137,182),
 (111,157,196),(139,182,207),(130,169,208),(161,203,228),
 (176,208,236),(195,229,248),(245,250,255),(209,228,248),
 (127,148,196),(184,166,221),(140,190,226),(50,73,115)]
for j,base in enumerate(palette):
 for y in range(tile):
  for x in range(tile):
   u=x/tile;v=y/tile
   fiber=.82+.08*math.sin(48*u+8*v)+.035*math.sin(88*u-21*v)+.04*math.sin(10*v)
   silver=.09*max(0,math.cos((u*4+v*.7)*math.pi))**5
   c=tuple(max(0,min(255,round(q*fiber+255*silver))) for q in base)
   i=((j//4*tile+y)*n+j%4*tile+x)*4;buf[i:i+4]=bytes((*c,255))
def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
raw=b"".join(b"\0"+buf[y*n*4:(y+1)*n*4] for y in range(n))
out=asset/"textures/entity/artemis_phantom_material.png"
out.parent.mkdir(parents=True,exist_ok=True)
out.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",n,n,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
dir=asset/"sounds/artemis_phantom";dir.mkdir(parents=True,exist_ok=True)
manifest={}
for k,(name,dur) in enumerate([("formation",1.15),("step",.22),("leap",.38),("bite",.36),("dissolve",.86)]):
 rng=random.Random(9876+k);rate=32000;N=int(rate*dur);values=[];smooth=0;fast=0;phase=0
 for i in range(N):
  t=i/rate;f=t/dur;noise=rng.uniform(-1,1)
  smooth=.97*smooth+.03*noise;fast=.75*fast+.25*noise
  if k==0:
   # Breath, a resonant hunting horn-like pressure swell and spectral fur.
   pitch=112+52*f+12*math.sin(t*8);phase+=2*math.pi*pitch/rate
   signal=.23*math.sin(phase)*math.sin(math.pi*f)**1.4+.12*math.sin(phase*2.018)*math.sin(math.pi*f)+.31*fast*math.sin(math.pi*f)+.1*smooth
  elif k==1:signal=(.50*fast+.11*math.sin(2*math.pi*92*t)) * math.exp(-t*23)
  elif k==2:
   phase+=2*math.pi*(460-220*f)/rate
   signal=.19*math.sin(phase)*math.sin(f*math.pi)+.54*fast*math.sin(f*math.pi)*math.exp(-t*1.8)
  elif k==3:signal=.57*(noise-.7*fast)*math.exp(-t*30)+.25*math.sin(2*math.pi*(117*t-38*t*t))*math.exp(-t*11)+.19*fast*math.exp(-t*8)
  else:
   phase+=2*math.pi*(410-280*f)/rate
   signal=(.30*fast+.17*math.sin(phase)+.25*smooth)*math.sin(math.pi*f)*math.exp(-t*2.6)
  values.append(signal*min(1,t/.006)*min(1,(dur-t)/.03))
 peak=max(abs(a) for a in values);pcm=struct.pack("<"+"h"*N,*[int(21500*v/peak) for v in values]);b=io.BytesIO()
 with wave.open(b,"wb") as w:w.setparams((1,2,rate,N,"NONE",""));w.writeframes(pcm)
 sound=dir/(name+".ogg");subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","wav","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(sound)],input=b.getvalue(),check=True)
 manifest["artemis.phantom."+name]={"sounds":[{"name":"everterra_next:artemis_phantom/"+name,"attenuation_distance":32}]}
(root/"tools/ore/preview98_phantom_sound_entries.json").write_text(json.dumps(manifest,indent=2)+"\n",encoding="utf8")
print("PHANTOM HOUND atlas and sound cues generated",out.stat().st_size,len(manifest))