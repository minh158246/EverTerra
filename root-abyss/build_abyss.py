from pathlib import Path
import sys,json,shutil,hashlib,tempfile,subprocess
home=Path(__file__).resolve().parent
project=home.parent
sys.path[:0]=[str(project/'lowspec-chunks-c9'),str(project/'tools/height14400')]
from build import compile_java,pack,jdk
import verified_c9
base=project/'build/c9-verified-p25-g'
mods=sorted((base/'modules').glob('*.jar'))
output=home/'build'
def build(tag):
    verified_c9.verify(base)
    run=output/tag
    run.mkdir(parents=True,exist_ok=False)
    resources=run/'assets'
    shutil.copytree(home/'resources',resources)
    subprocess.run([sys.executable,home/'forge_assets.py',resources],check=True)
    subprocess.run([sys.executable,home/'legendary_art.py',resources],check=True)
    manifest=resources/'fabric.mod.json'
    manifest.write_text(manifest.read_text().replace('BUILD_TAG',tag))
    classes=run/'classes'
    compile_java((home/'java').rglob('*.java'),classes,mods)
    jar=run/f'everterra-root-abyss-0.1.0-{tag}+mc26.3.jar'
    pack(classes,jar,resources)
    print(jar,hashlib.sha256(jar.read_bytes()).hexdigest())
if __name__=='__main__':
    import re
    if not re.fullmatch('[a-z]+[0-9]+',sys.argv[1]):raise ValueError('Choose a new build label')
    build(sys.argv[1])
