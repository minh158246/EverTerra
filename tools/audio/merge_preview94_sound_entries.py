"""Merge the two independent, original legendary SFX manifests.
Reject duplicate or conflicting IDs; validate assets and add English subtitles.
"""
from pathlib import Path
import json, subprocess, hashlib
root=Path("src/main/resources/assets/everterra_next")
lang=Path("src/client/resources/assets/everterra_next/lang/en_us.json")
manifest=root/"sounds.json"
base=json.loads(manifest.read_text(encoding="utf-8-sig"))
loc=json.loads(lang.read_text(encoding="utf-8-sig"))
seen=set(); assets=set(); hashes=set()
for family in ("zeus","hades"):
    fragment=Path("tools/audio")/f"preview94_{family}_entries.json"
    entries=json.loads(fragment.read_text(encoding="utf-8-sig"))
    if not entries: raise SystemExit("Empty manifest: "+str(fragment))
    for key,raw in entries.items():
        if key in seen: raise SystemExit("Duplicate "+key)
        seen.add(key)
        spec=dict(raw)
        sub=spec.setdefault("subtitle","subtitles.everterra_next."+key)
        loc.setdefault(sub,key.replace("."," ").replace("_"," ").title())
        for sample in spec["sounds"]:
            n=sample if isinstance(sample,str) else sample["name"]
            if not n.startswith("everterra_next:"): raise SystemExit("Unexpected nonlocal audio "+n)
            path=root/"sounds"/(n.split(":",1)[1]+".ogg")
            if not path.is_file(): raise SystemExit("Missing "+str(path))
            if path not in assets:
                assets.add(path)
                probe=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries","stream=codec_name,channels:format=duration","-of","json",str(path)],text=True))
                stream=probe["streams"][0]; duration=float(probe["format"]["duration"])
                if stream["codec_name"]!="vorbis" or stream["channels"]!=1 or not .03<duration<30: raise SystemExit("Bad audio "+str(path))
                fingerprint=hashlib.sha256(path.read_bytes()).hexdigest()
                if fingerprint in hashes: raise SystemExit("Duplicate encoded asset "+str(path))
                hashes.add(fingerprint)
        if key in base and base[key]!=spec:
            old=dict(base[key]); new=dict(spec); old.pop("subtitle",None); new.pop("subtitle",None)
            if old!=new: raise SystemExit("Conflict "+key)
        base[key]=spec
manifest.write_text(json.dumps(base,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
lang.write_text(json.dumps(loc,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
print("PREVIEW94 SOUND PASS",len(seen),"events",len(assets),"original mono Vorbis clips")
