"""Merge independent original Preview96 sound groups. Preserve all older cues."""
from pathlib import Path
import json,subprocess,hashlib
root=Path("src/main/resources/assets/everterra_next")
manifest=root/"sounds.json";lang=Path("src/client/resources/assets/everterra_next/lang/en_us.json")
base=json.loads(manifest.read_text(encoding="utf-8-sig"));loc=json.loads(lang.read_text(encoding="utf-8-sig"));seen=set();files=set();hashes=set()
fragments=sorted(Path("tools/audio").glob("preview96_*_entries.json"))
assert len(fragments)>=2
for f in fragments:
    entries=json.loads(f.read_text(encoding="utf-8-sig"));assert entries
    for key,raw in entries.items():
        if key in seen:raise SystemExit("Duplicate sound "+key)
        seen.add(key);spec=dict(raw);sub=spec.setdefault("subtitle","subtitles.everterra_next."+key)
        loc.setdefault(sub,key.replace("."," ").replace("_"," ").title())
        for x in spec["sounds"]:
            n=x if isinstance(x,str) else x["name"]
            assert n.startswith("everterra_next:")
            p=root/"sounds"/(n.split(":",1)[1]+".ogg");assert p.is_file(),p
            if p not in files:
                files.add(p);h=hashlib.sha256(p.read_bytes()).hexdigest()
                assert h not in hashes,"Duplicate asset "+str(p);hashes.add(h)
                data=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=codec_name,channels:format=duration","-of","json",str(p)],text=True))
                assert data["streams"][0]["codec_name"]=="vorbis" and data["streams"][0]["channels"]==1 and .03<float(data["format"]["duration"])<30,str(p)
        if key in base and base[key]!=spec:raise SystemExit("Conflicting sound "+key)
        base[key]=spec
manifest.write_text(json.dumps(base,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
lang.write_text(json.dumps(loc,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
print("PREVIEW96 SOUND PASS",len(seen),"distinct events",len(files),"original assets")
