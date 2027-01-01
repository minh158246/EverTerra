from pathlib import Path
import hashlib, json, zipfile, shutil
root=Path(__file__).resolve().parents[2];out=root/'build/c9-mythic-realms-dev1';rel=out/'release'
rel.mkdir(exist_ok=True)
files=sorted((out/'modules').glob('*.jar'))+[root/'root-abyss/build/alpha3/everterra-root-abyss-0.1.0-alpha3+mc26.3.jar',root/'mythic-split/build/dev4/release/fabric-api-0.166.0+26.3.jar']
assert len(files)==8
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
ids=[]
for p in files:
 with zipfile.ZipFile(p) as z:ids.append(json.loads(z.read('fabric.mod.json'))['id'])
 shutil.copy2(p,rel/p.name)
assert len(set(ids))==8
assert sha(files[-2])=='363b0148b8699a4b9193c6f4697494958c0849c8b16bee2387a6e05ef1b2f7cd'
assert sha(files[-1])=='7d044e7ab67650257f8a3853aa1e94c6c04ed652cd150a0a88926ef71ae51a7b'
checks=''.join(f'{sha(p)}  {p.name}\n' for p in files)
(rel/'SHA256.txt').write_text(checks,encoding='utf8')
guide=root/'C9_MYTHIC_REALMS_VI.md'
install="""EverTerra C9 Mythic Realms dev1
Minecraft Java 26.3, Java 25, Fabric Loader 0.20.1+, Fabric API 0.166.0+26.3.
Giải nén ZIP, chép 8 JAR trong mods/ vào instance thử riêng.
6 mod EverTerra C9 khớp + Fabric API, Root Abyss alpha3 đi kèm để có Níðhöggr.
Không trộn với C9 cũ, Height Engine khác, Bosses/Structures standalone dev4.
Không cần thay đổi đối số JVM. Cần tạo world mới với preset Nine Heavens.
Save cũ giữ cách bố trí cũ. Sao lưu trước khi đổi mod.
Đọc hướng dẫn và báo cáo QA trong gói. Sodium/LowSpec không bắt buộc.
"""
(rel/'INSTALL-VI.txt').write_text(install,encoding='utf8')
shutil.copy2(guide,rel/guide.name)
qa=root/'C9_MYTHIC_REALMS_QA.md'
if qa.exists():shutil.copy2(qa,rel/qa.name)
with zipfile.ZipFile(files[-1]) as z:license=z.read('LICENSE-fabric-api')
bundle=rel/'EverTerra-C9-P144.25-MythicRealms-dev1-FULL-INSTALL.zip'
with zipfile.ZipFile(bundle,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=3) as z:
 for p in files:z.write(p,'mods/'+p.name)
 for n in ['INSTALL-VI.txt','SHA256.txt',guide.name]+([qa.name] if qa.exists() else []):z.write(rel/n,n)
 z.writestr('LICENSE-fabric-api',license)
with zipfile.ZipFile(bundle) as z:
 assert z.testzip() is None
 for p in files:assert hashlib.sha256(z.read('mods/'+p.name)).hexdigest()==sha(p)
print("PACK SHA PASS",bundle,sha(bundle))
