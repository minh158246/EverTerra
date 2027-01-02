import sys,os,json,subprocess
from build_wolf import home,root,compile_java
from build import classpath,jdk
tag=sys.argv[1];dest=root/'build/fenrir'/tag/'patternprobe';dest.mkdir(parents=True,exist_ok=False)
jar=home/'build'/tag/f'fenrir-solo-{tag}+mc26.3.jar'
compile_java([home/'test/PatternProbe.java'],dest/'classes',[jar])
args=['-cp',os.pathsep.join([str(dest/'classes'),str(jar),classpath()]),'wolf.PatternProbe']
f=dest/'test.args';f.write_text('\n'.join(json.dumps(a) for a in args),encoding='utf8')
r=subprocess.run([jdk/'java.exe','@'+str(f)],capture_output=True,text=True)
(dest/'test.log').write_text(r.stdout+'\n'+r.stderr,encoding='utf8');print(r.stdout,r.stderr,flush=True)
if r.returncode:raise RuntimeError('pattern')

