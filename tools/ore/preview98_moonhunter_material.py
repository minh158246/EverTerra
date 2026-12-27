from pathlib import Path
import math,random,zlib,struct,subprocess,wave,io,json
root=Path(__file__).resolve().parents[2]
assets=root/"src/main/resources/assets/everterra_next"
n=2048;tile=n//4;buf=bytearray(n*n*4)
palette=[(16,22,40),(38,51,90),(41,98,112),(42,33,65),(74,90,129),(91,103,145),(75,62,120),(140,167,202),(151,132,209),(138,188,198),(240,246,255),(185,164,236),(94,68,139),(85,161,170),(103,78,152),(9,12,32)]
for j,base in enumerate(palette):
 for y in range(tile):
  for x in range(tile):
   u=x/tile;v=y/tile
   ripple=.81+.13*math.sin(17*u+11*v)+.065*math.sin(51*u-27*v)+.023*math.sin(170*u+33*v)+.016*math.cos(89*v-117*u)
   facet=.06*math.cos(25*abs(u-.5)+9*v);spec=.14*max(0,math.cos((u+v)*math.pi*4))**9
   rgb=tuple(max(0,min(255,round(c*(ripple+facet)+255*spec))) for c in base)
   i=((j//4*tile+y)*n+j%4*tile+x)*4;buf[i:i+4]=bytes((*rgb,255))
def chunk(tag,body):return struct.pack(">I",len(body))+tag+body+struct.pack(">I",zlib.crc32(tag+body)&0xffffffff)
raw=b"".join(b"\0"+buf[y*n*4:(y+1)*n*4] for y in range(n))
(assets/"textures/effect/moonhunter98_material.png").write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",n,n,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b""))
import sys
if "--texture-only" in sys.argv: raise SystemExit(0)
sound=(assets/"sounds.json");data=json.loads(sound.read_text(encoding="utf-8-sig"))
for name,duration,seed in [("draw",.90,9801),("full_draw",.40,9802)]:
 rng=random.Random(seed);rate=32000;count=int(duration*rate);a=[];last=0.
 for i in range(count):
  t=i/rate;z=rng.uniform(-1,1);h=z-last;last=z
  if name=="draw":
   # Taut bow string, breathy increasing pressure, no melody
   val=.15*h*(.2+t)+.11*math.sin(2*math.pi*(94*t+148*t*t))*math.sin(math.pi*t/duration)
  else:
   # short crystalline metallic resonance and transient ping
   val=.12*h*math.exp(-t*30)+.27*math.sin(2*math.pi*(728*t-110*t*t))*math.exp(-t*15)+.16*math.sin(2*math.pi*1217*t)*math.exp(-t*23)
  a.append(val*min(1,t/.006)*min(1,(duration-t)/.035))
 peak=max(abs(v) for v in a);raw=struct.pack("<"+"h"*count,*[round(v/peak*23500) for v in a]);b=io.BytesIO()
 with wave.open(b,"wb") as f:f.setparams((1,2,rate,count,"NONE",""));f.writeframes(raw)
 out=assets/"sounds/moonhunter"/(name+".ogg");subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","wav","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(out)],input=b.getvalue(),check=True)
 data["moonhunter."+name]={"sounds":[{"name":"everterra_next:moonhunter/"+name,"attenuation_distance":24}]}
sound.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")