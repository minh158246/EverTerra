"""Original non-musical Artemis Crescent Hunt SFX: string strain, release, silver split and impact."""
from pathlib import Path
import json,math,random,io,wave,struct,subprocess
root=Path(__file__).resolve().parents[2]
dest=root/"src/main/resources/assets/everterra_next/sounds/artemis_crescent"
dest.mkdir(parents=True,exist_ok=True)
entries={}
rate=32000
for index,(name,duration) in enumerate([("draw",.45),("release",.28),("split",.32),("impact",.38),("flight",.30)]):
    n=int(duration*rate);rng=random.Random(98100+index);samples=[];last=0
    for i in range(n):
        t=i/rate;z=rng.uniform(-1,1);h=z-last;last=z
        if index==0:
            value=.12*h*math.sin(math.pi*t/duration)+.17*math.sin(2*math.pi*(142*t+116*t*t))*math.sin(math.pi*t/duration)
        elif index==1:
            value=.32*h*math.exp(-t*23)+.26*math.sin(2*math.pi*(410*t-420*t*t))*math.exp(-t*18)+.13*z*math.exp(-t*11)
        elif index==2:
            value=.23*h*math.exp(-t*17)+.22*math.sin(2*math.pi*(845*t-318*t*t))*math.exp(-t*11)+.13*math.sin(2*math.pi*1341*t)*math.exp(-t*24)
        elif index==3:
            value=.26*h*math.exp(-t*20)+.30*math.sin(2*math.pi*(235*t-95*t*t))*math.exp(-t*20)+.18*math.sin(2*math.pi*(760*t-180*t*t))*math.exp(-t*13)
        else:
            value=.12*h*math.sin(math.pi*t/duration)+.19*math.sin(2*math.pi*(1120*t-650*t*t))*math.exp(-t*12)+.06*z*math.sin(math.pi*t/duration)
        value*=min(1,t/.003)*min(1,(duration-t)/.025)
        samples.append(value)
    peak=max(abs(a) for a in samples);raw=struct.pack("<"+"h"*n,*[round(x/peak*23800) for x in samples])
    f=io.BytesIO()
    with wave.open(f,"wb") as w:w.setparams((1,2,rate,n,"NONE",""));w.writeframes(raw)
    out=dest/(name+".ogg")
    subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","wav","-i","pipe:0","-c:a","libvorbis","-q:a","5",str(out)],input=f.getvalue(),check=True)
    entries["artemis.crescent."+name]={"sounds":[{"name":"everterra_next:artemis_crescent/"+name,"attenuation_distance":48}]}
(root/"tools/audio/preview98_artemis_crescent_entries.json").write_text(json.dumps(entries,indent=2)+"\n",encoding="utf-8")
print("Crescent Hunt SFX:",", ".join(entries))