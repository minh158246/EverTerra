import sys,os,json,subprocess
from pathlib import Path
from build_wolf import home,root,compile_java
from build import classpath,jdk
tag=sys.argv[1];dest=root/'build/fenrir'/tag/'footslip';dest.mkdir(parents=True,exist_ok=False)
new=home/'build'/tag/f'fenrir-solo-{tag}+mc26.3.jar'
old=home/'build/alpha15/fenrir-solo-alpha15+mc26.3.jar'
compile_java([home/'test/FootSlipProbe.java'],dest/'classes',[new])
for name,jar in [('old',old),('new',new)]:
    args=['-cp',os.pathsep.join([str(dest/'classes'),str(jar),classpath()]),'wolf.FootSlipProbe',name]
    f=dest/(name+'.args');f.write_text('\n'.join(json.dumps(a) for a in args),encoding='utf8')
    r=subprocess.run([jdk/'java.exe','@'+str(f)],capture_output=True,text=True)
    (dest/(name+'.log')).write_text(r.stdout+'\n'+r.stderr,encoding='utf8')
    print(r.stdout,r.stderr,flush=True)
    if r.returncode:raise RuntimeError(name)
