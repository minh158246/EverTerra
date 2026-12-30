"""Package P144.14 only after matching native receipts, never touch playable saves."""
from pathlib import Path
import json,hashlib,zipfile,shutil
root=Path(__file__).resolve().parents[2]; b=root/'build/c9-p144.14'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
mods=sorted((b/'modules').glob('*.jar')); manifest={p.name:sha(p) for p in mods}
assert len(mods)==6
assert (b/'SHA256.txt').read_text()==''.join(h+'  '+n+'\n' for n,h in manifest.items())
def verify(dir,subset=None):
    for n,h in manifest.items():
        if subset and not subset(n):continue
        assert sha(dir/'mods'/n)==h,(dir,n)
def log(p,tokens):
    s=p.read_text(encoding='utf8',errors='replace')
    for token in tokens:assert token in s,(p,token)
    assert 'C9 FAIL' not in s and 'OutOfMemoryError' not in s
    return s
proof=[]
for mode in ['create','reload']:
    d=b/'qa-final';verify(d)
    s=log(d/(mode+'.log'),['C9 AUDIT PASS '+mode,'C9 BOSS MATERIAL RECIPE PASS titan_heart','C9 BOSS MATERIAL RECIPE PASS chaos_core','Stopping server'])
    assert s.count('C9 LOOT PASS realm=')==19 and s.count('C9 SANCTUARY PASS')==3 and s.count('C9 MINE PASS realm=')==11
    proof.extend(l for l in s.splitlines() if 'C9 LOOT PASS' in l or 'C9 MINE PASS' in l or 'C9 SANCTUARY PASS' in l or 'C9 BOSS MATERIAL RECIPE PASS' in l or 'C9 AUDIT PASS' in l)
    d=b/'qa-regression';verify(d)
    s=log(d/(mode+'.log'),['C9 AUDIT PASS '+mode,'C9 VAULT PASS','C9 PATH PASS','C9 MULTI PASS','C9 SITE PASS GREAT','Stopping server'])
    proof.extend(l for l in s.splitlines() if 'C9 VAULT PASS' in l or 'C9 PATH PASS' in l or 'C9 MULTI PASS' in l or 'C9 AUDIT PASS' in l)
cv=b/'client-progression';verify(cv)
v=log(cv/'logs/latest.log',['C9 PROGRESSION VISUAL PASS'])
pics=sorted(cv.glob('progression-*.png'));assert len(pics)>=9
hz=b/'heavenstorm-native-b';verify(hz)
h=log(hz/'logs/latest.log',['HEAVENSTORM ZEUS PASS','PROGRESSION NATIVE WEAR PASS','ALPHA PASS heavenstorm-zeus'])
wearpics=sorted(hz.glob('wear-*.png'));assert len(wearpics)==3
proof.extend(l for l in v.splitlines() if 'PROGRESSION VISUAL PASS' in l)
proof.extend(l for l in h.splitlines() if 'HEAVENSTORM ZEUS PASS' in l or 'PROGRESSION NATIVE WEAR PASS' in l or 'ALPHA PASS heavenstorm-zeus' in l)
report=b/'P144.14-Native-QA.txt'
report.write_text('Exact module SHA256 verified against both test profiles. OpenGL only; no multiplayer/shader claim. Native game tests used isolated worlds, not user saves. C9 loot 19 distinct affinity caches, 11 mine samples, 3 altars and 2 recipes create/reload; 6 seeds x 3 radii deterministic placement survey; root trial real mob. Art inventory and held/worn sampled screenshots. Initial four-module Heavenstorm fixture rejected the Nine Heavens dimension registry without Height Engine; corrected test uses six modules. Largest observed client server-behind warning during forced teleport was 22.035s (not average load time).\n\n'+'\n'.join(proof)+'\n',encoding='utf8')
readme=b/'README-VI.txt'
readme.write_text('''EVERTERRA P144.14 - PROGRESSION
Minecraft 26.3 / Fabric Loader 0.20.1 / Java 25 / Fabric API 0.166.0+26.3
1. Sao lưu instance Cửu Thiên. Tạo world mới preset Nine Heavens để có loot/mỏ ở chunk mới.
2. Thay 4 module P132 cũ bằng 4 module P132.1 trong thư mục mods của gói; thay C9 cũ bằng P144.14. Height Engine 1.0.0 giữ nguyên. Không dùng hai bản cùng lúc.
3. Cài Fabric API; Trinkets là tùy chọn cho hệ phụ kiện (khuyên dùng như trước). Không cần flag JVM chiều cao thủ công.
4. /c9 resources <0-9> xem tài nguyên, /c9 locate site <id> great (OP) tìm công trình. Dùng Compass và Sigil trong Survival.
5. Bắt đầu render distance 2 trên máy Iris Xe. Mỏ/rương mới có trên chunk sinh mới; không tự chuyển save cũ. Boss/vũ khí và cổng vanilla không đổi. Không dùng Height14400 monolithic.
6. Xem sổ tay và atlas seed42 kèm theo; tọa độ không áp dụng mọi seed.
''',encoding='utf8')
pkg=b/'EverTerra-P144.14-Full-6Mods.zip'
with zipfile.ZipFile(pkg,'w',zipfile.ZIP_STORED) as z:
    for p in mods:z.write(p,'mods/'+p.name)
    for p in [report,readme,b/'SHA256.txt',b/'EverTerra-P144.14-Progression.md',b/'C9-Resource-Atlas-Seed42.csv',b/'progression-distribution-survey.txt',b/'module-changes.json']:
        z.write(p,p.name)
    for p in pics+wearpics:z.write(p,'qa/'+p.name)
    z.write(root/'build/progression-visual/changes-before-after.png','qa/changes-before-after.png')
with zipfile.ZipFile(pkg) as z:
    assert z.testzip() is None
    for n,h in manifest.items():assert hashlib.sha256(z.read('mods/'+n)).hexdigest()==h
src=b/'EverTerra-P144.14-Source-Checkpoint.zip'
paths=[p for p in (root/'src/c9').rglob('*') if p.is_file()]
paths.extend(root/x['path'] for x in json.loads((root/'build/progression-visual/manifest.json').read_text()) if x['path'].startswith('src/main/'))
paths.extend(root/x for x in [
'src/main/java/com/everterra/next/mining/HeavenstormWorld.java',
'src/client/resources/assets/everterra_next/lang/en_us.json',
'src/main/resources/data/everterra_next/recipe/standalone_titan_heart.json',
'src/main/resources/data/everterra_next/recipe/standalone_chaos_core.json',
'src/main/resources/data/everterra_next/loot_table/chests/olympus_chronos.json',
'src/main/resources/data/everterra_next/loot_table/chests/olympus_cronus.json',
'src/main/resources/data/everterra_next/loot_table/chests/olympus_chaos.json',
'tools/art/build_p14413.py','tools/art/build_p14414.py','tools/art/progression_visual.py',
'tools/art/run_p14413_heavenstorm.ps1','tools/height14400/c9.py','tools/height14400/run-c9-client.ps1',
'tools/alpha/heavenstorm-zeus/AlphaClientTest.java','tools/art/package_p14414.py',
'build/progression-visual/manifest.json','C9_ARCHITECTURE_SOURCES.md'])
with zipfile.ZipFile(src,'w',zipfile.ZIP_DEFLATED) as z:
    for p in sorted(set(paths)):z.write(p,p.relative_to(root).as_posix())
    for p in [report,readme,b/'SHA256.txt',b/'EverTerra-P144.14-Progression.md',b/'C9-Resource-Atlas-Seed42.csv',b/'progression-distribution-survey.txt',b/'module-changes.json']:z.write(p,p.name)
with zipfile.ZipFile(src) as z:assert z.testzip() is None
checkpoint=root/'playable/P144.14-progression-checkpoint';checkpoint.mkdir(exist_ok=True,parents=True)
shutil.copy2(src,checkpoint/src.name);shutil.copy2(report,checkpoint/report.name);shutil.copy2(readme,checkpoint/readme.name)
shutil.copy2(b/'SHA256.txt',checkpoint/'SHA256.txt');shutil.copytree(b/'modules',checkpoint/'modules',dirs_exist_ok=True)
print('PACKAGE PASS',pkg.name,pkg.stat().st_size,sha(pkg))
print('SOURCE PASS',src.name,src.stat().st_size,sha(src))
