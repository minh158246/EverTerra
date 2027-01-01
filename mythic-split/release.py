"""Pack tested standalone editions. The Fabric API is the exact native-test version.
No network access or source/save mutation. A release can be published only after the QA gate."""
import hashlib,json,zipfile,shutil,sys,re
from pathlib import Path
home=Path(__file__).resolve().parent
project=home.parent
tag=sys.argv[1]
assert re.fullmatch(r'dev[0-9]+',tag)
src=home/'build'/tag
native=project/'build/mythic-split'/tag
required={'client-explore2':'DUEL CLIENT PASS EXPLORE count=25 both=false',
          'client-both1':'DUEL CLIENT PASS EXPLORE count=25 both=true',
          'client-solo2':'DUEL CLIENT PASS',
          'client-dragon1':'DUEL CLIENT PASS NIDHOGG'}
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def check():
    for run,marker in required.items():
        log=(native/run/'stdout.txt').read_text(errors='replace')
        assert marker in log and 'Stopping!' in log and 'Saving worlds' in log,run
        assert not any(x in log for x in ('OutOfMemoryError','EXCEPTION_ACCESS_VIOLATION','Game crashed!','Mixin apply failed')),run
        for path in (native/run/'mods').glob('everterra-*.jar'):
            assert sha(path)==sha(src/path.name),path
    assert 'DUEL SUPPLY AND THREE SANCTUARY ALTARS PASS' in (native/'client-solo2/stdout.txt').read_text(errors='replace')
    solo=(native/'client-solo2/stdout.txt').read_text(errors='replace')
    for marker in ['DUEL ACTUAL ARENA + MINI BOSS PASS zeus','DUEL ACTUAL ARENA + MINI BOSS PASS poseidon','DUEL ACTUAL ARENA + MINI BOSS PASS hades','DUEL CHRONOS PUZZLE + trophy PASS','DUEL Chaos PASS']:
        assert marker in solo,marker
    dragon=(native/'client-dragon1/stdout.txt').read_text(errors='replace')
    assert all(k in dragon for k in ('ABYSS survival ritual + slam PASS','ABYSS phase 2','ABYSS phase 3','ABYSS interrupted last root'))
    print('NATIVE QA GATE PASS',flush=True)
check()
out=src/'release'
out.mkdir(exist_ok=False)
boss=src/f'everterra-bosses-{tag}+mc26.3.jar'
structures=src/f'everterra-structures-{tag}+mc26.3.jar'
api=next((Path.home()/'.gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api/fabric-api/0.166.0+26.3').rglob('fabric-api-0.166.0+26.3.jar'))
assert sha(api)=='7d044e7ab67650257f8a3853aa1e94c6c04ed652cd150a0a88926ef71ae51a7b'
with zipfile.ZipFile(api) as z:license=z.read('LICENSE-fabric-api')
for j in (boss,structures,api):shutil.copy2(j,out/j.name)
note=home/'README.md'
qa=home/'QA.md'
for doc in (note,qa):shutil.copy2(doc,out/doc.name)
for kind,files in [('Bosses',[boss,api]),('Structures',[structures,api]),('Mythic-Split',[boss,structures,api])]:
    pack=out/f'EverTerra-{kind}-{tag}-FULL-INSTALL.zip'
    install=f"EverTerra {kind} {tag} - Minecraft 26.3 / Fabric Loader 0.20.1+ / Java 25\n\nGiải nén ZIP và sao chép toàn bộ JAR trong mods/ sang thư mục mods của instance Fabric mới.\nKhông cho cả ZIP vào mods. Không dùng cùng bộ EverTerra C9/Core/Mythology cũ hoặc Root Abyss add-on.\nKhông mở save cũ; tạo world Minecraft thường mới. Không cần Height Engine, GeckoLib hay mod tối ưu.\n\nCài bắt buộc:\n"+'\n'.join('- '+f.name for f in files)+"\n\nXem README.md để biết lệnh vào đấu trường và công trình.\n"
    hashes=''.join(f'{sha(f)}  {f.name}\n' for f in files)
    with zipfile.ZipFile(pack,'x',compression=zipfile.ZIP_STORED) as z:
        for f in files:z.write(f,'mods/'+f.name)
        z.writestr('INSTALL-VI.txt',install)
        z.writestr('SHA256.txt',hashes)
        z.writestr('LICENSE-fabric-api.txt',license)
        z.writestr('README.md',note.read_bytes())
        z.writestr('QA.md',qa.read_bytes())
    with zipfile.ZipFile(pack) as z:
        for f in files:assert hashlib.sha256(z.read('mods/'+f.name)).hexdigest()==sha(f)
        ids=[json.loads(zipfile.ZipFile(f).read('fabric.mod.json'))['id'] for f in files]
        assert len(ids)==len(set(ids))
    print(pack.name,pack.stat().st_size,sha(pack),flush=True)
(out/'SHA256.txt').write_text(''.join(f'{sha(f)}  {f.name}\n' for f in sorted(out.iterdir()) if f.is_file()),encoding='utf8')
print('RELEASE PACKS VERIFIED',out,flush=True)
