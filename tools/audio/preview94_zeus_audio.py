"""Original non-musical Zeus 94 skill sound effects, no recordings/samples.
For mono positional Minecraft audio. Deterministic electrical crack, pressure and air."""
from pathlib import Path
from array import array
import math as M,random,subprocess,tempfile,wave,json,hashlib
SR=32000
OUT=Path("src/main/resources/assets/everterra_next/sounds/zeus94")
OUT.mkdir(parents=True,exist_ok=True)
NAMES=["sky_verdict","thunderstep","storm_crown","heavenfall","olympian_judgment"]
PHASES=[["cast","impact","after"],["cast","release","impact","after"],["cast","arc","after"],["cast","charge","impact","after"],["cast","charge","impact","arc","after"]]
DUR=[{"cast":.82,"impact":1.02,"after":.68},{"cast":.39,"release":.35,"impact":.68,"after":.43},{"cast":.86,"arc":.37,"after":.65},{"cast":1.08,"charge":.48,"impact":.93,"after":1.10},{"cast":1.50,"charge":1.14,"impact":1.85,"arc":.62,"after":1.75}]
def dist(i,p):return [52,36,44 if p=="arc" else 38,64,80][i]
def sat(x):return max(0,min(1,x))
def sweep(t,d,a,b):u=min(t,d);return M.sin(M.tau*(a*u+(b-a)*u*u/(2*d)+max(0,t-d)*b))
def transient(t,f,decay):
    if t<0:return 0
    return M.sin(M.tau*f*t)*M.exp(-t*decay)*sat(t/.002)
def synth(i,phase,d):
    rand=random.Random(9400+i*70+PHASES[i].index(phase));lo=mid=fast=0
    # distinct pressure/arc signatures per weapon action, no tunes.
    base=[68,185,124,48,26][i];bright=[1430,3150,2270,930,1880][i]
    rate=[7,20,14,4,2.9][i];out=[]
    ticks=[d*(.09+.72*k/(4+(i%2))) for k in range(4+(i%2))]
    for k in range(round(SR*d)):
        t=k/SR;x=t/d;w=rand.uniform(-1,1);lo+=(w-lo)*.025;mid+=(w-mid)*.14;fast+=(w-fast)*.40
        noise=fast-mid;air=w-fast;rumble=mid*.50+lo*.82
        buzz=(.5+.5*M.sin(M.tau*rate*t+M.sin(t*14.5)*1.8))**2
        phasebody=M.sin(M.pi*x)**.7
        crack=sum(transient(t-u,bright*(.8+j*.18),46)*(.78**j) for j,u in enumerate(ticks))
        if phase=="cast" or phase=="charge":
            rise=x**(.72 if i==1 else 1.6)
            val=(sweep(t,d,base,base*3.5)*.25+noise*.54+air*.21)*rise*(.45+.55*buzz)+crack*.18
            val+=sweep(t,d,bright*.27,bright*1.12)*phasebody*.12+rumble*.44*phasebody
        elif phase=="release" or phase=="arc":
            val=(sweep(t,d,bright*.74,base*.81)*.26+noise*.62+air*.31)*M.exp(-t*10.5)
            val+=sweep(t,d,base*1.7,base*.46)*.29*M.exp(-t*9)+crack*.11
        elif phase=="impact":
            val=sweep(t,.45,base,max(18,base*.28))*.72*M.exp(-t*(3.1 if i>=3 else 8))
            val+=(noise*.83+air*.28+rumble*.90)*M.exp(-t*(4 if i>=3 else 11))
            val+=sum(transient(t-u,bright*(1+j*.238),33)*(.20*.7**j) for j,u in enumerate([.008,.04,.12,.28]))
        else:
            val=(rumble*.6+noise*.34+sweep(t,d,base,base*.45)*.18)*M.exp(-t*2.8)*(.35+.65*buzz)+crack*.065
        if i==0:val+=sum(transient(t-u,bright*.72,24)*.13 for u in [.08,.22,.39] if u<d)
        elif i==1:val+=air*.20*phasebody+sweep(t,d,base*4,base*.6)*.17*M.exp(-t*7)
        elif i==2:val+=crack*.19+sweep(t,d,bright*.52,bright*.29)*.09*buzz
        elif i==3:val+=rumble*.52*phasebody+noise*.25*buzz
        else:val+=sweep(t,d,34,19)*.42*(x*x if phase in ("cast","charge") else M.exp(-t*3.2))+rumble*.58*phasebody
        out.append(val*sat(t/.009)*sat((d-t)/.07))
    top=max(map(abs,out)) or 1
    return array('h',(round(32767*v*.80/top/(1+.09*abs(v*.80/top))) for v in out))
entries={};audit={}
for i,name in enumerate(NAMES):
 for phase in PHASES[i]:
    data=synth(i,phase,DUR[i][phase]);file=name+"_"+phase;path=OUT/(file+".ogg")
    with tempfile.TemporaryDirectory() as t:
        wav=Path(t)/"raw.wav"
        with wave.open(str(wav),"wb") as f:f.setnchannels(1);f.setsampwidth(2);f.setframerate(SR);f.writeframes(data.tobytes())
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","5",str(path)],check=True)
    raw=subprocess.run(["ffmpeg","-v","error","-i",str(path),"-f","s16le","-ac","1","-ar",str(SR),"-"],capture_output=True,check=True).stdout
    pcm=array('h');pcm.frombytes(raw);peak=max(map(abs,pcm))/32768;rms=M.sqrt(sum((v/32768)**2 for v in pcm)/len(pcm))
    assert .1<peak<.99 and .025<rms<.7,(file,peak,rms)
    key="zeus94."+name+"."+phase;entries[key]={"sounds":[{"name":"everterra_next:zeus94/"+file,"stream":False,"attenuation_distance":dist(i,phase)}]}
    audit[key]={"duration":len(pcm)/SR,"peak":round(peak,4),"rms":round(rms,4),"sha256":hashlib.sha256(path.read_bytes()).hexdigest(),"size":path.stat().st_size}
assert len(entries)==19==len({x["sha256"] for x in audit.values()})
Path("tools/audio/preview94_zeus_entries.json").write_text(json.dumps(entries,indent=2),encoding="utf-8")
Path("tools/audio/preview94_zeus_audit.json").write_text(json.dumps(audit,indent=2),encoding="utf-8")
print("ZEUS SFX PASS",len(entries),"unique mono clips",sum(x["size"] for x in audit.values()),"bytes")