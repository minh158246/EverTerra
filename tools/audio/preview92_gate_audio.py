"""Original non-musical spatial gate sound effects, synthesized from noise,
transient resonances and continuous sweeps; no recordings or musical material.
Run from EverTerra root using Python 3 and FFmpeg."""
from array import array
from math import sin, pi, exp, sqrt
from pathlib import Path
import json, random, tempfile, subprocess, wave
SR=32000
TAU=2*pi
OUT=Path("src/main/resources/assets/everterra_next/sounds/apeiron_gate")
OUT.mkdir(parents=True,exist_ok=True)
# duration, bass start/end, edge start/end, grit, flutter, seed, distinctive phase
MODES={
 "near_open":(.78,75,150,420,2280,.43,9,946,"open"),
 "realm_open":(1.18,51,103,250,1780,.65,5,947,"open"),
 "nether_open":(1.24,41,77,185,1530,.94,17,948,"open"),
 "end_open":(1.16,64,115,770,2970,.28,7,949,"open"),
 "world_open":(1.04,82,162,490,2240,.51,12,950,"open"),
 "near_warp":(.42,151,55,3300,320,.72,15,951,"warp"),
 "realm_warp":(.82,76,29,2350,115,.86,8,952,"warp"),
 "near_arrival":(.75,90,44,1760,280,.45,10,953,"arrival"),
 "realm_arrival":(1.03,68,36,1250,225,.54,7,954,"arrival"),
 "nether_arrival":(1.10,52,26,1040,165,.91,18,955,"arrival"),
 "end_arrival":(1.12,74,41,2860,730,.23,6,956,"arrival"),
 "world_arrival":(.94,90,51,2160,410,.37,11,957,"arrival"),
 "close":(.71,87,31,1490,180,.49,10,958,"close"),
}
def clamp(v): return max(0,min(1,v))
def sweep(t,d,a,b,p=0):
    f=min(t,d)
    return sin(TAU*(a*f+(b-a)*f*f/(2*d)+b*max(0,t-d))+p)
def click(t,f):
    if t<0 or t>.18:return 0
    return exp(-t*31)*(sin(TAU*f*t)*.55+sin(TAU*f*1.713*t)*.25+sin(TAU*f*2.49*t)*.14)
def synth(name,row):
    dur,b0,b1,f0,f1,grit,flutter,seed,kind=row
    rng=random.Random(seed); low=mid=0; cues=[]
    for i in range(int(dur*SR)):
        t=i/SR; x=t/dur; white=rng.uniform(-1,1)
        low+=.028*(white-low);mid+=.19*(white-mid)
        band=mid-low; high=white-mid
        taper=clamp(t/.018)*clamp((dur-t)/.12)
        wob=.76+.24*sin(TAU*flutter*t+sin(t*23)*2)
        bass=sweep(t,dur,b0,b1,.3)
        edge=sweep(t,dur,f0,f1,1.3)+.42*sweep(t,dur,f0*1.62,f1*.79,2.1)
        if kind=="open":
            pressure=(.16+.84*clamp(x/.68)**1.8)*clamp((1-x)/.15)
            wave=(bass*.30+edge*.093*wob+band*.56*grit+high*.078*grit)*pressure
            # Initial fracture and two staggered tearing edges, then a seal snap.
            wave+=.20*click(t-.035,1730)+.15*click(t-dur*.34,1150)+.26*click(t-dur*.56,2200)
            if name=="nether_open":wave+=(band*.42+high*.075)*pressure*(.5+.5*sin(t*147)**4)
            if name=="end_open":wave+=sweep(t,dur,980,3380,1)*.12*pressure
        elif kind=="warp":
            impulse=exp(-x*5.7)
            wave=(bass*.5+edge*.15+band*.82*grit+high*.14*grit)*impulse
            wave+=.34*click(t-.009,2800)
            wave+=.20*sweep(t,.2,48,20)*exp(-t*13)
        elif kind=="arrival":
            impulse=exp(-x*4.9)
            contour=exp(-x*2.25)*wob
            wave=bass*.37*impulse+edge*.09*contour+(band*.59+high*.095)*grit*impulse
            wave+=.28*click(t-.018,1540)+.18*click(t-dur*.24,1020)+.085*click(t-dur*.43,2490)
            if name=="end_arrival":wave+=.11*sweep(t,dur,2800,1050)*contour
            if name=="nether_arrival":wave+=.20*band*exp(-x*2.6)*(sin(t*71)**2)
        else:
            envelope=sin(pi*x)**1.5
            wave=(bass*.22+edge*.115+band*.5*grit)*envelope*wob
            wave+=.24*click(t-dur*.58,2040)
        cues.append(wave*taper)
    return cues
def render(name,vals):
    peak=max(1e-6,max(abs(v) for v in vals))
    k=.86/peak
    pcm=array("h",(round(32767*v*k/(1+.15*abs(v*k))) for v in vals))
    with tempfile.TemporaryDirectory() as tmp:
        wav=Path(tmp)/"cue.wav"
        with wave.open(str(wav),"wb") as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes(pcm.tobytes())
        dest=OUT/(name+".ogg")
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","4",str(dest)],check=True)
        subprocess.run(["ffmpeg","-v","error","-i",str(dest),"-f","null","-"],check=True)
        return dest.stat().st_size
entries={}
total=0
for name,row in MODES.items():
    total+=render(name,synth(name,row))
    entries["apeiron.gate."+name]={"sounds":[{"name":"everterra_next:apeiron_gate/"+name,"stream":False,"attenuation_distance":38 if "warp" not in name else 48}]}
Path("tools/audio/preview92_gate_entries.json").write_text(json.dumps(entries,indent=2),encoding="utf-8")
print(f"{len(MODES)} original gate SFX decoded successfully, {total} bytes")
