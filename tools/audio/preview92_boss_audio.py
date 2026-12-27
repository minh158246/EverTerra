"""Original non-musical boss encounter SFX, generated solely from equations and seeded noise.
No source samples, recordings, melodies or music; existing Chaos music/Temporal Collapse
are never opened or modified. Run from project root: python tools/audio/preview92_boss_audio.py
Produces mono 32kHz Vorbis clips and a separate, mergeable sounds.json fragment.
"""
from array import array
from pathlib import Path
import concurrent.futures
import hashlib
import json
import math
import random
import subprocess
import tempfile
import wave

SR=32000
TAU=2*math.pi
ROOT=Path("src/main/resources/assets/everterra_next")
OUT=ROOT/"sounds/boss_encounter"
FRAGMENT=Path("tools/audio/preview92_boss_entries.json")
AUDIT=Path("tools/audio/preview92_boss_audio_audit.json")
OUT.mkdir(parents=True,exist_ok=True)
# (skill path, cast texture, impact texture, recovery texture, cast/impact/recovery
# durations, low resonant center, nonharmonic metallic/plasma center, transient
# positions as fractions of clip). Positions/frequencies are sonic design, not notes.
CHRONOS=[
None,
("clockwork_judgment","ratchet","crush","gearstop",(1.18,.83,.62),83,1571,(.07,.18,.36,.53,.79,.91)),
("hourglass_cataclysm","sand","shatter","dust",(1.56,1.02,1.02),57,2241,(.11,.28,.49,.70,.87)),
("reversal_domain","reverse","suckpop","rewind",(1.72,.91,1.08),71,1811,(.13,.35,.66,.89)),
("broken_timeline","glass","tear","shards",(1.58,.88,.75),108,2793,(.10,.24,.45,.68,.86,.95)),
("cosmic_time_rift","rift","vortex","riftclose",(1.86,1.15,1.02),41,1931,(.16,.41,.58,.77,.93)),
("absolute_time_zero","freeze","cataclysm","icefall",(3.05,1.66,1.30),31,3137,(.08,.29,.48,.71,.91)),
("age_erasure","decay","crumble","dust",(1.25,.73,.91),96,1093,(.12,.38,.46,.77,.93)),
("infinite_loop","stutter","echohit","gearstop",(1.06,.82,.80),116,2029,(.08,.23,.43,.62,.83)),
("chrono_eclipse","eclipse","eclipseburst","ember",(1.74,1.10,1.14),34,1433,(.12,.43,.76,.94)),
]
CHAOS=[
("primordial_genesis","spark","meteor","bloom",(1.35,.83,.68),78,2633,(.08,.25,.49,.76,.92)),
("celestial_ruin","descent","meteor","crumble",(1.48,.58,.63),42,1913,(.14,.52,.82,.95)),
("unstable_creation","mutate","fracture","spark",(1.46,.81,.69),115,2171,(.10,.17,.43,.54,.81,.94)),
("primordial_pulse","pressure","pulse","echo",(1.10,.76,.61),46,1501,(.19,.52,.84)),
("eightfold_chaos","orbit","multiwave","echo",(1.29,.82,.82),65,1733,(.08,.19,.31,.43,.56,.68,.81,.94)),
("genesis_cataclysm","forge","supernova","bloom",(2.52,1.18,1.03),53,2927,(.07,.31,.58,.81,.95)),
("reality_fracture","tear","fracture","shards",(1.43,.68,.65),98,3331,(.08,.34,.59,.83,.96)),
("abyssal_singularity","vacuum","vortex","suckpop",(2.05,1.43,1.28),29,1123,(.07,.41,.71,.90)),
("dimensional_inversion","reverse","inversion","rewind",(1.62,.89,.80),85,1681,(.09,.27,.51,.89)),
("spatial_cataclysm","rift","cataclysm","riftclose",(2.30,1.08,.96),40,2843,(.12,.30,.61,.83,.96)),
("mirror_of_possibilities","mirror","glass","mirror",(1.76,.91,.85),123,2971,(.14,.33,.47,.73,.92)),
("world_devourer","maw","vortex","riftclose",(3.00,1.34,1.20),28,837,(.10,.38,.59,.81,.94)),
("chaos_sea","sea","surge","sea",(1.50,1.14,1.12),48,1109,(.12,.29,.55,.75,.94)),
("law_dissolution","ratchet","lawbreak","static",(1.56,.94,.92),90,2371,(.21,.39,.62,.81,.92)),
("causality_break","tension","chainsnap","rewind",(1.72,.58,.72),104,2441,(.10,.16,.46,.73,.92)),
("probability_collapse","jitter","suckpop","static",(1.46,.96,.83),87,3107,(.06,.17,.31,.38,.64,.92,.97)),
("entropy_storm","decay","entropy","dust",(1.64,.82,.93),67,1399,(.12,.21,.47,.58,.77,.95)),
("formless_incarnation","phantom","handhit","phantom",(1.92,.91,.91),39,1237,(.13,.36,.68,.86)),
("return_to_origin","vacuum","inversion","echo",(2.65,1.15,1.13),33,1649,(.19,.34,.73,.93)),
("void_bloom","bloom","fracture","bloom",(1.75,.72,.76),62,2579,(.08,.23,.43,.64,.86,.94)),
("primordial_convergence","converge","collision","ember",(2.38,1.22,1.15),38,1999,(.09,.37,.59,.82,.95)),
("annihilation_of_laws","tension","lawbreak","shards",(2.25,1.12,.94),56,3079,(.09,.23,.43,.66,.85,.92)),
("rebirth_of_cosmos","spark","supernova","spark",(2.45,1.21,1.24),51,3479,(.07,.31,.54,.83,.93)),
("before_existence","absolute","cataclysm","worldfade",(3.30,1.72,1.70),24,1663,(.08,.33,.54,.76,.91)),
]
CHRONOS_LOCK={1}
CHAOS_LOCK={0,1,2,5,6,8,14,17,19,23}
# ritual and life sounds use different physical textures (no pitch-shifted reuse).
LIFE={
"chronos":{
"offering":("ratchet",.31,133,1801,(.12,.47)),
"awakening_0":("gearstop",.93,64,1471,(.11,.42,.78)),
"awakening_1":("tension",1.03,77,2179,(.12,.36,.61,.92)),
"awakening_2":("crush",.91,45,1813,(.08,.46,.86)),
"awakening_3":("eclipseburst",1.07,40,2663,(.07,.36,.74)),
"phase_2":("ratchet",1.03,72,1961,(.10,.27,.43,.64,.84)),
"phase_3":("freeze",1.10,54,2987,(.16,.54,.91)),
"phase_4":("cataclysm",1.31,37,2399,(.05,.42,.83)),
"stagger":("chainsnap",.54,103,2183,(.07,.48,.83)),
"hurt":("gearstop",.27,137,1567,(.08,.44)),
"death":("gearstop",2.48,49,1213,(.04,.22,.50,.66,.91)),
"movement":("crush",.36,75,637,(.05,.48)),
"shift_depart":("reverse",.48,240,2519,(.11,.58,.92)),
"shift_arrive":("suckpop",.44,163,1877,(.11,.69)),
},
"chaos":{
"offering":("spark",.36,93,2917,(.06,.35,.77)),
"awakening_0":("vacuum",1.48,29,1277,(.14,.57,.87)),
"awakening_1":("pressure",1.37,37,1049,(.12,.48,.81)),
"awakening_2":("rift",1.54,52,2629,(.08,.36,.72,.92)),
"awakening_3":("cataclysm",1.65,26,1807,(.06,.45,.81,.94)),
"phase_2":("fracture",1.49,59,2477,(.09,.32,.65,.89)),
"phase_3":("converge",1.78,40,2221,(.13,.45,.71,.95)),
"phase_4":("absolute",1.97,26,1919,(.08,.37,.71,.92)),
"stagger":("glass",.61,70,3163,(.06,.38,.72)),
"hurt":("fracture",.31,115,2377,(.06,.45)),
"death":("worldfade",3.18,25,1409,(.05,.27,.54,.81,.96)),
"movement":("phantom",.57,42,1127,(.13,.49,.79)),
"shift_depart":("rift",.78,65,3073,(.09,.41,.84)),
"shift_arrive":("inversion",.68,83,2393,(.07,.33,.78)),
}}

def clamp(x,a=0.,b=1.): return min(b,max(a,x))
def sin(x): return math.sin(x)
def exp(x): return math.exp(x)
def chirp(t,d,f0,f1): return sin(TAU*(f0*t+(f1-f0)*t*t/(2*max(.025,d))))
def smooth(t): t=clamp(t);return t*t*(3-2*t)
def env(t,d,attack=.025,release=.09): return smooth(t/attack)*smooth((d-t)/release)
def pulse(t,offset,fall=18.):
    dt=t-offset
    return 0. if dt<0 or dt>6/ max(.01,fall) else (1-exp(-dt*550))*exp(-dt*fall)
def bell(t,offset,frequency,fall=14.):
    dt=t-offset
    if dt<0 or dt>6/max(.01,fall):return 0.
    # Inharmonic metal, not chords or music.
    return pulse(t,offset,fall)*(.48*sin(TAU*frequency*dt)+.29*sin(TAU*frequency*1.391*dt)+.15*sin(TAU*frequency*2.773*dt)+.08*sin(TAU*frequency*4.131*dt))
def low_hit(t,base,offset,decay=5.):
    dt=t-offset
    return 0. if dt<0 else pulse(t,offset,decay)*sin(TAU*(base*dt+base*.024*(1-exp(-dt*13))))
def render(profile,stage,seed):
    kind,d,lowf,highf,fract=profile
    rng=random.Random(seed)
    ticks=[f*d for f in fract]
    # Seeded transient subdivisions randomized only at generation, not playback.
    tailticks=[(f+.02*rng.random())*d for f in fract]
    white=lo=fast=slow=0.
    result=array('f')
    for i in range(round(d*SR)):
        t=i/SR; u=t/d
        white=rng.uniform(-1.,1.)
        lo+=.027*(white-lo);slow+=.006*(white-slow);fast+=.34*(white-fast)
        band=fast-lo; high=white-fast; rumble=lo-slow
        e=env(t,d,.017 if stage in ('impact','lock') else .08,.08 if stage=='lock' else .14)
        rise=smooth(u); fall=exp(-3.7*u)
        gate=.60+.40*sin(TAU*(7.2+lowf*.011)*t+2.1*sin(t*11.3))
        impulses=sum(pulse(t,z,24+6*(j%3)) for j,z in enumerate(ticks))
        linked=sum(bell(t,z,highf*(1.+.10*(j%3)),16.+2*j) for j,z in enumerate(ticks))
        pressure=chirp(t,d,lowf*1.55,lowf*.54)
        whistle=chirp(t,d,highf*.20,highf*.76)
        s=0.
        if kind=="ratchet":
            # Massive uneven escapement and cogs.
            s=.44*linked+.28*high*impulses+.28*pressure*rise+.14*band*gate
        elif kind=="crush":
            s=.78*low_hit(t,lowf,.025,7.5)+.33*rumble*fall+.35*linked+.27*band*impulses
        elif kind=="gearstop":
            drift=1-u
            s=.25*linked+.39*chirp(t,d,lowf*2.5,lowf*.34)*drift+.28*band*impulses+.13*high*drift
        elif kind=="sand":
            grain=(.45+.55*sin(TAU*(23+u*28)*t+sin(t*17)))**2
            s=.38*high*grain+.33*band*(.5+.5*rise)+.20*chirp(t,d,lowf*.7,lowf*1.6)*rise+.19*linked
        elif kind=="dust":
            grain=max(0,sin(TAU*(37+lowf*.17)*t+2.2*sin(t*23)))**3
            s=.41*band*grain*fall+.18*high*impulses+.22*pressure*fall+.12*linked
        elif kind=="reverse":
            s=(.45*chirp(t,d,lowf*.40,lowf*2.1)+.45*band+.15*high*gate)*rise**1.4+.12*linked
            s*=1-.62*smooth((u-.90)/.10)
        elif kind=="rewind":
            s=.39*chirp(t,d,highf*.45,lowf*.72)*(1-u)**1.8+.25*band*(1-u)+.17*linked
        elif kind=="suckpop":
            r=smooth(u/.38)*(1-smooth((u-.42)/.18))
            s=.56*pressure*r+.47*band*(1-u)+.31*low_hit(t,lowf,.39*d,11)+.14*linked
        elif kind=="glass" or kind=="shatter":
            sharp=.75 if kind=="glass" else 1.1
            shards=sum(pulse(t,z,43+6*(j%4)) for j,z in enumerate(tailticks))
            s=.40*linked*sharp+.45*high*shards+.38*band*impulses+.25*low_hit(t,lowf,.03,7)
        elif kind=="shards":
            s=.35*linked+.41*high*impulses*fall+.13*band*fall+.20*pressure*fall
        elif kind=="tear":
            gate=max(0,sin(TAU*(17+u*32)*t+2*sin(t*17)))**.38
            s=.47*high*gate*(.4+.6*rise)+.35*band*impulses+.29*chirp(t,d,lowf*1.7,lowf*.35)+.14*linked
        elif kind=="rift":
            ripple=.65+.35*sin(TAU*(4+u*18)*t+1.9*sin(t*13))
            s=.42*chirp(t,d,lowf*.5,lowf*1.7)*ripple+.36*band*rise+.16*whistle*gate+.22*high*impulses
        elif kind=="riftclose":
            s=.56*chirp(t,d,lowf*2.7,lowf*.55)*fall+.43*band*fall+.21*high*impulses
        elif kind=="freeze":
            pressureEnv=smooth(u/.61)*(1-smooth((u-.74)/.19))
            s=.42*chirp(t,d,lowf*.65,lowf*1.44)*pressureEnv+.28*band*pressureEnv+.24*linked*(1-smooth((u-.74)/.21))+.06*high
        elif kind=="cataclysm":
            s=.78*low_hit(t,lowf,.018,3.4)+.31*low_hit(t,lowf*1.41,.19*d,5.8)+.53*rumble*fall+.37*high*impulses+.30*linked
        elif kind=="icefall":
            s=.36*linked+.30*high*impulses+.18*band*fall+.24*chirp(t,d,lowf*2.4,lowf)*fall
        elif kind=="decay":
            s=.45*band*gate+.35*high*impulses+.29*linked*.33+.28*chirp(t,d,lowf*1.8,lowf*.69)*fall
        elif kind=="crumble":
            s=.49*low_hit(t,lowf,.025,7.)+.35*rumble*fall+.46*band*impulses+.21*high*impulses
        elif kind=="stutter":
            step=(u*6.0)%1.;gate=smooth(step/.13)*smooth((1-step)/.28)
            s=gate*(.34*chirp(step*d/6,d/6,lowf*.6,lowf*1.9)+.30*band)+.39*linked
        elif kind=="echohit":
            echoes=sum(low_hit(t,lowf*(1.+.12*j),z,9+2*j)/ (1+j*.43) for j,z in enumerate(ticks))
            s=.53*echoes+.32*linked+.36*band*impulses
        elif kind=="eclipse":
            gate=.70+.30*sin(TAU*(2.3+u*4.1)*t)
            s=.54*chirp(t,d,lowf*.9,lowf*.48)*gate+.32*rumble*rise+.19*band*rise+.12*whistle
        elif kind=="eclipseburst":
            s=.76*low_hit(t,lowf,.018,4.4)+.26*low_hit(t,lowf*1.6,.42*d,9)+.46*rumble*fall+.24*linked+.22*high*fall
        elif kind=="ember":
            s=.40*chirp(t,d,lowf*2.4,lowf*.45)*fall+.34*rumble*fall+.22*high*impulses+.19*linked
        elif kind=="spark":
            s=.40*linked+.31*high*impulses+.28*chirp(t,d,lowf*.7,lowf*1.8)*rise+.15*band*gate
        elif kind=="meteor" or kind=="handhit":
            s=.74*low_hit(t,lowf,.02,5.1 if kind=="meteor" else 9.4)+.37*rumble*fall+.33*band*impulses+.24*high*fall+.16*linked
        elif kind=="descent":
            s=.34*chirp(t,d,lowf*2.1,lowf*.52)*rise+.57*band*rise+.19*high*gate*rise+.20*pressure
        elif kind=="mutate":
            phase=TAU*(lowf*t+lowf*.18*t*t/d)+2.5*sin(TAU*(7+u*31)*t)
            s=.37*sin(phase)*gate+.42*band*gate+.29*high*impulses+.25*linked
        elif kind=="fracture" or kind=="lawbreak":
            # Brittle cracks over a non-tonal pressure thump.
            s=.56*low_hit(t,lowf,.018,8.)+.46*band*impulses+.43*linked+.39*high*impulses
            if kind=="lawbreak":s*=.66+.34*sin(TAU*(11+u*37)*t)
        elif kind=="pressure":
            hb=.65+.35*sin(TAU*(4+u*7)*t)
            s=.57*chirp(t,d,lowf*.7,lowf*1.4)*rise*hb+.28*rumble*rise+.22*band*rise+.12*high*impulses
        elif kind=="pulse" or kind=="multiwave":
            beats=sum(low_hit(t,lowf*(1+.06*j),z,9.)/(1+j*.29) for j,z in enumerate(ticks))
            s=.63*beats+.37*rumble*fall+.35*band*impulses+.21*linked
        elif kind=="orbit":
            gate=.62+.38*cosine(t*(7+u*12))
            s=gate*(.43*chirp(t,d,lowf*.8,lowf*1.5)+.38*band)+.29*linked*rise
        elif kind=="forge":
            heat=.4+.6*rise
            s=.51*pressure*heat+.33*band*gate+.33*high*impulses+.39*linked
        elif kind=="supernova":
            s=.66*low_hit(t,lowf,.018,4.4)+.48*rumble*fall+.43*high*fall+.38*linked+.22*whistle*exp(-7*u)
        elif kind=="vacuum":
            gain=smooth(u)
            s=.58*chirp(t,d,lowf*.42,lowf*2.3)*gain**1.5+.38*band*gain+.17*high*gate*gain
            s*=1-smooth((u-.84)/.14)*.92
        elif kind=="vortex":
            s=.70*low_hit(t,lowf,.08*d,3.5)+.36*chirp(t,d,lowf*2.7,lowf*.4)*fall+.45*rumble*fall+.30*band*gate
        elif kind=="inversion":
            s=.38*chirp(t,d,lowf*.45,lowf*3.2)*rise+.48*chirp(t,d,lowf*3.2,lowf*.36)*fall+.34*band*impulses+.22*linked
        elif kind=="mirror":
            s=.44*linked+.35*chirp(t,d,highf*.43,highf*.18)*gate*.40+.32*high*impulses+.21*band
        elif kind=="maw":
            throat=sin(TAU*(lowf*t+lowf*.31*t*t/d)+2.5*sin(t*14))
            s=.42*throat*rise+.52*rumble*rise+.38*band*gate+.11*high*impulses
        elif kind=="sea":
            swell=(.48+.52*sin(TAU*(2.2+u*.6)*t+1.7*u))**2
            s=.53*band*swell+.36*rumble*swell+.33*high*swell*.65+.24*pressure*gate
        elif kind=="surge":
            s=.59*low_hit(t,lowf,.03,5.7)+.50*rumble*fall+.45*band*fall+.32*high*impulses
        elif kind=="static":
            s=.24*high*impulses+.52*band*gate*fall+.19*linked
        elif kind=="tension":
            s=.40*chirp(t,d,lowf*.5,lowf*2.7)*rise+.34*chirp(t,d,highf*.13,highf*.66)*gate+.36*band*rise+.25*linked
        elif kind=="chainsnap":
            s=.55*linked+.48*high*impulses+.35*low_hit(t,lowf,.02,9.2)+.23*band
        elif kind=="jitter":
            gate=max(0,sin(TAU*(33+u*38)*t+sin(t*27)))**3
            s=.45*high*gate+.36*linked+.32*chirp(t,d,lowf*.65,lowf*1.85)*impulses+.23*band
        elif kind=="entropy":
            s=.46*band*fall+.38*high*gate+.30*low_hit(t,lowf,.02,7)+.22*linked
        elif kind=="phantom":
            swell=sin(math.pi*u)**1.5
            s=.39*band*swell+.47*rumble*swell+.32*chirp(t,d,lowf*.7,lowf*1.35)*swell+.10*high
        elif kind=="bloom":
            s=.44*linked+.29*band*impulses+.27*chirp(t,d,lowf*.57,lowf*1.7)*rise+.23*high*impulses
        elif kind=="converge":
            s=.29*chirp(t,d,lowf*.4,lowf*2.4)*rise+.27*chirp(t,d,lowf*3.2,lowf*.4)*rise+.36*band*rise+.26*rumble*rise+.17*linked
        elif kind=="collision":
            s=.72*low_hit(t,lowf,.02,4.7)+.46*low_hit(t,lowf*1.5,.21*d,6.5)+.48*rumble*fall+.31*high*impulses+.25*linked
        elif kind=="absolute":
            dark=smooth(u/.54)*(1-smooth((u-.83)/.12))
            s=.50*chirp(t,d,lowf*.5,lowf*1.3)*dark+.46*rumble*dark+.23*band*dark+.19*linked
        elif kind=="worldfade":
            s=.55*chirp(t,d,lowf*2.2,lowf*.25)*fall+.41*rumble*fall+.19*band*fall+.21*linked
        elif kind=="echo":
            s=.42*pressure*fall+.33*band*impulses+.24*linked
        elif kind=="lock":
            s=.46*linked+.38*chirp(t,d,highf*.30,highf*.72)*fall+.42*high*impulses+.27*band*fall
        else: raise ValueError(kind)
        # Distinct stage envelopes also control intelligibility of multi-beat attacks:
        # impact short punch, lock concise, after softer terminal texture.
        if stage=="impact":s+=.24*low_hit(t,lowf,.013,6.8)+.10*high*fall
        elif stage=="cast":s+=.07*band*rise
        elif stage=="after":s*=.66+.34*fall
        result.append(math.tanh(s*1.48)*e)
    peak=max(abs(x) for x in result); rms=math.sqrt(sum(x*x for x in result)/len(result))
    target={"cast":.105,"impact":.155,"after":.090,"lock":.102,"life":.105}[stage]
    gain=min(.82/max(peak,1e-9),target/max(rms,1e-9))
    pcm=array('h',(round(clamp(x*gain,-.86,.86)*32767) for x in result))
    return pcm
def cosine(x):return math.cos(TAU*x)

def jobs():
    for boss,profiles,locks in (("chronos",CHRONOS,CHRONOS_LOCK),("chaos",CHAOS,CHAOS_LOCK)):
        for i,p in enumerate(profiles):
            if p is None:continue
            name,*_=p
            for n,stage in enumerate(("cast","impact","after")):
                motif=p[1+n];dur=p[4][n];lowf=p[5];highf=p[6];timing=p[7]
                # Impact timing front-loads transient order; aftermath redistributes
                # the profile across fading space rather than just changing pitch.
                if stage=="impact":timing=tuple(.035+.56*x*x for x in timing)
                if stage=="after":timing=tuple(.08+.82*x for x in timing)
                yield boss,name,stage,(motif,dur,lowf,highf,timing),72 if stage=="cast" else 88 if stage=="impact" else 60
            if i in locks:
                # Unique lock accent shares the parent skill's nonharmonic color,
                # but is a discrete .29-.38 sec positioning sound.
                yield boss,name,"lock",("lock",.28+(i%4)*.035,p[5]*1.7,p[6],(.10,.42,.84)),56
    for boss,profile in LIFE.items():
        for name,x in profile.items():
            reach=88 if name=="death" or name.startswith("phase") else 76 if name.startswith("awakening") or name=="offering" else 64 if name.startswith("shift") else 44
            yield boss,name,"life",x,reach

def encode(job):
    boss,name,stage,profile,reach=job
    event=f"boss.encounter.{boss}.{name}"+("" if stage=="life" else "."+stage)
    asset=f"boss_encounter/{boss}/{name}"+("" if stage=="life" else "_"+stage)
    seed=int(hashlib.sha256(event.encode()).hexdigest()[:12],16)
    out=ROOT/"sounds"/(asset+".ogg");out.parent.mkdir(parents=True,exist_ok=True)
    def write(samples):
        with tempfile.TemporaryDirectory(prefix="everterra-boss-sfx-") as td:
            src=Path(td)/"clip.wav"
            with wave.open(str(src),"wb") as w:
                w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes(samples.tobytes())
            subprocess.run(["ffmpeg","-hide_banner","-v","error","-y","-i",str(src),"-c:a","libvorbis","-q:a","5",str(out)],check=True)
    def decoded_stats():
        raw=subprocess.check_output(["ffmpeg","-hide_banner","-v","error","-i",str(out),"-f","s16le","-ac","1","-ar",str(SR),"-"])
        decoded=array("h");decoded.frombytes(raw)
        probe=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=codec_name,channels,sample_rate,duration","-of","json",str(out)]))
        info=probe["streams"][0]
        peak=max(abs(x) for x in decoded)/32768
        rms=math.sqrt(sum(x*x for x in decoded)/len(decoded))/32768
        return raw,decoded,info,peak,rms
    # Resume existing deterministic renders after interruption. --clean rerenders all.
    # A real Vorbis transient can overshoot even well below PCM clipping; re-encode
    # at lower gain and verify the decoded signal, never normalize away a clipped output.
    import sys
    samples=None
    if not out.exists() or "--clean" in sys.argv:
        samples=render(profile,stage,seed);write(samples)
    raw,decoded,info,peak,rms=decoded_stats()
    if peak>=.94:
        if samples is None:samples=render(profile,stage,seed)
        for gain in (.72,.57,.42):
            write(array("h",(round(x*gain) for x in samples)))
            raw,decoded,info,peak,rms=decoded_stats()
            if peak<.94:break
    assert info["codec_name"]=="vorbis" and info["channels"]==1 and int(info["sample_rate"])==SR and peak<.94 and rms>.009, (event,peak,rms)
    digest=hashlib.sha256(raw).hexdigest()
    return event,{"sounds":[{"name":"everterra_next:"+asset,"attenuation_distance":reach}]},{"asset":asset,"duration":round(len(decoded)/SR,4),"peak_dbfs":round(20*math.log10(peak),2),"rms_dbfs":round(20*math.log10(rms),2),"hash":digest,"bytes":out.stat().st_size}

if __name__=="__main__":
    all_jobs=list(jobs());assert len(all_jobs)==138
    reg={};audit={}
    # Small concurrency: FFmpeg processes overlap encode/probe, no GPU.
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        for i,(event,entry,stats) in enumerate(pool.map(encode,all_jobs)):
            reg[event]=entry;audit[event]=stats
            if i%10==9 or i+1==len(all_jobs): print(f"{i+1}/{len(all_jobs)}",flush=True)
    assert len({x["hash"] for x in audit.values()})==len(audit)
    FRAGMENT.write_text(json.dumps(reg,indent=2)+"\n",encoding="utf-8")
    AUDIT.write_text(json.dumps(audit,indent=2)+"\n",encoding="utf-8")
    print("PASS",len(audit),"distinct decoded mono OGG files; bytes",sum(x["bytes"] for x in audit.values()),"peak dBFS range",min(x["peak_dbfs"] for x in audit.values()),max(x["peak_dbfs"] for x in audit.values()),"rms",min(x["rms_dbfs"] for x in audit.values()),max(x["rms_dbfs"] for x in audit.values()),flush=True)
