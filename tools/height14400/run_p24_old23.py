"""Upgrade and reopen a clone of the verified artist P144.23 native client fixture."""
from pathlib import Path
import hashlib, os, re, shutil, sys
import c9, verified_c9 as verified

if len(sys.argv)!=3 or not re.fullmatch('[a-z0-9-]+',sys.argv[2]): raise SystemExit('run_p24_old23.py <verified-set> <fresh-label>')
mods=verified.verify(Path(sys.argv[1]).resolve())
source=c9.project/'build/c9-p144.23/client-art23b-gallery'
assert 'C9 ART NATIVE PASS' in (source/'stdout.txt').read_text(errors='replace')
assert c9.digest(next((source/'mods').glob('everterra-c9*.jar')))=='16428494203a736dd4478cac7bc22c783cea74b8df319c956c93aadef17801f9'
world=source/'saves/Nine Heavens P144 isolated'
assert world.is_dir()
original=c9.digest(world/'level.dat')
c9.root=c9.project/'build'/('c9-verified-'+sys.argv[2]);c9.root.mkdir(exist_ok=False)
c9.out=c9.root/'modules';c9.out.mkdir();verified.stage(mods,c9.out)
c9.base=';'.join(map(str,c9.out.glob('*.jar')))
dest=c9.root/'qa-native';dest.mkdir();(dest/'mods').mkdir()
fixture=c9.project/'build/c9-verified-bearer24g-asura/qa-native'
for file in ['eula.txt','everterra-height14400.profile','server.properties']:shutil.copyfile(fixture/file,dest/file)
shutil.copytree(fixture/'config',dest/'config');shutil.copytree(world,dest/'world_c9_test')
c9.compile_to(c9.root/'test',sorted((c9.src/'test').glob('*.java')));c9.jar(c9.root/'audit.jar',c9.root/'test')
os.environ.update(C9_OLD_P23='true',C9_EXPEDITION_ONLY='false',C9_NATIVE_ECO_ONLY='false',C9_OLD_P21='false',C9_BEARER_TEST='false')
for first in [True,False]:
    os.environ['C9_OLD_P23_FIRST']=str(first).lower()
    c9.server('native',True)
    log=dest/'reload.log';assert 'C9 OLD P23 BORDER PASS' in log.read_text(errors='replace')
    shutil.copyfile(log,dest/('migration-first.log' if first else 'migration-reopen.log'))
assert c9.digest(world/'level.dat')==original
print('P144.23 exact native fixture cloned; border and reopen PASS; original unchanged',original)
