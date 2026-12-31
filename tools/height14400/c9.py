"""Build against the existing, verified P132 modular distribution and isolated P133 launcher."""
from pathlib import Path
import json, os, shutil, subprocess, zipfile, hashlib, sys, re
project=Path(__file__).resolve().parents[2]
os.chdir(project)
jdk=Path(os.environ.get('JAVA_HOME',r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot'))/'bin'
src=project/'src/c9'
version=json.loads((src/'resources/fabric.mod.json').read_text(encoding='utf-8'))['version']
revision=version.removeprefix('1.0.0-preview.')
if not re.fullmatch(r'144(?:\.[0-9]+)?',revision):raise ValueError('Review C9 protocol and profile')
root=project/('build/c9-p'+revision)
height=project/'tools/height14400'
p133=project/'build/preview133-height14400-c/modules'
base=project/'build/preview132-inventory-a/everterra-next-1.0.0-preview-132-inventory-art.jar'
profile="EverTerra-C9-P144:24/16/24;section-int;X/Z=8000000"
out=root/'modules'
addon=f'everterra-c9-{version}.jar'
launch=json.loads(Path('build/alpha-client-launch.json').read_text(encoding='utf-8-sig'))
deps=';'.join(s for s in launch['classpath'].split(';') if not s.startswith((str(project/'build/classes'),str(project/'build/resources'))))
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def args(p,arr):
    p.write_text('\n'.join(json.dumps(str(a),ensure_ascii=False) for a in arr)+'\n',encoding='utf8')
def compile_to(folder,files):
    folder.mkdir(exist_ok=True,parents=True)
    args(root/'javac.args',['-proc:none','--release','25','-encoding','UTF-8','-cp',f'{root}/classes;{base};{deps}','-d',folder,*files])
    subprocess.run([jdk/'javac.exe','@'+str(root/'javac.args')],check=True)
def jar(file,folder,resources=None):
    with zipfile.ZipFile(file,'w',zipfile.ZIP_DEFLATED) as z:
        for p in sorted(folder.rglob('*.class')):z.write(p,p.relative_to(folder).as_posix())
        if resources:
            for p in sorted(resources.rglob('*')):
                if p.is_file():z.write(p,p.relative_to(resources).as_posix())
            from c9_materials import emit
            emit(z)
            if revision.startswith('144.') and int(revision.split('.')[1])>=22:
                import c9_creatures
                c9_creatures.emit(z)
        else:z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='everterra_c9_test',version='1',environment='server',entrypoints={'server':['com.everterra.next.c9.C9Audit']})))
def build():
    out.mkdir(exist_ok=True,parents=True)
    assert digest(base)=='5da73061fc77e8f3c91a84453a352405b83722bf296624e186a2a440fe913b65'
    old=json.loads((p133/'manifest.json').read_text())
    for i in old['modules']:
        if 'height14400' in i['file']:continue
        path=p133/i['file']
        dest=out/path.name
        if not dest.exists():shutil.copyfile(path,dest)
        assert digest(dest)==i['sha256'],dest
    engine=project/'build/height-engine-v1/mods/everterra-height-engine-1.0.0-mc26.3.jar'
    assert digest(engine)=='dad761292276813c535d11bbd8d6222609cb52f7c22ad976e7c3bf3d3ad768f8'
    shutil.copyfile(engine,out/engine.name)
    compile_to(root/'classes',sorted((src/'java').rglob('*.java')))
    jar(out/addon,root/'classes',src/'resources')
    (root/'everterra-height14400.profile').write_text(profile+'\n',encoding='ascii')
    audit()
    (root/'SHA256.txt').write_text(''.join(digest(p)+'  '+p.name+'\n' for p in sorted(out.glob('*.jar'))))
    print('PASS C9 build with unchanged P132 code modules and guarded height profile')
def audit():
    compile_to(root/'test',sorted((src/'test').glob('*.java')))
    subprocess.run([jdk/'java.exe','-cp',f'{root}/test;{root}/classes;{src}/resources;'+next(p for p in deps.split(';') if 'gson-' in Path(p).name),'com.everterra.next.c9.GeometryTest','C9_GEOMETRY_REPORT.md'],check=True)
    jar(root/'audit.jar',root/'test')
def server(run,reload,echo=False,eco=False,safety=False,seed=42):
    if not re.fullmatch(r'[a-z0-9-]+',run):raise ValueError(run)
    if not -(1<<63)<=seed<(1<<63):raise ValueError('Expected signed 64-bit seed')
    d=root/('qa-'+run)
    fixture=project/'build/alpha-server-height133-guard-a'
    if not reload:
        d.mkdir(parents=True,exist_ok=False)
        (d/'mods').mkdir()
        assert 'eula=true' in (fixture/'eula.txt').read_text()
        shutil.copyfile(fixture/'eula.txt',d/'eula.txt')
        (d/'server.properties').write_text(f'level-name=world_c9_test\nlevel-seed={seed}\nlevel-type=everterra_next:nine_heavens\nserver-ip=127.0.0.1\nserver-port=0\nonline-mode=true\nenable-rcon=false\nview-distance=2\nsimulation-distance=2\nmax-world-size=8000000\nmax-tick-time=240000\nspawn-protection=0\n')
    if reload: assert (d/'everterra-height14400.profile').read_text().strip()==profile
    for p in [*out.glob('*.jar'),root/'audit.jar']:
        dest=d/'mods'/p.name
        if not dest.exists() or p.name in (addon,'audit.jar'):shutil.copyfile(p,dest)
    mode='reload' if reload else 'create'
    realcp=next(s for s in (fixture/'create.args').read_text(encoding='utf-8-sig').splitlines() if len(s)>1000)
    args(d/'server.args',['-Deverterra.c9.dedicated=true','-Dc9.reload='+str(reload).lower(),'-Dc9.progressOnly='+os.environ.get('C9_PROGRESS_ONLY','false'),'-Dc9.expeditionOnly='+os.environ.get('C9_EXPEDITION_ONLY','false'),'-Dc9.nativeEcoOnly='+os.environ.get('C9_NATIVE_ECO_ONLY','false'),'-Dc9.oldP21='+os.environ.get('C9_OLD_P21','false'),'-Dc9.echoOnly='+str(echo).lower(),'-Dc9.ecoOnly='+str(eco).lower(),'-Dc9.safetyOnly='+str(safety).lower(),'-Xmx3400M','-XX:+ExitOnOutOfMemoryError','-XX:ActiveProcessorCount=4','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dfabric.dli.config='+str(project/'.gradle/loom-cache/launch.cfg'),'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer','-cp',json.loads(realcp),'net.fabricmc.devlaunchinjector.Main','nogui'])
    log=d/(mode+'.log')
    with log.open('wb') as f:
        result=subprocess.run([jdk/'java.exe','@server.args'],cwd=d,stdout=f,stderr=subprocess.STDOUT,timeout=510)
    txt=log.read_text(errors='replace')
    print(txt[-1800:])
    if result.returncode or 'C9 AUDIT PASS '+mode not in txt:raise RuntimeError('Check '+str(log))
def package(server_run,client_run,network_run=None,safety_run=None,vista_run=None,shrine_run=None):
    for label in [server_run,client_run,network_run,safety_run,vista_run,shrine_run]:
        if label is not None and not re.fullmatch(r'[a-z0-9-]+',label):
            raise ValueError(label)
    server_dir=root/('qa-'+server_run)
    client_dir=root/('client-'+client_run)
    evidence=[server_dir/'create.log',server_dir/'reload.log',client_dir/'logs/latest.log']
    required=['C9 AUDIT PASS create','C9 AUDIT PASS reload','ALPHA PASS P144 C9 client all realms and return']
    for log,token in zip(evidence,required):
        content=log.read_text(errors='replace')
        if token not in content or any(word in content for word in ('C9 FAIL','OutOfMemoryError','Encountered an unexpected exception')) or 'Stopping server' not in content:
            raise RuntimeError('Incomplete C9 validation: '+str(log))
        if log.parent==server_dir and ('C9 VAULT PASS' not in content or 'C9 MULTI PASS' not in content):
            raise RuntimeError('Need full create/reload tests, not an echo or ecology subset')
        if log.parent!=server_dir and 'C9 NATIVE UPPER CROWN STRATUM PASS' not in content:
            raise RuntimeError('Run the client with -Vista for P144')
    if revision in ('144.5','144.6'):
        native=(client_dir/'logs/latest.log').read_text(errors='replace')
        if any(f'C9 LIGHTMAP PASS realm={i} ' not in native for i in range(10)):
            raise RuntimeError('Need verified native ambient for all ten realms')
        if any(x not in native for x in ['C9 NATIVE GROVE PASS','C9 NATIVE CULTURAL ROOF PASS','C9 CLIENT RESIDENT PASS']):
            raise RuntimeError('Missing physical grove, roof or resident evidence')
        if network_run is None or safety_run is None:
            raise RuntimeError('Need network and negative-seed safety receipts')
        if revision=='144.6':
            if any(f'C9 SKY PASS realm={i} ' not in native or f'C9 CLIENT REAL NODE {i} ' not in native for i in range(10)):
                raise RuntimeError('Missing actual local sky or arrival at a realm')
            if 'C9 LIVE DISTRICT PASS natural tick' not in native:
                raise RuntimeError('Missing naturally spawned resident')
            for mode in ['create','reload']:
                if 'C9 CYCLE PASS 10 local profiles' not in (server_dir/(mode+'.log')).read_text(errors='replace'):
                    raise RuntimeError('Missing local cycle persistence check')
                for directory in [server_dir,root/('qa-'+safety_run)]:
                    if 'C9 PATH PASS' not in (directory/(mode+'.log')).read_text(errors='replace'):
                        raise RuntimeError('Missing corridor test in '+str(directory))
            settings=(root/('qa-'+safety_run)/'server.properties').read_text()
            if not re.search(r'^level-seed=-[0-9]+$',settings,re.MULTILINE):
                raise RuntimeError('Negative safety seed needed')
            if not vista_run or not shrine_run:
                raise RuntimeError('Need six-view Vulkan and OpenGL shrine runs')
        net_client=(root/('network-'+network_run)/'client/client.log').read_text(errors='replace')
        net_server=(root/('network-'+network_run)/'server/server.log').read_text(errors='replace')
        if 'C9 NETWORK CLIENT scoped commands PASS' not in net_client or 'C9 NETWORK RETURN CLICK' not in net_client or net_server.count('C9 NETWORK SERVER HEART CLICK')<2:
            raise RuntimeError('Need actual two-way use-block packet and scoped non-OP proof')
        if revision=='144.6' and any(token not in net_client for token in (
            'C9 NETWORK INSPECT PASS', 'C9 NETWORK CLIENT Heart return synced', 'C9 NETWORK CLIENT PASS')):
            raise RuntimeError('Need non-OP Midgard conditions and synchronized return to the physical Heart')
    modules=sorted(out.glob('*.jar'))
    if len(modules)!=6 or not (out/addon).is_file():
        raise RuntimeError('Expected six C9 modules')
    manifest={p.name:digest(p) for p in modules}
    def check_profile(directory):
        if (directory/'everterra-height14400.profile').read_text().strip()!=profile:
            raise RuntimeError('Profile mismatch: '+str(directory))
        if any(digest(directory/'mods'/n)!=h for n,h in manifest.items()):
            raise RuntimeError('Modules differ: '+str(directory))
    if (root/'everterra-height14400.profile').read_text().strip()!=profile:
        raise RuntimeError('Stale profile')
    check_profile(client_dir)
    check_profile(server_dir)
    if (root/'SHA256.txt').read_text()!=''.join(h+'  '+n+'\n' for n,h in manifest.items()):
        raise RuntimeError('Stale SHA256.txt')
    if network_run is not None:
        receipt=root/('network-'+network_run)/'verified.json'
        net=json.loads(receipt.read_text())
        if net['modules']!=manifest or net['serverExit'] or net['clientExit']:
            raise RuntimeError('Incomplete network validation or different modules')
    if safety_run is not None:
        safety=root/('qa-'+safety_run)
        check_profile(safety)
        for mode in ['create','reload']:
            txt=(safety/(mode+'.log')).read_text(errors='replace')
            if 'C9 SAFETY PASS' not in txt or 'C9 AUDIT PASS '+mode not in txt or 'C9 FAIL' in txt or 'Stopping server' not in txt:
                raise RuntimeError('Incomplete safety run '+mode)
    if vista_run is not None:
        vista=root/('client-'+vista_run)
        check_profile(vista)
        txt=(vista/'logs/latest.log').read_text(errors='replace')
        if ('VISTA PASS P144 C9 six camera positions' not in txt or txt.count('C9 VISTA FPS')!=6
                or 'C9 NATIVE UPPER CROWN STRATUM PASS' not in txt or 'C9 NATIVE GROUND BUTTRESS PASS' not in txt
                or 'Stopping server' not in txt or 'OutOfMemoryError' in txt or 'Encountered an unexpected exception' in txt):
            raise RuntimeError('Incomplete six-view check')
    if revision=='144.6':
        from c9_atlas import tour
        shrines=root/('client-'+shrine_run)
        check_profile(shrines)
        log=shrines/'logs/latest.log'
        txt=log.read_text(encoding='utf-8',errors='replace')
        if (any(f'C9 SHRINE VIEW PASS {i} ' not in txt for i in range(10))
            or 'VISTA PASS P144 C9 six camera positions' not in txt or txt.count('C9 VISTA FPS')!=6
            or 'Stopping server' not in txt or 'Stopping!' not in txt
            or any(e in txt for e in ('OutOfMemoryError','Encountered an unexpected exception','C9 FAIL'))):
            raise RuntimeError('Missing native shrine walk-through or incomplete shutdown')
        evidence.append(log)
        atlas=tour(client_dir,'screenshots','screenshots')
        (root/'C9-Realm-Tour.html').write_text(tour(client_dir,client_dir.name,shrines.name),encoding='utf-8')
    name=root/(f'EverTerra-C9-P{revision}-'+digest(out/addon)[:10]+'.zip')
    with zipfile.ZipFile(name,'w',zipfile.ZIP_STORED) as z:
        for file in modules:z.write(file,'mods/'+file.name)
        for file in [root/'SHA256.txt',root/'everterra-height14400.profile']:z.write(file,file.name)
        if network_run is not None:z.write(receipt,'qa/network-verified.json')
        if revision in ('144.5','144.6'):
            z.write(project/'C9_README_VI.txt','README-C9-VI.txt')
            actual=[
                'vista-13950.png','vista-7770.png','vista-12390.png','vista-6220.png',
                'vista-192.png','vista-6300-close.png','heart.png','ascension.png',
                'branch-village-8.png','branch-village-8-roofs.png','node-5.png','node-9.png'
            ]
            if revision=='144.6':
                z.writestr('qa/C9-Realm-Tour.html',atlas.encode('utf-8'))
                actual.extend('node-'+str(i)+'.png' for i in range(10) if i not in (5,9))
                actual.append('resident-8.png')
                actual.extend('shrine-'+str(i)+'.png' for i in range(10))
            for filename in actual:
                screenshot=(shrines if filename.startswith('shrine-') else client_dir)/filename
                if not screenshot.is_file() or screenshot.stat().st_size<1024:
                    raise RuntimeError('Missing actual native screenshot '+filename)
                z.write(screenshot,'qa/screenshots/'+filename)
            excerpts=[]
            for path in [*evidence,*([vista/'logs/latest.log'] if vista_run else []),root/('network-'+network_run)/'client/client.log',
                         root/('network-'+network_run)/'server/server.log',
                         root/('qa-'+safety_run)/'create.log',root/('qa-'+safety_run)/'reload.log']:
                excerpts.append('\n'+str(path.relative_to(root)))
                for line in path.read_text(encoding='utf-8',errors='replace').splitlines():
                    if ('C9 ' in line and ('PASS' in line or 'PROFILE' in line or 'CLICK' in line or 'VISTA FPS' in line
                        or 'Heart return synced' in line or 'C9 CLIENT REAL NODE' in line or 'System chat: C9 · ' in line)) or 'ALPHA PASS' in line:
                        excerpts.append(line)
            z.writestr('qa/native-evidence.txt','\n'.join(excerpts)+'\n')
        for title in ['GEOMETRY_REPORT','YGGDRASIL_DESIGN','PERFORMANCE_REPORT','REALM_LAYER_REFERENCE','TEST_REPORT','TRAVEL_SYSTEM','ACCEPTANCE_TRACKER']:
            file=project/('C9_'+title+'.md')
            z.write(file,file.name)
    with zipfile.ZipFile(name) as z:
        if z.testzip() is not None or any(hashlib.sha256(z.read('mods/'+n)).hexdigest()!=h for n,h in manifest.items()):
            raise RuntimeError('Archive checksum mismatch')
    print('PASS',name.name,digest(name))
if __name__=='__main__':
    if sys.argv[1]=='build':build()
    elif sys.argv[1]=='audit':audit()
    elif sys.argv[1] in ('safety-create','safety-reload'):
        if len(sys.argv)>3 and sys.argv[1]!='safety-create':raise ValueError('Seed only when creating a world')
        server(sys.argv[2],sys.argv[1]=='safety-reload',safety=True,seed=int(sys.argv[3]) if len(sys.argv)>3 else 42)
    elif sys.argv[1]=='package':package(*sys.argv[2:])
    elif sys.argv[1] in ('create','reload','echo-create','echo-reload','eco-create','eco-reload'):server(sys.argv[2],sys.argv[1].endswith('reload'),sys.argv[1].startswith('echo-'),sys.argv[1].startswith('eco-'))
    else:raise SystemExit('Use build, audit, create NAME, reload NAME, safety-create NAME [SEED], safety-reload NAME, package SERVER CLIENT [NETWORK SAFETY VISTA]')
