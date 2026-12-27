"""Original Hades 94 non-musical sound effects, mono Vorbis. Uses the project's
seeded synthetic SFX toolkit; no samples, musical score, or external sound."""
from pathlib import Path
from array import array
import importlib.util,subprocess,tempfile,wave,math,json,hashlib,concurrent.futures
spec=importlib.util.spec_from_file_location("synthesis","tools/audio/preview92_boss_audio.py")
synth=importlib.util.module_from_spec(spec);spec.loader.exec_module(synth)
SR=synth.SR
ROOT=Path("src/main/resources/assets/everterra_next")
FRAGMENT=Path("tools/audio/preview94_hades_entries.json")
AUDIT=Path("tools/audio/preview94_hades_audit.json")
# Original event-specific profiles for bident, souls, gates, liquid and judgment.
# All stages are unique synthesized samples even where a shared primitive occurs.
profiles={
"stygian_cleave":[("tension",.60,104,1397,(.10,.44,.82)),("crush",.53,55,1187,(.06,.42,.78)),("fracture",1.03,48,1759,(.07,.25,.44,.81)),("crumble",.74,72,921,(.12,.42,.70,.91))],
"soul_chain":[("ratchet",.75,122,2207,(.05,.21,.38,.67,.93)),("chainsnap",.46,153,2311,(.08,.34,.78)),("suckpop",.58,87,1687,(.15,.44,.83)),("gearstop",.57,116,2197,(.07,.29,.76,.94))],
"underworld_gate":[("maw",.97,39,1163,(.13,.41,.73,.92)),("rift",1.11,47,1583,(.08,.36,.61,.88)),("vortex",1.30,35,1739,(.13,.36,.64,.91)),("riftclose",.82,58,1217,(.11,.45,.79))],
"styx_eruption":[("sea",.77,57,934,(.11,.41,.78)),("phantom",.39,91,1531,(.16,.38,.83)),("surge",.68,49,1223,(.08,.33,.61,.92)),("dust",.62,89,957,(.07,.35,.63,.94))],
"kings_sentence":[("eclipse",1.12,30,1847,(.09,.31,.64,.92)),("pressure",.80,46,1391,(.11,.43,.76)),("collision",1.56,28,1621,(.07,.25,.47,.83,.95)),("worldfade",1.12,36,1279,(.10,.37,.68,.94))]
}
def job(name,idx,p):
 stage=("cast","active","impact","after")[idx]
 key=f"hades94.{name}.{stage}"
 asset=f"hades94/{name}_{stage}"
 seed=int(hashlib.sha256(key.encode()).hexdigest()[:12],16)
 samples=synth.render(p,"life" if stage=="active" else stage,seed)
 out=ROOT/"sounds"/(asset+".ogg");out.parent.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory(prefix="everterra-hades94-") as td:
  q=Path(td)/"clip.wav"
  for gain in (1,.72,.54):
   clip=array("h",(round(x*gain) for x in samples))
   with wave.open(str(q),"wb") as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes(clip.tobytes())
   subprocess.run(["ffmpeg","-hide_banner","-v","error","-y","-i",str(q),"-c:a","libvorbis","-q:a","5",str(out)],check=True)
   raw=subprocess.check_output(["ffmpeg","-hide_banner","-v","error","-i",str(out),"-f","s16le","-ac","1","-ar",str(SR),"-"])
   d=array("h");d.frombytes(raw);peak=max(abs(x) for x in d)/32768;rms=math.sqrt(sum(x*x for x in d)/len(d))/32768
   if peak<.94:break
 info=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=codec_name,channels,sample_rate","-of","json",str(out)]))["streams"][0]
 assert info["codec_name"]=="vorbis" and info["channels"]==1 and int(info["sample_rate"])==SR and peak<.94 and rms>.009
 return key,{"sounds":[{"name":"everterra_next:"+asset,"attenuation_distance":72 if stage=="impact" else 56 if stage=="cast" else 48}]},{"duration":round(len(d)/SR,4),"peak_dbfs":round(20*math.log10(peak),2),"rms_dbfs":round(20*math.log10(rms),2),"hash":hashlib.sha256(raw).hexdigest(),"bytes":out.stat().st_size}
if __name__=="__main__":
 reg={};audit={}
 with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
  for k,v,a in pool.map(lambda x:job(*x),[(name,i,p) for name,ps in profiles.items() for i,p in enumerate(ps)]):
   reg[k]=v;audit[k]=a
 assert len(reg)==20 and len({v["hash"] for v in audit.values()})==20
 prior=Path("tools/audio/preview92_boss_audio_audit.json")
 if prior.exists():assert not {v["hash"] for v in audit.values()}&{v["hash"] for v in json.loads(prior.read_text()).values()}
 FRAGMENT.write_text(json.dumps(reg,indent=2)+"\n");AUDIT.write_text(json.dumps(audit,indent=2)+"\n")
 print("PASS",len(reg),"Hades decoded unique mono Vorbis; peak dBFS",min(v["peak_dbfs"] for v in audit.values()),max(v["peak_dbfs"] for v in audit.values()),"RMS",min(v["rms_dbfs"] for v in audit.values()),max(v["rms_dbfs"] for v in audit.values()))
