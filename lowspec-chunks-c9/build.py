"""Build a standalone Fabric 26.3 mod from the local development classpath."""
from pathlib import Path
import json
import os
import hashlib
import subprocess
import zipfile
import tempfile

here = Path(__file__).resolve().parent
src = here / 'src/main'
jdk = Path(os.environ.get("JAVA_HOME",r"C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot")) / 'bin'
javac = jdk / ('javac.exe' if os.name=='nt' else 'javac')
output = here / 'build/libs'


def classpath():
    if os.environ.get('MC26_CLASSPATH'):
        return os.environ['MC26_CLASSPATH']
    config = here.parent / 'build/alpha-client-launch.json'
    entries = json.loads(config.read_text(encoding='utf-8-sig'))['classpath'].split(os.pathsep)
    return os.pathsep.join(e for e in entries if e.lower().endswith('.jar') and 'everterra-' not in Path(e).name.lower())


def compile_java(sources, dest, extra=()):
    dest.mkdir(parents=True)
    args = ['-proc:none','--release','25','-encoding','UTF-8','-cp',os.pathsep.join([classpath(), *map(str,extra)]),'-d',str(dest)]
    argfile = dest.parent / 'compile.args'
    argfile.write_text('\n'.join(json.dumps(str(x)) for x in [*args,*sorted(sources)]), encoding='utf8')
    subprocess.run([javac, '@'+str(argfile)], check=True)


def pack(classes, path, resources):
    with zipfile.ZipFile(path, 'w') as archive:
        for folder in (classes,resources):
            for f in sorted(folder.rglob('*')):
                if f.is_file():
                    entry=zipfile.ZipInfo(f.relative_to(folder).as_posix(), (2026,1,1,0,0,0))
                    archive.writestr(entry, f.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)


def build():
    output.mkdir(parents=True, exist_ok=True)
    version=json.loads((src/'resources/fabric.mod.json').read_text())['version']
    target=output / f'lowspec-chunks-{version}+mc26.3.jar'
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        classes=Path(tmp)/'classes'
        configured=os.environ.get("C9_COMPILE_CLASSPATH")
        extra=configured.split(os.pathsep) if configured else sorted((here.parent/'build/c9-verified-p25-g/modules').glob('*.jar'))
        if not extra:raise RuntimeError("Set C9_COMPILE_CLASSPATH to the six tested P144.25 modules (compile-only)")
        compile_java((src/'java').rglob('*.java'),classes,extra)
        jar=Path(tmp)/target.name
        pack(classes,jar,src/'resources')
        if target.exists() and target.read_bytes()!=jar.read_bytes():
            raise FileExistsError('Give a changed build a new version before packaging')
        if not target.exists():
            jar.replace(target)
    print(target,hashlib.sha256(target.read_bytes()).hexdigest())
    return target


if __name__=='__main__':
    build()
