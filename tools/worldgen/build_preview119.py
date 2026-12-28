from pathlib import Path
import subprocess,json,zipfile,os,hashlib,sys
SERVER='--server-only' in sys.argv
R=Path.cwd(); OUT=R/('build/preview119-rebuild-server' if SERVER else 'build/preview119-rebuild'); OUT.mkdir(parents=True,exist_ok=False); CL=OUT/'classes'; CL.mkdir()
BASE=R/'playable/everterra-next-1.0.0-preview-118-olympian-motion.jar'
cp=[str(CL),str(BASE)]+[p for p in json.loads((R/'build/alpha-client-launch.json').read_text())['classpath'].split(';') if not p.lower().startswith(str(R/'build').lower())]
cp.append(str(R/'build/preview28-test-deps/trinkets-4.2.1+26.3.jar'))
changed=sorted(set(subprocess.check_output(['git','diff','--name-only','-z','c8bf24681f186a5b00522206f5a5c9ba5b17e5d7','--']).decode().strip('\0').split('\0')+subprocess.check_output(['git','ls-files','-o','--exclude-standard','-z']).decode().strip('\0').split('\0'))-{''})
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
    meta=json.loads(source.read('fabric.mod.json'));meta['version']='1.0.0-preview.119'
    overlay['fabric.mod.json']=(json.dumps(meta,indent=2)+'\n').encode()
    jar=OUT/'everterra-next-1.0.0-preview-119-artemis-awakening.jar'
    changed_tops={n.split('$')[0].removesuffix('.class') for n in overlay if n.endswith('.class')}
    with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,compresslevel=5) as z:
        for n in source.namelist():
            if n in overlay or (n.endswith('.class') and n.split('$')[0].removesuffix('.class') in changed_tops):continue
            z.writestr(n,source.read(n))
        for n,b in overlay.items():z.writestr(n,b)
    with zipfile.ZipFile(jar) as z: assert z.testzip() is None
print('PASS overlay',len(overlay),jar,flush=True)
subprocess.run(['python','tools/modules/package_modules.py',str(jar),str(OUT/'modules')],check=True)
