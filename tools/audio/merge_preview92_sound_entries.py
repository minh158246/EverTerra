"""Merge independent original Preview92 sound manifests without losing existing cues.
Run from EverTerra root after all five generators complete. Idempotent; rejects conflicting IDs.
No external assets or music generation. Validates every local Ogg reference.
"""
from pathlib import Path
import json, sys, subprocess
from collections import Counter
R=Path('src/main/resources/assets/everterra_next'); L=Path('src/client/resources/assets/everterra_next/lang/en_us.json')
P=Path('tools/audio'); names=('boss','mythic','legendary','gate','world')
manifest=R/'sounds.json'; base=json.loads(manifest.read_text(encoding='utf-8-sig')); lang=json.loads(L.read_text(encoding='utf-8-sig')); counts={}; files=set(); seen={}
for group in names:
    f=P/f'preview92_{group}_entries.json'; entries=json.loads(f.read_text(encoding='utf-8-sig'))
    if not isinstance(entries,dict) or not entries: raise SystemExit(f'Invalid or empty manifest {f}')
    for event,spec in entries.items():
        if event in seen: raise SystemExit(f'Duplicate new event {event}: {seen[event]}, {group}')
        if not isinstance(spec,dict) or not spec.get('sounds'):raise SystemExit(f'No sounds for {event}')
        seen[event]=group; spec=dict(spec)
        for sample in spec['sounds']:
            n=sample if isinstance(sample,str) else sample['name']
            if n.startswith('everterra_next:'):
                name=n.split(':',1)[1]; audio=R/'sounds'/(name+'.ogg')
                if not audio.is_file() or audio.stat().st_size<100:raise SystemExit(f'Missing audio {audio}')
                files.add(audio)
        if 'subtitle' not in spec:
            # Preserve explicit semantic subtitles from generator fragments if supplied.
            # Otherwise each event receives a stable short English caption.
            key='subtitles.everterra_next.'+event; spec['subtitle']=key
            label=event.replace('.',' ').replace('_',' ').strip()
            lang[key]=' '.join(w.capitalize() for w in label.split())
        if event in base and base[event]!=spec:
            old=dict(base[event]); old.pop('subtitle',None); new=dict(spec);new.pop('subtitle',None)
            if old!=new: raise SystemExit(f'Conflicting pre-existing event {event}; inspect before replacing')
        base[event]=spec
    counts[group]=len(entries)
manifest.write_text(json.dumps(base,indent=2,ensure_ascii=False)+'\n',encoding='utf-8')
L.write_text(json.dumps(lang,indent=2,ensure_ascii=False)+'\n',encoding='utf-8')
print('MERGED AUDIO',counts,'new IDs',len(seen),'manifest IDs',len(base),'files',len(files),'bytes',sum(f.stat().st_size for f in files))
if '--probe' in sys.argv:
    for f in sorted(files):
        p=subprocess.run(['ffprobe','-v','error','-select_streams','a:0','-show_entries','stream=codec_name,channels,sample_rate:format=duration','-of','json',str(f)],capture_output=True,text=True,check=True)
        a=json.loads(p.stdout); s=a['streams'][0]; d=float(a['format']['duration']);
        if s['codec_name']!='vorbis' or s['channels']!=1 or not 0.03<=d<=30:raise SystemExit(f'Invalid audio format {f}: {s}, duration {d}')
    print('FFPROBE PASS',len(files),'mono Vorbis files')
