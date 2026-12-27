"""Original luminous Lunar Pursuit material atlas and five non-musical cues."""
from pathlib import Path
import math,struct,zlib,random,subprocess,io,wave,json
root=Path(__file__).resolve().parents[2]
asset=root/"src/main/resources/assets/everterra_next"
n=1024;tile=n//4;buf=bytearray(n*n*4)
palette=[(28,45,77),(35,67,119),(55,105,148),(72,108,162),
 (83,140,202),(115,164,221),(133,187,224),(154,199,236),
 (176,218,243),(192,228,248),(252,254,255),(209,234,255),
 (130,153,210),(178,169,228),(140,204,242),(38,60,108)]
for j,base in enumerate(palette):
 for y in range(tile):
  for x in range(tile):
   u=x/tile;v=y/tile
   # Fine pearl filament, overlapping crystalline facets and a long soft specular reflection.
   facet=.83+.07*math.sin(17*u+8*v)+.055*math.sin(40*u-34*v)+.025*math.sin(114*u+16*v)
   sheen=.15*max(0,math.cos((u*2.4+v*.72)*math.pi))**9
   fleck=.033*max(0,math.sin(221*u+31*v)*math.cos(133*v-21*u))**5
   if j==10:facet=.96+.024*math.sin(23*u+18*v)+.012*math.sin(98*u-70*v);sheen=.03*max(0,math.cos((u*2.4+v*.72)*math.pi))**9
   c=tuple(max(0,min(255,round(q*facet+255*(sheen+fleck)))) for q in base)
   i=((j//4*tile+y)*n+j%4*tile+x)*4;buf[i:i+4]=bytes((*c,255))
def chunk(tag,data):return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
raw=b"".join(b"\0"+buf[y*n*4:(y+1)*n*4] for y in range(n))
out=asset/"textures/entity/artemis_lunar_material.png";out.parent.mkdir(parents=True,exist_ok=True)
out.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",n,n,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
folder=asset/"sounds/artemis_pursuit";folder.mkdir(parents=True,exist_ok=True)
manifest={}
for k,(name,dur) in enumerate([("seal",.92),("release",.44),("curve",.34),("impact",.52),("fade",.47)]):
 rng=random.Random(19987+k);rate=32000;N=int(rate*dur);values=[];lo=0;hi=0;phase=0
 for i in range(N):
  t=i/rate;f=t/dur;noise=rng.uniform(-1,1);lo=.98*lo+.02*noise;hi=.70*hi+.30*noise
  if k==0:
   phase+=2*math.pi*(150+520*f*f)/rate
   signal=(.25*math.sin(phase)+.10*math.sin(phase*2.37)+.13*hi)*math.sin(math.pi*f)**1.4
  elif k==1:
   phase+=2*math.pi*(970-700*f*f)/rate
   signal=.43*hi*math.exp(-t*9)+.19*math.sin(phase)*math.exp(-t*11)+.13*(noise-hi)*math.exp(-t*44)
  elif k==2:
   phase+=2*math.pi*(450+680*f)/rate
   signal=.35*hi*math.sin(math.pi*f)+.13*math.sin(phase)*math.sin(math.pi*f)
  elif k==3:
   phase+=2*math.pi*(210-125*f)/rate
   signal=.55*(noise-.7*hi)*math.exp(-t*32)+.27*math.sin(phase)*math.exp(-t*11)+.15*math.sin(2*math.pi*(1800*t-1300*t*t))*math.exp(-t*17)
  else:
   phase+=2*math.pi*(920-500*f)/rate
   signal=(.19*math.sin(phase)+.30*hi+.11*lo)*math.sin(math.pi*f)*math.exp(-t*4)
  values.append(signal*min(1,t/.005)*min(1,(dur-t)/.03))
 peak=max(abs(a) for a in values);pcm=struct.pack("<"+"h"*N,*[int(21000*v/peak) for v in values]);b=io.BytesIO()
 with wave.open(b,"wb") as w:w.setparams((1,2,rate,N,"NONE",""));w.writeframes(pcm)
 subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","wav","-i","pipe:0","-c:a","libvorbis","-q:a","6",str(folder/(name+".ogg"))],input=b.getvalue(),check=True)
 manifest["artemis.pursuit."+name]={"sounds":[{"name":"everterra_next:artemis_pursuit/"+name,"attenuation_distance":36}]}
(root/"tools/ore/preview99_pursuit_sound_entries.json").write_text(json.dumps(manifest,indent=2)+"\n",encoding="utf8")
print("LUNAR PURSUIT 1024px material + original cues",out.stat().st_size,len(manifest))
