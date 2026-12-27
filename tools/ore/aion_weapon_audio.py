"""Original non-musical temporal weapon sound effects.
All 20 clips are deterministic procedural synthesis (no sampled music,
existing sound assets, melodies, or external dependencies). Minecraft spatial
audio is mono. Run from EverTerra root, needs Python and FFmpeg.
"""
from array import array
from pathlib import Path
from math import sin, cos, pi, exp, sqrt
import json
import random
import subprocess
import tempfile
import wave

SR=32000
TAU=2*pi
ROOT=Path("src/main/resources/assets/everterra_next")
OUT=ROOT/"sounds/aion"
OUT.mkdir(parents=True,exist_ok=True)
names=("decay","lock","paradox","epoch","end_ages","reversal","step","future","recurrence","zero")
# duration, starting/ending sweep frequency, clock clicks, texture seed and depth
casts=[
 (1.28,185,520,[.12,.37,.67,.98],27,.62),
 (1.32,90,780,[.17,.55,.91,1.12],41,.70),
 (.92,420,105,[.11,.32,.55,.73],57,.46),
 (1.12,170,1450,[.09,.31,.49,.63,.75,.85,.94,1.03],63,.42),
 (1.72,61,270,[.18,.63,1.10,1.47],77,.80),
 (1.16,790,145,[.20,.47,.79,1.04],83,.58),
 (.58,950,125,[.08,.34,.46],91,.36),
 (1.48,235,690,[.15,.56,.97,1.25],109,.52),
 (1.12,122,480,[.10,.42,.75,1.03],131,.54),
 (1.84,76,1120,[.13,.71,1.22,1.59],157,.84),
]
# impact tail, low transient, high fracture, echo spacing, seed, strength
impacts=[
 (1.02,94,1760,.16,203,.63),
 (1.25,58,2810,.24,211,.74),
 (.89,112,2140,.11,223,.61),
 (.78,145,3250,.085,239,.52),
 (1.78,38,940,.29,251,.89),
 (1.03,145,2690,.19,263,.56),
 (.68,170,3900,.08,277,.52),
 (1.11,77,1860,.21,283,.73),
 (1.31,84,2120,.25,307,.72),
 (1.95,29,2650,.32,331,.93),
]
def sweep(t,d,f0,f1,phase=0):
    return sin(TAU*(f0*t+(f1-f0)*t*t/(2*max(.01,d)))+phase)
def env(t,d,rise,fall):
    return max(0,min(1,t/max(.001,rise),(d-t)/max(.001,fall)))
def tick(t,sharp=1,shift=0):
    if t<0 or t>.17:return 0.
    return exp(-t*(24+28*sharp))*(sin(TAU*(980+shift)*t)*.42 + sin(TAU*(1677+shift*.63)*t)*.31 + sin(TAU*(2539+shift*1.21)*t)*.13)
def cast(mode):
    duration,f0,f1,clicks,seed,depth=casts[mode]
    rng=random.Random(seed)
    low=band=0.
    vals=[]
    for i in range(int(duration*SR)):
        t=i/SR; progress=t/duration
        white=rng.uniform(-1,1);low+=.055*(white-low);band+=.27*(white-band)
        grit=band-low
        rise=env(t,duration,.08,.12)
        flutter=.80+.20*sin(TAU*(3+mode*.47)*t+sin(t*9+mode))
        pressure=progress**1.4 if mode!=5 else (1-progress)**.64
        if mode==9: pressure*=max(0,min(1,(duration-t)/.24)) # sudden near silence before absolute freeze
        fundamental=sweep(t,duration,f0,f1,0)
        other=sweep(t,duration,f0*1.719,f1*1.337+.1,1.7)
        ring=(fundamental*.22+other*.10)*rise*pressure*flutter
        wind=grit*rise*(.17+.18*progress)*depth
        bass=sweep(t,duration,31+mode*3,84+mode*2,.4)*.13*rise*depth*pressure
        click=sum(tick(t-u,.8+mode*.12,mode*103+j*55)*(.34+.08*(j%2)) for j,u in enumerate(clicks))
        if mode==0: wind+=grit*.18*progress*rise*(.5+.5*sin(i*.093)**4)
        if mode==1: ring*=1+.3*sin(t*43)**2
        if mode==2: ring+=sweep(t,duration,680,140,2.3)*.17*rise*sin(progress*pi*3)**2
        if mode==3: wind+=grit*.20*progress*rise
        if mode==4: bass+=sweep(t,duration,44,72)*.16*rise
        if mode==5: ring+=sweep(t,duration,1080,350,2.0)*.12*rise*sin(progress*pi)
        if mode==6: ring+=sweep(t,duration,190,2850)*.16*rise*sin(progress*pi)
        if mode==7: ring+=sin(TAU*377*t+sin(progress*14)*2.5)*.10*rise*pressure
        if mode==8: click+=sum(tick(t-u-.06,.5,mode*41)*.12 for u in clicks)
        if mode==9: bass+=sweep(t,duration,24,43)*.19*rise*pressure
        vals.append((ring+wind+bass+click)*env(t,duration,.012,.035))
    return vals
def impact(mode):
    duration,base,high,echo,seed,strength=impacts[mode]
    rng=random.Random(seed);low=mid=0.;vals=[]
    for i in range(int(duration*SR)):
        t=i/SR
        white=rng.uniform(-1,1);low+=.040*(white-low);mid+=.38*(white-mid);grit=mid-low
        start=min(1,t/.007);fade=env(t,duration,.007,.09)
        hit=sweep(t,.36,base,base*.42)*exp(-t*(8 if mode in (4,9) else 11))*strength*.71
        # Inharmonic metal/glass transient, not a chord or melodic phrase.
        glass=(sweep(t,.3,high,high*.47)*.18 + sweep(t,.26,high*1.331,high*.79)*.095)*exp(-t*(17+mode*.5))
        noise=(low*.58+grit*.45)*exp(-t*(9 if mode in (4,9) else 13))*strength
        fx=glass+noise
        repeats=3 if mode in (2,8,9) else 2
        for j in range(1,repeats+1):
            u=t-j*echo
            if u>=0:
                fx+=(tick(u,.35,mode*93+j*109)*.25 + sweep(u,.4,base*1.3,base*.56)*exp(-u*18)*.10)*(.65**j)
        if mode==0: fx+=grit*exp(-t*7)*.20*(.6+.4*sin(i*.11)**2)
        if mode==1: fx+=grit*exp(-t*9)*.32 
        if mode==2: fx+=sweep(t,.4,1420,240)*exp(-t*10)*.17
        if mode==3: fx+=sweep(t,.53,2100,230)*exp(-t*8)*.18
        if mode==4: hit+=sweep(t,.7,33,19)*exp(-t*4.3)*.29;fx+=grit*exp(-t*3.9)*.24
        if mode==5: fx+=sweep(t,.41,98,2100)*exp(-t*10)*.14
        if mode==6: fx+=sweep(t,.16,2400,270)*exp(-t*19)*.28
        if mode==7: fx+=sweep(t,.38,2200,118)*exp(-t*8.0)*.22
        if mode==8: fx+=sum(tick(t-k*.12,.60,180)*.16*(.78**k) for k in range(4))
        if mode==9: hit+=sweep(t,.75,26,18)*exp(-t*3.5)*.36;fx+=grit*exp(-t*4.5)*.27
        vals.append((hit+fx)*start*fade)
    return vals
def write_clip(name,vals):
    # Soft saturate with a deterministic peak guard; no compressor pumping.
    peak=max(1e-6,max(abs(v) for v in vals))
    k=.82/peak
    data=array("h",(round(32767*v*k/(1+.14*abs(v*k))) for v in vals))
    if data.itemsize!=2: raise ValueError("unexpected PCM size")
    with tempfile.TemporaryDirectory() as tmp:
        wav=Path(tmp)/"cue.wav"
        with wave.open(str(wav),"wb") as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes(data.tobytes())
        dest=OUT/(name+".ogg")
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","4",str(dest)],check=True)
        subprocess.run(["ffmpeg","-v","error","-i",str(dest),"-f","null","-"],check=True)
        return dest.stat().st_size
entries={}
total=0
for mode,name in enumerate(names):
    for suffix,fn in (("cast",cast),("impact",impact)):
        key="aion."+name+"."+suffix
        file=name+"_"+suffix
        total+=write_clip(file,fn(mode))
        entries[key]={"sounds":[{"name":"everterra_next:aion/"+file,"stream":False,"attenuation_distance":56 if mode in (4,9) else 36}]}
Path("tools/weapon/aion/aion_sound_entries.json").write_text(json.dumps(entries,indent=2),encoding="utf-8")
print("20 original OGG cues decoded successfully, bytes:",total)
