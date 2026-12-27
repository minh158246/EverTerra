"""Original, deterministic non-musical Mythic weapon sound effects.
Only noise, inharmonic oscillators, chirps and physical-style envelopes.
No samples, external audio, tune, or protected recording. Mono Minecraft audio.
Run from repository root using Python 3 and FFmpeg.
"""
from array import array
from pathlib import Path
from math import sin,cos,pi,exp,sqrt
import hashlib,json,random,subprocess,tempfile,wave,struct

SR=32000
TAU=2*pi
ROOT=Path("src/main/resources/assets/everterra_next")
OUT=ROOT/"sounds/mythic"
OUT.mkdir(parents=True,exist_ok=True)
AION=("decay","lock","paradox","epoch","end_ages","reversal","step","future","recurrence","zero")
APEIRON=("astral_rupture","primordial_disorder","event_horizon","cosmic_unmaking","world_seam","primordial_genesis","chaos_sea","law_dissolution","causality_break","probability_collapse","primordial_convergence","before_existence")
# low sweep endpoints, high resonance, movement rate, growl/noise balance, texture
# Distinct gesture motifs; no intentional pitched note sequences or musical bed.
CHAOS=[
 (68,220,1720,6.0,.66,"star"),
 (140,72,2870,19.0,.90,"glitch"),
 (48,25,690,2.8,.83,"vacuum"),
 (88,39,1330,10.0,1.00,"grind"),
 (115,380,3150,9.0,.92,"tear"),
 (124,260,2300,5.5,.48,"seed"),
 (52,96,580,3.2,.96,"wash"),
 (126,47,1980,13.0,.88,"snap"),
 (102,265,1750,8.0,.68,"echo"),
 (185,48,3200,22.0,.71,"branch"),
 (52,145,1460,4.8,.83,"twins"),
 (32,22,1120,2.4,1.00,"void")]
TIME=[
 (135,280,1580,8,.50,"grind"),(96,55,2560,3,.55,"snap"),
 (170,390,1840,10,.47,"echo"),(220,640,2660,18,.50,"star"),
 (45,30,1100,3,.75,"grind"),(380,109,2260,6,.44,"vacuum"),
 (520,180,3290,15,.40,"tear"),(160,75,2870,5,.58,"tear"),
 (140,320,1750,12,.50,"echo"),(38,21,2580,2,.68,"void")]
CAST_D=(.72,.84,1.0,1.08,1.15,.84,1.0,.82,.88,1.10,1.42,1.72)
IMPACT_D=(.63,.85,1.26,1.15,.91,.83,1.12,.73,.82,.70,1.54,1.85)
AFTER_D=(.66,.73,.95,.93,.85,.77,1.04,.70,.81,.68,1.15,1.62)
LOCK_MODES=(0,1,4,5,8,9,11)
def sat(x):return max(0,min(1,x))
def e(t,d,r=.015,f=.07):return sat(t/r)*sat((d-t)/f)
def chirp(t,d,f0,f1,phase=0):
    # clamp chirp slope after the transient instead of infinite backwards chirp
    u=min(t,d);a=(f0*u+(f1-f0)*u*u/(2*max(.01,d)))+max(0,t-d)*f1
    return sin(TAU*a+phase)
def pulse(t,f,decay,phase=0):
    if t<0:return 0.
    return sin(TAU*f*t+phase)*exp(-t*decay)*sat(t/.003)
def rattle(t,clicks,high,decay=34):
    return sum(pulse(t-v,high*(1+(j%3)*.287),decay+j%3*5)*(.7**(j//2)) for j,v in enumerate(clicks))
def synth(row,phase,duration,seed,temporal=False):
    f0,f1,high,rate,rough,texture=row
    rng=random.Random(seed);lo=mid=fast=0.;vals=[]
    # Each event's randomness is seeded, so rebuilds preserve the actual samples.
    if texture=="glitch": clicks=[duration*((j+.2+rng.random()*.37)/9) for j in range(9)]
    elif texture=="branch":clicks=[duration*((j+.15+rng.random()*.5)/11) for j in range(11)]
    elif texture=="echo":clicks=[0,.075,.19,.35,.56]
    elif texture=="snap":clicks=[duration*.24,duration*.54,duration*.72]
    else:clicks=[duration*.17,duration*.42,duration*.68]
    for i in range(round(duration*SR)):
        t=i/SR;x=t/duration;w=rng.uniform(-1,1)
        lo+=.022*(w-lo);mid+=.11*(w-mid);fast+=.37*(w-fast)
        grit=fast-mid;air=w-fast;dust=mid-lo
        flow=.62+.38*sin(TAU*rate*t+sin(TAU*rate*.31*t)*1.7)
        morph=sin(pi*x)**.75
        bass=chirp(t,duration,f0,f1,.4)
        metallic=chirp(t,duration,high*.74,high*.36,1.7)*.18+chirp(t,duration,high*1.311,high*.85,.7)*.075
        gritmix=(grit*.65+dust*.5+air*.16)*rough
        if phase=="cast":
            pressure=(.20+.80*x**1.65)
            val=(bass*.31+metallic*.55+gritmix*.55)*pressure*flow
            val+=rattle(t,clicks,high*.69)*.12+morph*lo*.32
        elif phase=="release":
            val=(chirp(t,duration*.78,f1*1.5,f0*.64)*.41+gritmix*.65+metallic*.48)*exp(-t*4.4)
            val+=rattle(t,[.015,.06,.145],high*.8,35)*.14
        elif phase=="lock":
            val=(metallic*.85+chirp(t,duration,high*.28,high*.92)*.16+gritmix*.4)*morph
            val+=pulse(t-duration*.51,high*.75,26)*.19
        elif phase=="impact":
            body=chirp(t,.30,f0*.83,max(19,f1*.39))*.61*exp(-t*(4.9 if duration>1.2 else 10))
            val=body+(gritmix*.88+metallic*.7+lo*.56)*exp(-t*(5.5 if duration>1.2 else 12.5))
            val+=rattle(t,[.016,.052,.11],high,44)*.10
        elif phase=="after":
            val=(bass*.19+lo*.43+gritmix*.29+metallic*.15)*exp(-t*2.9)*flow
            val+=rattle(t,[duration*.12,duration*.38,duration*.66],high*.48,25)*.055
        else:raise ValueError(phase)
        # Deliberately distinct sound-design families, more than just pitch swaps.
        if texture=="star":
            val+=rattle(t,clicks,high*1.13,20)*(.13 if phase=="cast" else .09)
            val+=chirp(t,duration,high*.48,high*1.4)*morph*.075
        elif texture=="glitch":
            val*=.48+.52*(sin(TAU*rate*1.3*t)>-.2)
            val+=rattle(t,clicks,high*.87,52)*.19
        elif texture=="vacuum":
            val+=chirp(t,duration,48,22)*.36*(x**2 if phase=="cast" else exp(-t*3.3))
            val+=dust*.22*morph
        elif texture=="grind":
            val+=grit*.31*flow*morph+chirp(t,duration,f0*.61,max(20,f1*.57))*exp(-t*3.6)*.16
        elif texture=="tear":
            val+=(dust*.38+air*.24)*morph+chirp(t,duration,high*1.34,high*.12)*.11*exp(-t*6.8)
        elif texture=="seed":
            val+=sum(pulse(t-v,high*(.48+j*.257),17)*.10 for j,v in enumerate(clicks)) 
            val+=fast*.12*morph
        elif texture=="wash":
            val+=lo*.75*morph+mid*.32*(.5+.5*sin(TAU*rate*.75*t))**4
        elif texture=="snap":
            val+=rattle(t,clicks,high*1.31,48)*.23+grit*.15*exp(-t*12)
        elif texture=="echo":
            val+=sum(pulse(t-v,f0*1.23,17)*(.13*.7**j) for j,v in enumerate(clicks))
            val+=rattle(t,clicks,high*.85,28)*.12
        elif texture=="branch":
            val+=rattle(t,clicks,high*1.22,50)*.18
            val*=.68+.32*(sin(TAU*rate*.5*t+.8)>0)
        elif texture=="twins":
            val+=chirp(t,duration,f1*1.4,f0*.78,1.4)*.23*morph
            val+=chirp(t,duration,high*.72,high*.26)*.09*morph
        elif texture=="void":
            val+=chirp(t,duration,24,18)*.44*(x*x if phase=="cast" else exp(-t*2.7))
            val+=lo*.56*morph+grit*.35*exp(-t*4)
        if temporal:
            # Time gear snap and tick—separate from the rough cosmic textures.
            val+=rattle(t,clicks,high*.92,51)*.09
            if texture=="vacuum":val+=chirp(t,duration,84,high*.82)*morph*.12
        vals.append(val*e(t,duration,.012,.09 if duration>.65 else .045))
    return vals
def encode(name,vals):
    peak=max(1e-9,max(map(abs,vals)))
    # Guard clipping while retaining transient-to-tail contrast.
    gain=.82/peak
    pcm=array("h",(round(32767*max(-.94,min(.94,v*gain/(1+.10*abs(v*gain))))) for v in vals))
    rms=sqrt(sum((v/32768)**2 for v in pcm)/len(pcm))
    with tempfile.TemporaryDirectory() as temp:
        wav=Path(temp)/"mono.wav"
        with wave.open(str(wav),"wb") as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes(pcm.tobytes())
        out=OUT/(name+".ogg")
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","5",str(out)],check=True)
    raw=subprocess.run(["ffmpeg","-v","error","-i",str(out),"-f","s16le","-ac","1","-ar",str(SR),"-"],capture_output=True,check=True).stdout
    decoded=array("h");decoded.frombytes(raw)
    dpeak=max(abs(v) for v in decoded)/32768
    drms=sqrt(sum((v/32768)**2 for v in decoded)/len(decoded))
    if not .05<drms<.6 or not .15<dpeak<.99:raise ValueError((name,drms,dpeak))
    return dict(file=str(out).replace("\\","/"),duration=round(len(decoded)/SR,4),peak=round(dpeak,4),rms=round(drms,4),sha256=hashlib.sha256(out.read_bytes()).hexdigest(),bytes=out.stat().st_size)
entries={};audit={}
def add(event,file,row,phase,duration,seed,distance,temporal=False):
    audit[event]=encode(file,synth(row,phase,duration,seed,temporal))
    entries[event]={"sounds":[{"name":"everterra_next:mythic/"+file,"stream":False,"attenuation_distance":distance}]}
for i,name in enumerate(AION):
    for j,(phase,d) in enumerate((("release",.43+(i%4)*.08),("after",.72+(i%5)*.11))):
        add("aion."+name+"."+phase,"aion_"+name+"_"+phase,TIME[i],phase,d,2000+i*23+j,56 if i in (4,9) else 40,True)
for i,name in enumerate(APEIRON):
    for j,(phase,d) in enumerate((("cast",CAST_D[i]),("release",.52+(i%4)*.09),("impact",IMPACT_D[i]),("after",AFTER_D[i]))):
        add("apeiron."+name+"."+phase,"apeiron_"+name+"_"+phase,CHAOS[i],phase,d,3000+i*31+j,64 if i>=10 else 46)
    if i in LOCK_MODES:add("apeiron."+name+".lock","apeiron_"+name+"_lock",CHAOS[i],"lock",.30+(i%3)*.08,3080+i*71,36)
add("aion.cancel","aion_cancel",TIME[6],"after",.43,4201,28,True)
add("apeiron.cancel","apeiron_cancel",CHAOS[2],"after",.54,4202,32)
add("aion.basic.impact","aion_basic_impact",TIME[7],"impact",.32,4301,24,True)
add("apeiron.basic.cast","apeiron_basic_cast",CHAOS[4],"release",.36,4302,26)
add("apeiron.basic.impact","apeiron_basic_impact",CHAOS[0],"impact",.43,4303,30)
assert len({x["sha256"] for x in audit.values()})==len(audit)
Path("tools/audio/preview92_mythic_entries.json").write_text(json.dumps(entries,indent=2),encoding="utf-8")
Path("tools/audio/preview92_mythic_audit.json").write_text(json.dumps(audit,indent=2),encoding="utf-8")
print("MYTHIC SFX PASS",len(audit),"unique decoded mono original effects,",sum(x["bytes"] for x in audit.values()),"bytes, RMS range",min(x["rms"] for x in audit.values()),max(x["rms"] for x in audit.values()))