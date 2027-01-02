from pathlib import Path
import sys,subprocess,zipfile,os,json,hashlib,re,shutil
home=Path(__file__).resolve().parent
root=home.parent
sys.path.insert(0,str(root/'lowspec-chunks'))
from build import compile_java,pack
base=root/'build/c9-verified-p25-g/modules'
boss=root/'mythic-split/build/dev4/everterra-bosses-dev4+mc26.3.jar'
def build(tag):
    assert re.fullmatch('[a-z]+[0-9]+',tag)
    dest=home/'build'/tag
    dest.mkdir(parents=True,exist_ok=False)
    art=dest/'resources'
    subprocess.run([sys.executable,home/'arts.py',art],check=True)
    subprocess.run([sys.executable,home/'gear_art.py',art],check=True)
    # Keep script-generated Ogg IDs and server registry entrypoints in sync.
    cues=re.search(r'for\(String cue:"([^"]+)"\.split', (home/'java/WolfMod.java').read_text(encoding='utf8')).group(1).split()
    skills=re.findall(r'^    ([A-Z_]+)\(', (home/'java/Move.java').read_text(encoding='utf8'),re.M)[1:16]
    expected=set(cues)|{skill.lower()+'_'+stage for skill in skills for stage in ('wind','strike','impact','echo')}
    actual=set(json.loads((art/'assets/fenrir/sounds.json').read_text(encoding='utf8')))
    assert actual==expected, f"Unregistered sounds {actual-expected}; missing assets {expected-actual}"
    print("Sound registration manifest PASS",len(actual))

    for ver in ['solo','c9']:
        work=dest/ver
        res=work/'res'
        shutil.copytree(art,res)
        sources=list((home/'java').glob('*.java'))+list((home/ver).glob('*.java'))
        extra=sorted(base.glob('*.jar')) if ver=='c9' else []
        deps={'minecraft':'26.3','java':'>=25','fabricloader':'>=0.20.1','fabric-api':'*'}
        breaks={}
        if ver=='solo':
            breaks['everterra_c9']='*'
            d=res/'data/fenrir/dimension/midgard.json'
            d.parent.mkdir(parents=True,exist_ok=True)
            d.write_text(json.dumps(dict(type='minecraft:overworld',generator=dict(type='minecraft:flat',
                settings=dict(layers=[dict(height=1,block='minecraft:bedrock')],biome='minecraft:the_void',features=False,lakes=False,structure_overrides=[])))))
        else:deps['everterra_c9']='=1.0.0-preview.144.25'
        meta=dict(schemaVersion=1,id='fenrir',name='Fenrir • '+ver,version='0.1.0-'+tag,environment='*',
                  entrypoints={'main':['wolf.WolfMod'],'client':['wolf.WolfClient']},depends=deps,breaks=breaks,mixins=['fenrir.mixins.json'])
        (res/'fabric.mod.json').write_text(json.dumps(meta))
        mixins=['IslandMixin']+(['LyngviReserveMixin'] if ver=='c9' else [])
        (res/'fenrir.mixins.json').write_text(json.dumps(dict(required=True,package='wolf.mixin',mixins=mixins,client=['ShakeMixin','VanargandrFirstPersonMixin','VanargandrHumanoidMixin'],injectors={'defaultRequire':1})))
        compile_java(sources,work/'classes',extra)
        jar=dest/f'fenrir-{ver}-{tag}+mc26.3.jar'
        pack(work/'classes',jar,res)
        print(jar,hashlib.sha256(jar.read_bytes()).hexdigest())
if __name__=='__main__':build(sys.argv[1])
