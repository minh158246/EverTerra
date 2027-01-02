import sys,os,hashlib,json,re,subprocess,shutil,zipfile
from pathlib import Path
base=Path(__file__).resolve().parent
root=base.parent
sys.path.insert(0,str(root/'lowspec-chunks'))
# The established workspace compiler uses the project's Minecraft dev classpath.
import importlib.util
spec=importlib.util.spec_from_file_location('compile_tools',root/'lowspec-chunks/build.py')
tools=importlib.util.module_from_spec(spec);spec.loader.exec_module(tools)
mods=root/'build/c9-mythic-realms-dev3-legendary-alpha41/release'
gecko=root/'build/zhulong/deps/geckolib-fabric-26.3-5.5.7.jar'
deps=[gecko,*mods.glob('everterra-*.jar')]
assert len(deps)==7 and hashlib.sha512(gecko.read_bytes()).hexdigest()=='c7c89bd6c5f2801ef1575e2e1212202f5a3eff480d73503beff12b1d60dfb751112fccf36e36c243b26b6b492261cef12d8b2c1a92a734bb0b621daa8c158fc5'
def build(tag):
    assert re.fullmatch(r'[a-z]+[0-9]+',tag)
    out=base/'build'/tag;out.mkdir(parents=True,exist_ok=False)
    tools.compile_java(list((base/'java').glob('*.java')),out/'classes',deps)
    if tag.startswith('check'):return
    res=out/'resources';res.mkdir()
    subprocess.run([sys.executable,base/'art.py',res],check=True)
    md=dict(schemaVersion=1,id='zhulong',name='Zhulong • Bell Mountain',version='0.1.0-'+tag,environment='*',
      entrypoints={'main':['bell.ZhuMod'],'client':['bell.Heavens']},depends={'minecraft':'26.3','java':'>=25','fabricloader':'>=0.20.1','fabric-api':'*','geckolib':'5.5.7','everterra_c9':'=1.0.0-preview.144.25'},mixins=['zhulong.mixins.json'])
    (res/'fabric.mod.json').write_text(json.dumps(md))
    (res/'zhulong.mixins.json').write_text(json.dumps(dict(required=True,package='bell.mixin',mixins=['MountainMixin','ReserveMixin','HeatMixin'],client=['QuakeMixin'],injectors={'defaultRequire':1})))
    jar=out/f'zhulong-taixu-{tag}+mc26.3.jar'
    tools.pack(out/'classes',jar,res)
    with zipfile.ZipFile(jar) as z:
        assert z.testzip()==None and not any('Play.class' in n for n in z.namelist())
    sha=hashlib.sha256(jar.read_bytes()).hexdigest()
    (out/'SHA256.txt').write_text(sha+'  '+jar.name+'\n')
    print(jar,sha)
if __name__=='__main__':build(sys.argv[1])
