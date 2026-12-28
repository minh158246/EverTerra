"""Reproduce the exact source overlay procedure for Preview116.
The verified local Preview115 monolith and tools/alpha launch classpath are inputs.
For a clean repo without the original binary, use the normal Gradle build.
"""
from pathlib import Path
import sys,json,zipfile,hashlib,subprocess
root=Path(__file__).resolve().parents[2]
base=root/'playable/everterra-next-1.0.0-preview-115-region-scale.jar'
expected='712f71081720c71eb735cd7f9acad8693c4bad402a2487cdf6df449e97a1f44d'
assert hashlib.sha256(base.read_bytes()).hexdigest()==expected, 'Use the verified Preview115 monolith'
work=root/'build/preview116-olympus-scatter';classes=work/'rebuild-classes';classes.mkdir(parents=True,exist_ok=True)
jdk=Path(sys.argv[1])/'bin' if len(sys.argv)>1 else Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin')
launch=json.loads((root/'build/alpha-client-launch.json').read_text(encoding='utf-8-sig'))
parts=[x for x in launch['classpath'].split(';') if not x.lower().startswith(str(root/'build').lower())]
cp=';'.join([str(base)]+parts+[str(root/'build/preview28-test-deps/trinkets-4.2.1+26.3.jar')])
names=['OlympusRegion','OlympusTemples','OlympusBiomeSearch']
files=[root/'src/main/java/com/everterra/next/worldgen'/f'{x}.java' for x in names]
args=work/'rebuild-javac.args';args.write_text('\n'.join(json.dumps(str(x)) for x in ['-cp',cp,'-d',classes]+files),encoding='utf-8')
subprocess.run([str(jdk/'javac.exe'),'@'+str(args)],check=True)
keys={f'com/everterra/next/worldgen/{x}' for x in names}
delta={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class') if any(p.relative_to(classes).as_posix()==k+'.class' or p.relative_to(classes).as_posix().startswith(k+'$') for k in keys)}
out=work/'everterra-next-1.0.0-preview-116-rebuilt.jar'
with zipfile.ZipFile(base) as old,zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as new:
 meta=json.loads(old.read('fabric.mod.json'));meta['version']='1.0.0-preview.116';delta['fabric.mod.json']=(json.dumps(meta,indent=2)+'\n').encode()
 for e in old.infolist():
  if e.filename in delta:new.writestr(e,delta.pop(e.filename))
  elif any(e.filename==k+'.class' or e.filename.startswith(k+'$') and e.filename.endswith('.class') for k in keys):continue
  else:new.writestr(e,old.read(e.filename))
 for n,v in delta.items():new.writestr(n,v)
with zipfile.ZipFile(out) as z:assert z.testzip() is None
print(out,hashlib.sha256(out.read_bytes()).hexdigest())
subprocess.run([sys.executable,str(root/'tools/modules/package_modules.py'),str(out),str(work/'modules-rebuilt')],check=True)
