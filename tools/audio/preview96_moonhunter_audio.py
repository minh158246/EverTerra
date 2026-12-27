"""Three original nonmusical bow/hunt cues, synthesized from noise/transients."""
import math,random,wave,struct,subprocess,json,io,hashlib
from pathlib import Path
root=Path(__file__).resolve().parents[2]
dest=root/"src/main/resources/assets/everterra_next/sounds/moonhunter"
dest.mkdir(exist_ok=True)
entries={};rate=32000
for i,(name,dur) in enumerate([("loose",.40),("mark",.63),("pursuit",1.03)]):
 rng=random.Random(960+i);n=int(rate*dur);samples=[];last=0
 for k in range(n):
  t=k/rate;noise=rng.uniform(-1,1);high=noise-last;last=noise
  if i==0:v=.35*high*math.exp(-t*18)+.45*math.sin(2*math.pi*(190*t+100*t*t))*math.exp(-t*26)+.12*noise*math.exp(-t*9)
  elif i==1:v=.23*high*math.exp(-t*22)+.30*math.sin(2*math.pi*(630*t-190*t*t))*math.exp(-t*8)+.16*math.sin(2*math.pi*(1100*t-290*t*t))*math.exp(-t*12)
  else:v=.32*high*math.exp(-t*10)+.29*math.sin(2*math.pi*(125*t+270*t*t))*math.exp(-t*5)+.17*math.sin(2*math.pi*(1050*t-320*t*t))*math.exp(-t*7)
  env=min(1,t/.003)*min(1,(dur-t)/.03);samples.append(v*env)
 peak=max(abs(x) for x in samples);data=struct.pack("<"+"h"*n,*[round(x/peak*27000) for x in samples])
 b=io.BytesIO()
 with wave.open(b,"wb") as w:w.setparams((1,2,rate,n,"NONE",""));w.writeframes(data)
 out=dest/(name+".ogg")
 subprocess.run(["ffmpeg","-y","-hide_banner","-loglevel","error","-f","wav","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(out)],input=b.getvalue(),check=True)
 entries["moonhunter."+name]={"sounds":[{"name":"everterra_next:moonhunter/"+name,"attenuation_distance":24}]}
 print(name,out.stat().st_size,hashlib.sha256(out.read_bytes()).hexdigest()[:12])
(root/"tools/audio/preview96_moonhunter_entries.json").write_text(json.dumps(entries,indent=2),encoding="utf-8")
