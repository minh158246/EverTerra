from build_abyss import *
import c9,re
tag=sys.argv[1]
if not re.fullmatch('[a-z]+[0-9]+',tag):raise ValueError(tag)
seed=int(sys.argv[2])
c9.root=project/'build/root-abyss'/tag/('server'+str(seed))
c9.out=c9.root/'modules'
c9.out.mkdir(parents=True)
verified_c9.stage(verified_c9.verify(base),c9.out)
if tag.startswith('probe'):
    classes=c9.root/'addon'
    compile_java((home/'java').rglob('*.java'),classes,mods)
    res=c9.root/'res'
    shutil.copytree(home/'resources',res)
    f=res/'fabric.mod.json'
    f.write_text(f.read_text().replace('BUILD_TAG','servercheck'))
    addon=c9.out/'abyss.jar'
    pack(classes,addon,res)
else:
    addon=next((output/tag).glob('everterra-root-abyss*.jar'))
    shutil.copyfile(addon,c9.out/addon.name)
classes=c9.root/'checks'
compile_java([home/'test/AbyssAudit.java'],classes,[addon,*mods])
fixtures=c9.root/'serverOnly'
fixtures.mkdir()
(fixtures/'fabric.mod.json').write_text(json.dumps(dict(schemaVersion=1,id='abyss_test',version='1',environment='server',entrypoints={'server':['abyss.AbyssAudit']})))
pack(classes,c9.root/'audit.jar',fixtures)
for reload in [False,True]:
    c9.server('abyss',reload,seed=seed)
