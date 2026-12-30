
"""Read-only audit of Art418 module family: direct resource references, sound mapping,
duplicate byte identity and decoded texture size. Conservative: absent literal != unused."""
from pathlib import Path
from collections import defaultdict,Counter
import hashlib,zipfile,json,struct,re,csv,math
ROOT=Path(__file__).resolve().parents[2];D=ROOT/'playable/Art418-integrated-checkpoint/mods';O=ROOT/'build/mythology-perf';O.mkdir(parents=True,exist_ok=True)
P=next(D.glob('*mythology*.jar'));sha=lambda b:hashlib.sha256(b).hexdigest();modules=list(D.glob('*.jar'))
refs=defaultdict(list);soundpaths=defaultdict(list);allassets={};classes=[];js=[];all_sources=[]
for m in modules:
 with zipfile.ZipFile(m) as z:
  for i in z.infolist():
   if i.filename.endswith('.class'):classes.append((m.name+'/'+i.filename,z.read(i)))
   elif i.filename.endswith('.json'):
    data=z.read(i);js.append((m.name+'/'+i.filename,data))
    if i.filename.endswith('/sounds.json'):
     for event,d in json.loads(data).items():
      for v in d.get('sounds',[]):
       path=v if isinstance(v,str) else v.get('name','')
       if isinstance(v,dict) and v.get('type')=='event':continue
       if ':' in path:
        ns,r=path.split(':',1);soundpaths['assets/'+ns+'/sounds/'+r+'.ogg'].append(event)
   if i.filename.startswith('assets/') and i.filename.endswith(('.png','.ogg','.json','.bin')):
    data=z.read(i)
    allassets[(m.name,i.filename)]=(i.compress_size,i.file_size,sha(data),data[:24])
for p in (ROOT/'src').rglob('*.java'):
 if 'test' not in p.parts:
  try:all_sources.append((p.relative_to(ROOT).as_posix(),p.read_bytes()))
  except OSError:pass
rows=[];groups=defaultdict(list)
for (mod,n),(comp,uncomp,hashv,head) in allassets.items():
 if n.endswith(('.png','.ogg','.bin')):groups[hashv].append((mod,n,comp))
 if mod!=P.name or not n.endswith(('.png','.ogg','.bin')):continue
 parts=n.split('/');sect=parts[2];sub='/'.join(parts[:4]);rel='/'.join(parts[3:]);stem=rel.rsplit('.',1)[0];bn=Path(stem).name
 # literal may be explicit extension path or identifier without 'textures/' prefix,
 # not sufficient to establish no dynamically constructed usages
 if n.endswith('.png'):needles=[('/'.join(parts[2:])).encode(),stem.encode()]
 elif n.endswith('.ogg'):needles=[stem.encode()]
 else:needles=[('/'.join(parts[2:])).encode(),stem.encode()]
 code=[p for p,b in classes if any(x in b for x in needles)]
 dat=[p for p,b in js if any(x in b for x in needles)]
 sources=[p for p,b in all_sources if any(x in b for x in needles)]
 w=h=rgba=0
 if head.startswith(b'\x89PNG'):
  w,h=struct.unpack('>II',head[16:24]);rgba=w*h*4
 mapped=soundpaths.get(n,[])
 rows.append({'path':n,'category':sect,'group':sub,'compressed':comp,'uncompressed':uncomp,'rgba':rgba,'width':w,'height':h,'sha':hashv,'code_refs':len(code),'json_refs':len(dat),'source_refs':len(sources),'sound_events':len(mapped),'class_examples':' | '.join(code[:4]),'json_examples':' | '.join(dat[:4]),'source_examples':' | '.join(sources[:4]),'sound_examples':' | '.join(mapped[:5])})
with (O/'asset-audit.csv').open('w',newline='',encoding='utf8') as f:
 wr=csv.DictWriter(f,fieldnames=list(rows[0]));wr.writeheader();wr.writerows(sorted(rows,key=lambda r:-r['compressed']))
dups=[v for v in groups.values() if len(v)>1 and any(x[0]==P.name for x in v)]
dups.sort(key=lambda v:-sum(x[2] for x in v[1:]))
with (O/'identical-assets.json').open('w',encoding='utf8') as f:json.dump(dups,f,indent=2)
M=1048576
print('classes',len(classes),'json',len(js),'production source',len(all_sources),'myth binary assets',len(rows))
print('literal-reference-free textures >= 100KiB:')
cands=[r for r in rows if r['category']=='textures' and r['compressed']>=102400 and not r['code_refs'] and not r['json_refs'] and not r['source_refs']]
for r in sorted(cands,key=lambda r:-r['compressed']):print(f"{r['compressed']/M:6.2f} MiB {r['width']}x{r['height']} {r['path']}")
print('candidate subtotal',len(cands),round(sum(r['compressed'] for r in cands)/M,2),'MiB, NOT proven unused')
print('largest textures direct references:')
for r in sorted([r for r in rows if r['category']=='textures'],key=lambda r:-r['compressed'])[:20]:
 print(f"{r['compressed']/M:6.2f} MiB {r['width']}x{r['height']} code={r['code_refs']} json={r['json_refs']} source={r['source_refs']} {r['path']} -> {(r['source_examples'] or r['class_examples'])[:180]}")
orph=[r for r in rows if r['category']=='sounds' and not r['sound_events']]
print('unmapped sound files',len(orph),round(sum(r['compressed'] for r in orph)/M,2),'MiB')
print('duplicate groups',len(dups),'theoretical redundant compressed bytes',round(sum(sum(x[2] for x in v)-max(x[2] for x in v) for v in dups)/M,2),'MiB (all module aliases, not automatic deletions)')
for v in dups[:12]:print('DUP',round(sum(x[2] for x in v[1:])/M,3),'MiB',[(x[1],x[0].split('-')[1]) for x in v])
print('unmapped sound examples',[(r['path'],r['compressed']) for r in sorted(orph,key=lambda r:-r['compressed'])[:12]])

