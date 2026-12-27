"""Original world event audio; no music, external recordings, or samples.
Run from project root. Generate mono 32 kHz OGG plus independent registry fragment.
"""
from pathlib import Path
from array import array
from math import pi,sin,exp,sqrt
import random,json,tempfile,wave,subprocess,sys
SR=32000
TAU=2*pi
OUT=Path("src/main/resources/assets/everterra_next/sounds/world")
OUT.mkdir(parents=True,exist_ok=True)
# file name, duration seconds, family, low resonance, high texture, variation count, peak level
SPEC=[
("wave_break",2.8,"surf",79,2200,3,.62),
("ocean_swell",4.1,"surf",50,920,3,.53),
("whirlpool",4.8,"vortex",47,540,3,.64),
("valley_thunder",3.4,"thunder",67,1150,3,.76),
("valley_storm",4.7,"thunder",43,1800,3,.82),
("arc_discharge",.84,"electric",113,5300,3,.68),
("thunder_absorb_natural",.74,"electric",184,2450,2,.68),
("thunder_absorb_arcane",.94,"electric",147,4850,2,.69),
("thunder_burst",1.56,"thunder",93,3150,2,.78),
("frost_charge",.55,"crystal",820,4600,2,.51),
("frost_ward",1.47,"crystal",345,3800,2,.69),
("sanctuary_exchange",2.4,"crystal",368,2480,2,.62),
("tideward_pearl",1.8,"bubble",190,1400,2,.61),
("longevity_elixir",1.2,"bubble",450,1950,2,.54),
("spirit_spring",4.0,"bubble",220,1800,3,.45),
("elysium_wind",4.4,"wind",125,760,2,.43),
("avalon_mist",4.7,"wind",185,550,2,.41),
("kunlun_thermal",3.8,"bubble",136,950,2,.42),
("olympus_wind",4.5,"wind",94,410,2,.46),
("river_rapids",3.7,"rapids",110,2300,3,.57),
("river_cascade",4.4,"cascade",68,1450,3,.68),
("lake_seiche",2.5,"seiche",125,870,3,.48)]
def synth(duration, family, lo, hi, seed):
    r=random.Random(seed); n=int(duration*SR); vals=[]; low=mid=slow=0.; phase=0.
    impulses=[r.uniform(.05,duration*.82) for _ in range(7)]
    for i in range(n):
        t=i/SR;u=t/duration
        w=r.uniform(-1,1)
        low+=.018*(w-low);mid+=.16*(w-mid);slow+=.0013*(w-slow)
        hiss=mid-low; grit=w-mid
        env=min(1,t/.035,(duration-t)/.13)
        if family=="surf":
            breath=(sin(pi*u)**1.8)*(.63+.37*sin(7*t+seed)**2)
            s=(mid*.85+grit*.12+low*2.7)*breath
            if hi>1000:s+=.13*grit*exp(-((u-.45)/.15)**2)
        elif family=="rapids":
            riffle=.55+.45*sin(TAU*(6.4*t+.35*t*t)+seed)**2
            bubbles=sum(exp(-(t-q)*12) for q in impulses if 0<t-q<.25)
            s=(hiss*.9+mid*.8+low*1.4)*riffle*sin(pi*u)**.5+.13*bubbles*grit
        elif family=="cascade":
            s=(low*4.4+mid*1.9+grit*.18)*(.83+.17*sin(TAU*1.7*t+seed)**2)*min(1,u*5,(1-u)*5)
        elif family=="seiche":
            slosh=exp(-((u-.28)/.18)**2)*.9+exp(-((u-.71)/.24)**2)*.55
            s=(mid*.6+hiss*.75+low*3.4)*slosh
        elif family=="vortex":
            swirl=.5+.5*sin(TAU*(.5*t+.09*t*t)+seed)**2
            s=(low*3.4+mid*.6)*swirl*sin(pi*u)**.7
            s+=.09*sin(TAU*(lo*t+2*sin(t*5)))*sin(pi*u)
        elif family=="thunder":
            punch=exp(-t*15);roll=exp(-t*.85)
            crack=exp(-t*45)+sum(exp(-(t-q)*28) for q in impulses if 0<t-q<.22)*.26
            s=(low*4.8+.25*mid)*roll+grit*crack*.52+sin(TAU*(lo*t-.5*lo*t*t/duration))*.22*punch
        elif family=="electric":
            gate=(sin(TAU*(13+u*45)*t+seed)>.3)
            phase+=TAU*(lo+(hi*.55-lo)*u*u)/SR
            s=(grit*.48+sin(phase)*.16+hiss*.75)*(.2+.8*gate)*sin(pi*u)**.6
            s+=.18*low*exp(-t*4)
        elif family=="crystal":
            s=.12*mid*exp(-t*3)
            for j,q in enumerate(sorted(impulses)[:4]):
                k=t-q
                if k>=0:
                    f=lo*(1+.217*j)
                    s+=exp(-k*(6+3*j))*(.19*sin(TAU*f*k)+.11*sin(TAU*min(hi,f*2.83)*k)+.07*grit)*min(1,k/.005)
        elif family=="bubble":
            s=.48*mid*sin(pi*u)**.6+.35*low
            for j,q in enumerate(impulses):
                k=t-q
                if 0<=k<.36:
                    f=lo*(1+.23*j)
                    s+=.22*exp(-k*18)*sin(TAU*(f*k+(hi-f)*.85*k*k))*min(1,k/.012)
        else:
            s=(low*3.0+hiss*.8+grit*.05)*sin(pi*u)**.8*(.65+.35*sin(1.7*t+seed)**2)
            s+=.035*slow*sin(TAU*lo*t)
        vals.append(s*max(0,env))
    return vals
# Match WorldSounds.RANGES; audible geography is broader than item/UI feedback.
RANGES=[36,40,64,176,192,24,20,20,36,16,24,24,24,18,22,24,22,24,24,28,32,28]
assert len(RANGES)==len(SPEC)
entries={}
for idx,(name,dur,family,lo,hi,count,peak) in enumerate(SPEC):
    paths=[]
    for j in range(count):
        stem=f"{name}_{j+1}"
        if "--only-new" in sys.argv and (OUT/(stem+".ogg")).exists():
            paths.append("everterra_next:world/"+stem)
            continue
        x=synth(dur*(1+.055*j),family,lo*(1+.045*j),hi,1709+idx*211+j*41)
        mx=max(abs(v) for v in x); pcm=array("h",(int(max(-32767,min(32767,v/mx*peak*32767))) for v in x))
        stem=f"{name}_{j+1}"
        with tempfile.TemporaryDirectory() as temp:
            wav=Path(temp)/"tmp.wav"
            with wave.open(str(wav),"wb") as f:
                f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR);f.writeframes(pcm.tobytes())
            subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","5",str(OUT/(stem+".ogg"))],check=True)
        paths.append("everterra_next:world/"+stem)
    entries["world."+name]={"sounds":[{"name":path,"attenuation_distance":RANGES[idx]} for path in paths]}
Path("tools/audio/preview92_world_entries.json").write_text(json.dumps(entries,indent=2)+"\n")
print(f"{len(entries)} events, {sum(len(v['sounds']) for v in entries.values())} files")
