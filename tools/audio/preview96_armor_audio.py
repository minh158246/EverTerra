"""Three original short non-musical armor activation effects."""
from pathlib import Path
import subprocess,math,random,json,wave,tempfile
from array import array
R=Path("src/main/resources/assets/everterra_next/sounds/armor")
R.mkdir(parents=True,exist_ok=True)
spec=[("owl_guard",.83,0),("war_momentum",.58,1),("talaria_glide",1.05,2)]
entries={}
for name,duration,mode in spec:
  rng=random.Random(1591+mode*221)
  x=[];low=mid=0
  for j in range(int(duration*32000)):
    t=j/32000;u=t/duration;v=rng.uniform(-1,1);low+=.04*(v-low);mid+=.19*(v-mid)
    e=min(1,t/.024,(duration-t)/.12);tau=2*math.pi
    if mode==0: # bright forged shield chime; single impact, no sequence
      y=.16*(v-mid)*math.exp(-t*11)+math.exp(-t*6.5)*(.31*math.sin(tau*523*t)+.11*math.sin(tau*1377*t))
    elif mode==1: # bronze buckle and resonant low strike
      y=.32*(v-mid)*math.exp(-t*27)+.30*math.sin(tau*(125*t-35*t*t))*math.exp(-t*10)+.13*mid
    else: # rising feather-wind gust and air hiss
      y=(.30*mid+.19*(v-mid)+.75*low)*math.sin(math.pi*u)**1.3+.08*math.sin(tau*(225*t+115*t*t))*math.sin(math.pi*u)
    x.append(y*max(0,e))
  peak=max(abs(q) for q in x);pcm=array("h",(int(q/peak*.68*32767) for q in x))
  with tempfile.TemporaryDirectory() as d:
    wav=Path(d)/"a.wav"
    with wave.open(str(wav),"wb") as f:
      f.setnchannels(1);f.setsampwidth(2);f.setframerate(32000);f.writeframes(pcm.tobytes())
    subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","5",str(R/(name+".ogg"))],check=True)
  entries["armor."+name]={"sounds":[{"name":"everterra_next:armor/"+name,"attenuation_distance":24}]}
Path("tools/audio/preview96_armor_entries.json").write_text(json.dumps(entries,indent=2)+"\n")
