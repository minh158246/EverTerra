from pathlib import Path
import subprocess,json,hashlib,urllib.request,urllib.parse,urllib.error,time,zipfile
root=Path.cwd();out=root/'build/c9-mythic-realms-dev1/release';repo='minh158246/EverTerra'
tag='v1.0.0-c9-preview.144.25-mythic-realms.dev1';api='https://api.github.com/repos/'+repo
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
commit=subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip()
remote=subprocess.check_output(['git','ls-remote','origin','refs/heads/main'],text=True).split()[0]
assert remote==commit,'Push scoped verified commit first'
qa=out/'C9_MYTHIC_REALMS_QA.md'
assert qa.exists()
log=(root/'build/c9-mythic-realms-dev1/client-travel1/stdout.txt').read_text(errors='replace')
assert 'MYTHIC REALMS CLIENT PASS' in log and 'Stopping!' in log
log=(root/'build/c9-mythic-realms-dev1/client-vanilla3/stdout.txt').read_text(errors='replace')
assert log.count('MYTHIC STRUCTURE ')==25 and log.count('MYTHIC BOSS ')==5
files={p.name:p for p in out.iterdir() if p.is_file() and p.name!='github-release-receipt.json'}
jarfiles=sorted(p for p in files.values() if p.suffix=='.jar')
assert len(jarfiles)==8
bundle='EverTerra-C9-P144.25-MythicRealms-dev1-FULL-INSTALL.zip'
with zipfile.ZipFile(files[bundle]) as z:
 for p in jarfiles:assert hashlib.sha256(z.read('mods/'+p.name)).hexdigest()==sha(p)
credential=subprocess.run(['git','credential','fill'],input='protocol=https\nhost=github.com\n\n',text=True,stdout=subprocess.PIPE,stderr=subprocess.PIPE,check=True)
secret=dict(x.split('=',1) for x in credential.stdout.splitlines() if '=' in x);token=secret['password']
pub={'User-Agent':'EverTerraRelease','Accept':'application/vnd.github+json','X-GitHub-Api-Version':'2022-11-28'}
def call(url,method='GET',payload=None,ctype='application/json',auth=True):
 headers=dict(pub)
 if auth:headers['Authorization']='Bearer '+token
 if payload is not None:
  if not isinstance(payload,bytes):payload=json.dumps(payload,ensure_ascii=False).encode()
  headers['Content-Type']=ctype
 req=urllib.request.Request(url,data=payload,headers=headers,method=method)
 with urllib.request.urlopen(req,timeout=240) as r:return json.load(r)
download='https://github.com/'+repo+'/releases/download/'+tag+'/'
body=f"""## Cửu Thiên — Mythic Realms dev1
[**Tải FULL-INSTALL (8 JAR)**]({download}{bundle})
Minecraft Java 26.3 / Java 25 / Fabric Loader 0.20.1+ / Fabric API 0.166.0+26.3. Giải nén ZIP; chép các JAR trong mods/ vào instance thử riêng. Không cài đồng thời các JAR C9 cũ, Mythic Split standalone, Height Engine khác. Không cần thay JVM argument. Tạo world Nine Heavens mới. World cũ không tự chuyển công trình; sao lưu trước khi đổi mod.

### Danh sách JAR trong gói
"""+'\n'.join('- '+p.name+(' (Root Abyss, để có Níðhöggr)' if 'root-abyss' in p.name else '') for p in jarfiles)+f"""

### Bố trí
- Nether Root: Níðhöggr giữ nguyên, Hvergelmir Hall.
- Layer 1 Underworld: Hades, Elysium và Tartarus.
- Layer 2 Midgard: Avalon, Mimir Well.
- Layer 5 Penglai: ba thánh địa và năm công trình gốc.
- Layer 6 Olympus: Zeus, Poseidon, đền Chronos riêng, năm đền khám phá.
- Layer 9 Crown: Urd Shrine; Heart chọn Primordial Void.
- Primordial Void: đấu trường riêng Chaos tại Y 14160, trên tầng 9.

Đây là preview. Native 25/25 rương và loot, 5 vị trí boss, Crystal Heart Crown–Chaos–Crown trong Survival đã xác minh. Không thay model, kỹ năng, file Mythology. Xem báo cáo QA để biết các giới hạn và kết quả nghi lễ.
[Hướng dẫn]({download}C9_MYTHIC_REALMS_VI.md) · [Native QA]({download}C9_MYTHIC_REALMS_QA.md) · [Rollback SaveFix1](https://github.com/{repo}/releases/tag/v1.0.0-c9-preview.144.25-savefix.1).
"""
try:r=call(api+'/releases/tags/'+tag)
except urllib.error.HTTPError as e:
 if e.code!=404:raise
 r=call(api+'/releases','POST',dict(tag_name=tag,target_commitish=commit,name='EverTerra C9 P144.25 - Mythic Realms dev1',body=body,draft=True,prerelease=True,make_latest='false',generate_release_notes=False))
rid=r['id']
assert r['draft'] and r['target_commitish']==commit
seen={a['name']:a for a in r['assets']}
for n,p in files.items():
 if n in seen:
  a=seen[n];assert a['size']==p.stat().st_size and a.get('digest')=='sha256:'+sha(p),n
  continue
 url='https://uploads.github.com/repos/'+repo+f'/releases/{rid}/assets?'+urllib.parse.urlencode({'name':n})
 a=call(url,'POST',p.read_bytes(),'application/octet-stream' if p.suffix in ('.jar','.zip') else 'text/plain')
 assert a['size']==p.stat().st_size and a['state']=='uploaded' and (not a.get('digest') or a['digest']=='sha256:'+sha(p))
 print('UPLOADED',n,p.stat().st_size,flush=True)
r=call(api+f'/releases/{rid}','PATCH',dict(draft=False,prerelease=True,make_latest='false'))
assert r['prerelease'] and not r['draft']
public=call(api+'/releases/tags/'+tag+'?nocache='+str(time.time_ns()),auth=False)
assert public['id']==rid and set(a['name'] for a in public['assets'])==set(files)
for asset in public['assets']:
 h=hashlib.sha256()
 with urllib.request.urlopen(urllib.request.Request(asset['browser_download_url'],headers=pub),timeout=240) as r:
  while chunk:=r.read(1024*1024):h.update(chunk)
 assert h.hexdigest()==sha(files[asset['name']]),asset['name']
 print('PUBLIC SHA PASS',asset['name'],flush=True)
(out/'github-release-receipt.json').write_text(json.dumps(dict(tag=tag,commit=commit,url=public['html_url'],assets=[dict(name=a['name'],sha256=sha(files[a['name']]),url=a['browser_download_url']) for a in public['assets']]),indent=2),encoding='utf8')
print('PUBLIC VERIFIED',public['html_url'],flush=True)
