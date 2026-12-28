from pathlib import Path
import subprocess,json,zipfile,os,hashlib,sys
SERVER='--server-only' in sys.argv
R=Path.cwd(); OUT=R/('build/preview118-server-qa' if SERVER else ('build/preview118-validated' if '--release' in sys.argv else 'build/preview118-sovereign' if '--sovereign' in sys.argv else 'build/preview118-final' if '--final' in sys.argv else 'build/preview118-integrated')); OUT.mkdir(parents=True,exist_ok=True); CL=OUT/'classes';CL.mkdir(exist_ok=True)
BASE=R/'playable/everterra-next-1.0.0-preview-117-olympian-rites.jar'
cp=[str(CL),str(BASE)]+[p for p in json.loads((R/'build/alpha-client-launch.json').read_text())['classpath'].split(';') if not p.lower().startswith(str(R/'build').lower())]
cp.append(str(R/'build/preview28-test-deps/trinkets-4.2.1+26.3.jar'))
changed=sorted(set(subprocess.check_output(['git','diff','--name-only','-z','aecf3aa6e732d896e53c4d0a699138a25eda5715','--']).decode().strip('\0').split('\0')+subprocess.check_output(['git','ls-files','-o','--exclude-standard','-z']).decode().strip('\0').split('\0'))-{''})
files=[R/p for p in changed if p.startswith(('src/main/java/',) if SERVER else ('src/main/java/','src/client/java/')) and p.endswith('.java')]
args=OUT/'javac.args';args.write_text('\n'.join(['-encoding','UTF-8','-proc:none','-classpath','"'+(';'.join(cp)).replace('\\','/')+'"','-d','"'+str(CL).replace('\\','/')+'"']+['"'+str(f).replace('\\','/')+'"' for f in files]),encoding='utf-8')
subprocess.run([r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin\javac.exe','@'+str(args)],check=True)
print('PASS compile',len(files),'server-only interim' if SERVER else 'integrated',flush=True)
overlay={str(p.relative_to(CL)).replace('\\','/'):p.read_bytes() for p in CL.rglob('*.class')}
for f in changed:
    if f.startswith(('src/main/resources/','src/client/resources/')):
        p=R/f; key=f.split('/resources/',1)[1]
        if p.is_file():
            b=p.read_bytes()
            if key.endswith('.png'):assert b[:8]==bytes.fromhex('89504e470d0a1a0a'),key
            if key.endswith('.json'):json.loads(b)
            overlay[key]=b
with zipfile.ZipFile(BASE) as source:
    meta=json.loads(source.read('fabric.mod.json'));meta['version']='1.0.0-preview.118'
    overlay['fabric.mod.json']=(json.dumps(meta,indent=2)+'\n').encode()
    jar=OUT/'everterra-next-1.0.0-preview-118-olympian-motion.jar'
    changed_tops={n.split('$')[0].removesuffix('.class') for n in overlay if n.endswith('.class')}
    with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,compresslevel=5) as z:
        for n in source.namelist():
            if n in overlay or (n.endswith('.class') and n.split('$')[0].removesuffix('.class') in changed_tops):continue
            z.writestr(n,source.read(n))
        for n,b in overlay.items():z.writestr(n,b)
    with zipfile.ZipFile(jar) as z: assert z.testzip() is None
print('PASS overlay',len(overlay),jar,flush=True)
subprocess.run(['python','tools/modules/package_modules.py',str(jar),str(OUT/'modules')],check=True)
