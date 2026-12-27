"""Original non-musical active relic SFX. No melodies, no external samples."""
from pathlib import Path
import importlib.util,hashlib,json,math,subprocess,tempfile,wave,concurrent.futures
from array import array
spec=importlib.util.spec_from_file_location("synth","tools/audio/preview92_boss_audio.py");s=importlib.util.module_from_spec(spec);spec.loader.exec_module(s)
ROOT=Path("src/main/resources/assets/everterra_next/sounds/active96");ROOT.mkdir(exist_ok=True,parents=True)
profiles={
 "lyre.renewal":("bloom",1.47,163,2671,(.07,.22,.6,.90)),
 "chalice.revelry":("mutate",1.12,84,1619,(.09,.33,.58,.84)),
 "pithos.open":("ratchet",.49,71,1379,(.09,.31,.72,.92)),
 "pithos.blessing":("spark",1.02,238,3191,(.12,.39,.64,.91)),
 "pithos.curse":("maw",1.19,50,1031,(.08,.34,.68,.89)),
 "spindle.mark":("tension",.86,129,1913,(.08,.23,.58,.89)),
 "spindle.return":("rewind",.91,102,2341,(.10,.28,.63,.88)),
 "spindle.expire":("worldfade",.61,71,1417,(.08,.28,.63,.91))}
def job(pair):
 name,p=pair;key="active96."+name;stem=name.replace(".","_");out=ROOT/(stem+".ogg")
 samples=s.render(p,"life",int(hashlib.sha256(key.encode()).hexdigest()[:12],16))
 with tempfile.TemporaryDirectory() as td:
  q=Path(td)/"cue.wav"
  for gain in (1,.70,.50):
   with wave.open(str(q),"wb") as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(s.SR);w.writeframes(array("h",(round(x*gain) for x in samples)).tobytes())
   subprocess.run(["ffmpeg","-hide_banner","-v","error","-y","-i",str(q),"-c:a","libvorbis","-q:a","5",str(out)],check=True)
   raw=subprocess.check_output(["ffmpeg","-hide_banner","-v","error","-i",str(out),"-f","s16le","-ac","1","-ar",str(s.SR),"-"]);d=array("h");d.frombytes(raw)
   peak=max(abs(x) for x in d)/32768;rms=math.sqrt(sum(x*x for x in d)/len(d))/32768
   if peak<.94:break
 info=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=codec_name,channels,sample_rate","-of","json",str(out)]))["streams"][0]
 assert info["codec_name"]=="vorbis" and info["channels"]==1 and int(info["sample_rate"])==s.SR and peak<.94 and rms>.009
 return key,{"sounds":[{"name":"everterra_next:active96/"+stem,"attenuation_distance":48}]},{"duration":len(d)/s.SR,"peak_dbfs":round(20*math.log10(peak),2),"rms_dbfs":round(20*math.log10(rms),2),"hash":hashlib.sha256(raw).hexdigest(),"bytes":out.stat().st_size}
if __name__=="__main__":
 reg={};audit={}
 with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
  for k,v,a in pool.map(job,profiles.items()):reg[k]=v;audit[k]=a
 assert len(reg)==8 and len({a["hash"] for a in audit.values()})==8
 Path("tools/audio/preview96_active_entries.json").write_text(json.dumps(reg,indent=2)+"\n")
 Path("tools/audio/preview96_active_audit.json").write_text(json.dumps(audit,indent=2)+"\n")
 print("PASS",len(reg),"unique decoded mono Vorbis",min(v["peak_dbfs"] for v in audit.values()),max(v["peak_dbfs"] for v in audit.values()))
