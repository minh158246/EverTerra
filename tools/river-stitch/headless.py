from pathlib import Path
import sys,json,shutil
project=Path(__file__).resolve().parents[2]
base=project/'build/river-stitch-dev4'
tag=sys.argv[1];seed=int(sys.argv[2])
sys.path.insert(0,str(project/'lowspec-chunks'))
from build import compile_java,pack
sys.path.insert(0,str(project/'tools/height14400'))
import c9
c9.root=base/tag/f'server-{seed}';c9.root.mkdir(parents=True,exist_ok=False)
c9.out=c9.root/'modules';c9.out.mkdir()
files=sorted((base/tag/'release').glob('*.jar'))
for f in files:shutil.copy2(f,c9.out/f.name)
compile_java([Path(__file__).resolve().parent/'RiverServer.java'],c9.root/'checks',files)
res=c9.root/'testres';res.mkdir()
(res/'fabric.mod.json').write_text(json.dumps(dict(schemaVersion=1,id='river_server_audit',version='1',environment='server',entrypoints={'server':['riverqa.RiverServer']})))
pack(c9.root/'checks',c9.root/'audit.jar',res)
c9.server('river',False,seed=seed)
