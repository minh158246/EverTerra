"""Reload a copy of our own P144.21 J server fixture on a newer C9 candidate.
Never access a player's actual saves. Keep the original fixture untouched."""
from pathlib import Path
import shutil, sys, os
import c9
import verified_c9 as verified

def main():
    if len(sys.argv)!=3:raise SystemExit("run_p22_oldsave.py <verified-set> <new-label>")
    mods=verified.verify(Path(sys.argv[1]).resolve())
    label=sys.argv[2]
    if not __import__('re').fullmatch('[a-z0-9-]+',label):raise ValueError('fresh label')
    c9.root=c9.project/'build'/('c9-verified-'+label)
    c9.root.mkdir(exist_ok=False)
    c9.out=c9.root/'modules';c9.out.mkdir();verified.stage(mods,c9.out)
    c9.base=';'.join(str(p) for p in c9.out.glob('*.jar'))
    old=c9.project/'build/c9-verified-server21j/qa-native'
    assert 'C9 AUDIT PASS reload' in (old/'reload.log').read_text(errors='replace')
    new=c9.root/'qa-native';new.mkdir()
    for n in ('world_c9_test','config'):
        shutil.copytree(old/n,new/n)
    for n in ('eula.txt','everterra-height14400.profile','server.properties'):
        shutil.copyfile(old/n,new/n)
    (new/'mods').mkdir()
    c9.compile_to(c9.root/'test',sorted((c9.src/'test').glob('*.java')))
    c9.jar(c9.root/'audit.jar',c9.root/'test')
    os.environ['C9_OLD_P21']='true'
    c9.server('native',True)
    assert 'C9 OLD P21 STAMP PASS' in (new/'reload.log').read_text(errors='replace')
    print('Actual P21 fixture reload PASS; source fixture not edited.')
if __name__=='__main__':main()
