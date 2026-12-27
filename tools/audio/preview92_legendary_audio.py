"""Original non-musical SFX for Keraunos, Tidesovereign, Stygian Bident and Skybreaker.
Deterministic procedural synthesis only; no recording, music or external samples.
Run from project root with Python and FFmpeg. Writes mono positional Vorbis and
a standalone manifest; the integrated resource sounds.json is merged centrally.
"""
from array import array
from pathlib import Path
from math import sin, pi, exp, sqrt
import hashlib, json, random, subprocess, tempfile, wave

SR=32000
TAU=2*pi
OUT=Path("src/main/resources/assets/everterra_next/sounds/legendary")
FRAG=Path("tools/audio/preview92_legendary_entries.json")
# name, family, seconds, phase (cast/impact/recede), weight, low/high sweep, seed
DEFS=[
    ("zeus.shot.cast","electric",0.24,0,0.53,1770,3600,1747),
    ("zeus.shot.impact","electric",0.38,1,0.55,124,5400,1814),
    ("zeus.thunderbolt.cast","electric",0.39,0,0.85,260,4100,1881),
    ("zeus.thunderbolt.release","electric",0.44,1,0.83,1150,6500,1948),
    ("zeus.thunderbolt.impact","thunder",1.18,1,0.88,78,4960,2015),
    ("zeus.celestial_storm.cast","thunder",1.38,0,0.94,44,1850,2082),
    ("zeus.celestial_storm.strike","electric",0.32,1,0.85,142,6200,2149),
    ("zeus.celestial_storm.tail","thunder",1.55,2,0.96,52,1370,2216),
    ("zeus.steam","water",0.7,1,0.44,240,5100,2283),
    ("poseidon.aquifer_spear.cast","water",0.27,0,0.5,220,2950,2350),
    ("poseidon.aquifer_spear.impact","water",0.54,1,0.65,128,3750,2417),
    ("poseidon.thalassic_serpent.cast","water",0.75,0,0.71,100,1720,2484),
    ("poseidon.thalassic_serpent.impact","water",0.92,1,0.78,80,2450,2551),
    ("poseidon.ocean_breaker.cast","water",0.78,0,0.95,48,1230,2618),
    ("poseidon.ocean_breaker.impact","wave",1.55,1,0.97,55,2100,2685),
    ("poseidon.ocean_breaker.backwash","wave",0.97,2,0.78,78,3200,2752),
    ("poseidon.leviathans_maw.cast","water",0.84,0,0.92,57,1540,2819),
    ("poseidon.leviathans_maw.impact","wave",1.26,1,0.9,67,2680,2886),
    ("poseidon.earth_shaker.cast","quake",0.32,0,0.68,52,1320,2953),
    ("poseidon.earth_shaker.impact","quake",1.1,1,0.79,57,1710,3020),
    ("poseidon.earth_shaker_wrath.cast","quake",0.46,0,0.83,42,1900,3087),
    ("poseidon.earth_shaker_wrath.impact","quake",1.38,1,0.94,39,2050,3154),
    ("poseidon.earth_shaker_wrath.tail","quake",0.62,2,0.7,35,1220,3221),
    ("poseidon.brine_pulse.cast","water",0.24,0,0.42,320,4460,3288),
    ("poseidon.brine_pulse.impact","water",0.5,1,0.49,210,4290,3355),
    ("poseidon.current_pulse.cast","water",0.29,0,0.57,161,2860,3422),
    ("poseidon.current_pulse.impact","water",0.56,1,0.65,112,2800,3489),
    ("poseidon.tidal_grasp.cast","water",1.3,0,0.73,62,2250,3556),
    ("poseidon.tidal_grasp.release","water",0.65,1,0.83,105,3490,3623),
    ("poseidon.tidal_grasp.return","water",0.8,2,0.7,93,2520,3690),
    ("poseidon.tidal_grasp.splash","wave",0.74,1,0.72,91,2940,3757),
    ("poseidon.condensed_brine.cast","water",0.83,0,0.53,230,4070,3824),
    ("poseidon.condensed_brine.release","water",0.42,1,0.59,175,4520,3891),
    ("poseidon.condensed_brine.return","water",0.48,2,0.46,224,2790,3958),
    ("poseidon.condensed_brine.splash","water",0.43,1,0.56,193,3850,4025),
    ("poseidon.call_the_waves.cast","wave",1.28,0,0.91,55,1690,4092),
    ("poseidon.call_the_waves.crest","wave",1.37,1,0.91,63,2290,4159),
    ("poseidon.call_the_waves.tail","wave",1.05,2,0.68,66,2950,4226),
    ("poseidon.river_current.cast","water",0.99,0,0.64,142,2250,4293),
    ("poseidon.river_current.crest","water",0.85,1,0.65,126,2650,4360),
    ("poseidon.river_current.tail","water",0.71,2,0.55,153,3160,4427),
    ("poseidon.lake_current.cast","water",0.92,0,0.68,98,1970,4494),
    ("poseidon.lake_current.crest","wave",1.12,1,0.64,88,2430,4561),
    ("poseidon.lake_current.tail","water",0.82,2,0.54,104,2680,4628),
    ("poseidon.ocean_dominion.cast","wave",1.52,0,0.97,41,1380,4695),
    ("poseidon.ocean_dominion.crest","wave",1.45,1,0.93,47,2140,4762),
    ("poseidon.ocean_dominion.vortex","water",1.64,0,0.88,37,1000,4829),
    ("poseidon.ocean_dominion.tail","wave",1.36,2,0.84,48,3100,4896),
    ("poseidon.trident_hit","water",0.3,1,0.48,180,4900,4963),
    ("hades.bident_hit","void",0.35,1,0.59,164,2600,5030),
    ("hades.soul_harvest.cast","void",1.27,0,0.68,95,1100,5097),
    ("hades.soul_harvest.impact","void",0.99,1,0.78,64,1980,5164),
    ("hades.tartarus_judgment.cast","void",1.07,0,0.92,46,1550,5231),
    ("hades.tartarus_judgment.rift","void",1.13,1,0.86,34,1930,5298),
    ("hades.tartarus_judgment.judgment","void",1.82,1,0.96,28,2750,5365),
    ("hades.underworld_gate.open","void",1.5,0,0.84,52,2160,5432),
    ("hades.underworld_gate.restore","void",0.84,0,0.57,103,1760,5499),
    ("hades.underworld_gate.depart","void",0.7,1,0.7,82,2810,5566),
    ("hades.underworld_gate.arrive","void",0.89,2,0.68,120,2380,5633),
    ("hades.underworld_gate.return","void",0.91,2,0.62,157,3400,5700),
    ("skybreaker.thunder_decree.cast","spark",1.34,0,0.68,530,4400,5767),
    ("skybreaker.thunder_decree.impact","spark",0.74,1,0.87,90,5900,5834),
    ("skybreaker.arc_thread.cast","spark",0.16,0,0.49,1550,6200,5901),
    ("skybreaker.arc_thread.impact","spark",0.26,1,0.54,420,6700,5968),
    ("skybreaker.storm_mark.apply","spark",0.21,1,0.43,713,4320,6035),
    ("skybreaker.storm_mark.discharge","spark",0.42,1,0.58,104,5600,6102),
]

def envelope(t,d,phase):
    rise=min(1,t/(.012 if phase else min(.13,d*.18)))
    fade=min(1,max(0,d-t)/min(.12,d*.2))
    x=t/d
    if phase==0: return rise*fade*(.34+.66*x**1.5)
    if phase==1: return rise*fade*(.17+.83*exp(-x*3.6))
    return rise*fade*(.12+.88*(1-x)**1.25)

def design(family,d,phase,weight,lowf,highf,seed):
    rng=random.Random(seed)
    count=round(d*SR);data=array("f",[0])*count
    slow=body=fast=0.
    # Aperiodic noise bands plus swept, inharmonic resonators; no melody or chord progression.
    for i in range(count):
        t=i/SR;x=t/d
        w=rng.uniform(-1,1)
        slow+=.013*(w-slow);body+=.062*(w-body);fast+=.39*(w-fast)
        grit=fast-body;hiss=w-fast
        sweep=(lowf*t+((-lowf*.60 if phase else lowf*.93)*t*t/(2*d)))
        low=sin(TAU*sweep+.55*sin(TAU*(7.1+weight*3)*t))
        hi=sin(TAU*(highf*t+(-highf*.69 if phase else highf*.41)*t*t/(2*d))+2.4*sin(t*(63+seed%47)))
        flutter=.65+.35*sin(TAU*(3.4+weight*8)*t+sin(t*(16+seed%13)))**2
        e=envelope(t,d,phase)
        if family in ("electric","spark"):
            fizz=(.2+.8*max(0,sin(t*(147+seed%75)+2*sin(t*37)))**5)
            sharp=(grit*.43+hiss*.17)*fizz
            z=hi*(.095 if family=="electric" else .145)*flutter+sharp+low*(.12+.25*weight)+body*.25
            if phase==1:z+=grit*exp(-t*29)*.65+low*exp(-t*13)*.23
        elif family=="thunder":
            z=(slow*.96+body*.68+low*.45)+(grit*.24+hiss*.10)*flutter+hi*.08*(1-x)
            if phase==1:z+=grit*exp(-t*16)*.92+low*exp(-t*6)*.33
        elif family in ("water","wave"):
            flow=(grit*.60+hiss*.12+body*.48)*flutter
            foam=(.23+.77*max(0,sin(t*(23+seed%11)+sin(t*5)))**3)
            z=flow*(.55 if family=="water" else .85)+body*.31+low*(.09 if family=="water" else .24)*foam+hi*.045*flutter
            if phase==1:z+=grit*exp(-t*10)*.48+hiss*exp(-t*14)*.26
        elif family=="quake":
            gritburst=(.18+.82*max(0,sin(t*(53+seed%17)+sin(t*19)*2))**4)
            z=slow*.85+body*.62+low*.46+grit*.77*gritburst+hi*.06
            if phase==1:z+=grit*exp(-t*13)*.55+low*exp(-t*5)*.25
        else: # cavernous void, airy dissonant resonance & scraped metal transient
            hollow=sin(TAU*(lowf*2.37*t+(-lowf*.64 if phase else lowf*.79)*t*t/d)+1.8*sin(t*18))
            breath=(slow*.45+grit*.44+hiss*.12)*flutter
            z=low*.27+hollow*.15+hi*.11*(.7+.3*sin(t*6))+breath
            if phase==1:z+=low*exp(-t*8)*.31+grit*exp(-t*9)*.25
        data[i]=z*e*(.72+.28*weight)
    # Distinct asynchronous acoustic grains: bubbles, fractured stone, sparks or hollow scrapes.
    n=(round(d*20)+3) if family in ("water","wave","electric","spark") else round(d*9)+2
    for j in range(n):
        u=rng.random()
        start=d*(.08+.79*(u**(.58 if phase==0 else 1.8 if phase==1 else 1.1)))
        if phase==1 and j==0:start=.009
        start_i=int(start*SR)
        length=min(d-start,rng.uniform(.026,.16) if family in ("water","wave") else rng.uniform(.012,.095))
        if length<=.004:continue
        end=min(count,start_i+int(length*SR))
        base= rng.uniform(160,730) if family in ("water","wave") else rng.uniform(highf*.46,highf*1.15)
        strength=rng.uniform(.09,.22)*weight
        for i in range(start_i,end):
            q=(i-start_i)/SR; a=q/length
            decay=min(1,q/.004)*max(0,1-a)**(1.4 if family in ("water","wave") else 3.0)
            k=sin(TAU*(base*q+(base*.72 if family in ("water","wave") else -base*.47)*q*q/(2*length))+rng.random()*.19)
            k+=rng.uniform(-1,1)*(.24 if family in ("water","wave","void") else .72)
            data[i]+=k*decay*strength
    # Distinct quiet air tail, no hard sample cut or DC.
    peak=max(abs(v) for v in data);rms=sqrt(sum(v*v for v in data)/len(data))
    k=min(.78/max(1e-7,peak),.18/max(1e-7,rms))
    return array("h",(round(32767*(k*v)/(1+.12*abs(k*v))) for v in data))

def write_clip(name,pcm):
    filename=name.replace(".","_")
    dest=OUT/(filename+".ogg")
    with tempfile.TemporaryDirectory() as tmp:
        wav=Path(tmp)/"cue.wav"
        with wave.open(str(wav),"wb") as w:
            w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","4",str(dest)],check=True)
    meta=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=codec_name,sample_rate,channels,duration","-of","json",str(dest)]))["streams"][0]
    assert meta["codec_name"]=="vorbis" and int(meta["channels"])==1 and int(meta["sample_rate"])==SR,meta
    decoded=array("h")
    decoded.frombytes(subprocess.check_output(["ffmpeg","-v","error","-i",str(dest),"-f","s16le","-acodec","pcm_s16le","-ac","1","-ar",str(SR),"-"]))
    peak=max(abs(v) for v in decoded)/32768
    rms=sqrt(sum(v*v for v in decoded)/len(decoded))/32768
    assert .08<peak<.97 and .018<rms<.45,(name,peak,rms)
    return filename,dict(path=str(dest),duration=float(meta["duration"]),peak=round(peak,4),rms=round(rms,4),bytes=dest.stat().st_size,sha256=hashlib.sha256(dest.read_bytes()).hexdigest(),pcm_sha256=hashlib.sha256(decoded.tobytes()).hexdigest())

def main():
    OUT.mkdir(parents=True,exist_ok=True);FRAG.parent.mkdir(parents=True,exist_ok=True)
    entries={};audit={}
    for name,family,d,phase,weight,low,high,seed in DEFS:
        pcm=design(family,d,phase,weight,low,high,seed)
        file,row=write_clip(name,pcm)
        distance=64 if family=="thunder" or name.startswith(("poseidon.ocean","poseidon.call_the_waves","poseidon.earth_shaker_wrath","hades.tartarus")) else 44 if d>=.75 else 24
        entries["legendary."+name]={"sounds":[{"name":"everterra_next:legendary/"+file,"stream":False,"attenuation_distance":distance}]}
        audit[name]=dict(row,family=family,phase=phase)
        print(name,row["duration"],row["peak"],row["rms"],flush=True)
    assert len({r["sha256"] for r in audit.values()})==len(DEFS)
    assert len({r["pcm_sha256"] for r in audit.values()})==len(DEFS)
    FRAG.write_text(json.dumps(entries,indent=2),encoding="utf-8")
    FRAG.with_name("preview92_legendary_audio_audit.json").write_text(json.dumps(audit,indent=2),encoding="utf-8")
    print(f"PASS {len(DEFS)} unique original decoded mono Vorbis cues; {sum(r['bytes'] for r in audit.values())} bytes")
if __name__=="__main__":main()
