"""Native QA of a packaged six-JAR set, without rebuilding its art or other mods."""
from pathlib import Path
import argparse
import json
import re
import shutil
import subprocess
import hashlib
import zipfile

import c9


IDS = {"everterra_c9", "everterra_next", "everterra_height14400",
       "everterra_mythology", "everterra_ocean_weather", "everterra_world"}


def verify(folder):
    jars = sorted((folder / 'modules').glob('*.jar'))
    expected = {}
    for line in (folder / 'SHA256.txt').read_text(encoding='utf-8-sig').splitlines():
        if line.strip():
            digest, name = line.split(maxsplit=1)
            if name in expected:
                raise ValueError(f'Duplicate checksum: {name}')
            expected[name] = digest.lower()
    if len(jars) != 6 or set(expected) != {p.name for p in jars}:
        raise ValueError('Need exactly six modules matching SHA256.txt')
    by_id = {}
    for p in jars:
        if c9.digest(p) != expected[p.name]:
            raise ValueError(f'Checksum mismatch: {p.name}')
        with zipfile.ZipFile(p) as mod:
            by_id[json.loads(mod.read('fabric.mod.json'))['id']] = p
    if set(by_id) != IDS:
        raise ValueError(f'Wrong Fabric IDs: {list(by_id)}')
    print('Verified six modules:', folder, flush=True)
    return by_id


def stage(modules, dest):
    if not dest.resolve().is_relative_to(c9.project / 'build') or any(dest.iterdir()):
        raise ValueError('Expected empty QA mods folder in build/')
    for p in modules.values():
        if c9.digest(Path(shutil.copyfile(p, dest / p.name))) != c9.digest(p):
            raise ValueError(f'Copy mismatch {p.name}')


def candidate(modules, folder):
    """Compile the C9 sources only. Preserve embedded Art418 resources and the other five JARs."""
    source = modules['everterra_c9']
    preserve_art = c9.digest(source) in {'03756049a6b989a0e689325fc09d2adf6edd44a4197f35fc90ba8d80df77c690','25af343c4e7e9f62100dee4c30959f39fd8830299f3ac93707825fd60108bf78'}
    complete_art = c9.digest(source) in {
        '16428494203a736dd4478cac7bc22c783cea74b8df319c956c93aadef17801f9',
        'c25995dd92337d11c39fb4782e2ad3ccc4807fa7cec389c243632071b7178a24'}
    if not (complete_art or preserve_art or c9.digest(source)=='4e7f93a9fba5c3fb69e05d276b65aa36165f6003dd7cbc697a83974572343d77'):
        raise ValueError('Expected verified P144.19 H, P144.20 G, P144.21 J, P144.23 B or P144.24 K base')
    preserve_art |= complete_art
    c9.root = folder
    out = folder / 'modules'
    out.mkdir(parents=True, exist_ok=False)
    for mid, p in modules.items():
        if mid != 'everterra_c9':
            shutil.copyfile(p, out / p.name)
    c9.base = ';'.join(str(p) for p in out.glob('*.jar'))
    classes = folder / 'classes'
    c9.compile_to(classes, sorted((c9.src / 'java').rglob('*.java')))
    with zipfile.ZipFile(source) as before, zipfile.ZipFile(out / c9.addon, 'w', zipfile.ZIP_DEFLATED) as after:
        for path in before.namelist():
            if path.endswith(('.class','/')) or (not preserve_art and path.startswith(('assets/everterra_c9/blockstates/',
                    'assets/everterra_c9/models/block/', 'assets/everterra_c9/items/',
                    'assets/everterra_c9/textures/block/', 'assets/everterra_c9/lang/',
                    'data/everterra_c9/loot_table/blocks/'))):
                continue
            data = before.read(path)
            if path in ('fabric.mod.json', 'c9.mixins.json'):
                data = (c9.src / 'resources' / path).read_bytes()
            after.writestr(path, data)
        for path in sorted(classes.rglob('*.class')):
            after.write(path, path.relative_to(classes).as_posix())
        for asset in sorted((c9.src / 'resources/assets/everterra_c9/textures/environment/celestial').glob('c9_*')):
            target=asset.relative_to(c9.src/'resources').as_posix()
            if target not in before.namelist(): after.write(asset,target)
        for asset in sorted((c9.src/'resources/data/everterra_next/loot_table/chests/c9/expedition').glob('realm_*.json')):
            target=asset.relative_to(c9.src/'resources').as_posix()
            if target not in before.namelist():after.write(asset,target)
        if not preserve_art:
            from c9_materials import emit
            emit(after)
        if not complete_art and c9.revision.startswith('144.') and int(c9.revision.split('.')[1])>=22:
            import c9_creatures
            c9_creatures.emit(after)
    (folder / 'SHA256.txt').write_text(''.join(c9.digest(p)+'  '+p.name+'\n' for p in sorted(out.glob('*.jar'))))
    verify(folder)


def bundle(folder, modules, server, client, districts, land):
    """Bundle only tested JARs. Never copy test mods, saves or client settings."""
    for run in (server,client,districts):
        if not re.fullmatch('[a-z0-9-]+', run or ''):
            raise ValueError('Expected server, client and district run labels')
    dedicated=c9.project / 'build' / ('c9-verified-' + server) / 'qa-native'
    integrated=c9.root / ('client-' + client)
    tour=c9.root / ('client-' + districts)
    for run in (dedicated,integrated,tour):
        for p in modules.values():
            if c9.digest(run/'mods'/p.name)!=c9.digest(p):
                raise ValueError(f'Untested module in {run}: {p.name}')
    for mode in ('create','reload'):
        log=(dedicated/(mode+'.log')).read_text(errors='replace')
        if ('C9 AUDIT PASS '+mode not in log or 'Stopping server' not in log or
            any(f'C9 OUTPOST PASS realm={i} ' not in log for i in range(10)) or 'C9 FAIL' in log):
            raise RuntimeError(f'Dedicated run incomplete: {mode}')
        if land and (any(f'C9 FIELD PASS realm={i} ' not in log for i in range(10)) or
                     log.count('drops=6 reload=')!=10):
            raise RuntimeError(f'Missing material checks: {mode}')
    log=(integrated/'stdout.txt').read_text(errors='replace')
    if ('VISTA PASS P144 C9 six camera positions' not in log or 'Stopping server' not in log or
        log.count('C9 ROUTE y=')!=6 or any(t in log for t in ('GL_OUT_OF_MEMORY','OutOfMemoryError','EXCEPTION_ACCESS_VIOLATION'))):
        raise RuntimeError('Client camera run incomplete')
    log=(tour/'stdout.txt').read_text(errors='replace')
    if ('C9 VISTA COMMAND PASS' not in log or 'Stopping server' not in log or
        not (tour/'outside-tree.png').is_file() or 'OutOfMemoryError' in log):
        raise RuntimeError('Missing native vista check')
    extras=[]
    if land:
        if 'C9 LAND PASS' not in log or any(f'C9 LAND VIEW {i} ' not in log or
                f'C9 MATERIAL VIEW {i} entrance' not in log for i in range(10)):
            raise RuntimeError('Missing native land checks')
        views=folder/'views'
        views.mkdir(exist_ok=True)
        for name in ['outside-tree.png','market-stall.png','land-entry-2.png',*(f'{kind}-{i}.png' for kind in ('land','material') for i in range(10))]:
            shutil.copyfile(tour/name,views/name)
            extras.append(views/name)
        extras.extend([folder/'Atlas-Seed42.html',folder/'seed42.csv',folder/'survey.txt'])
        if not all(p.is_file() for p in extras):
            raise RuntimeError('Missing guide or survey')
    elif ('C9 DISTRICTS PASS' not in log or
            any(f'C9 DISTRICT VIEW {i} ' not in log or not (tour/f'district-{i}.png').is_file() for i in range(10))):
        raise RuntimeError('Missing native district checks')
    report=c9.project/('C9_P'+c9.revision.replace('.','_')+'_QA.md')
    if c9.digest(modules['everterra_c9']) not in report.read_text(encoding='utf8'):
        raise RuntimeError('QA report does not identify the tested C9 JAR')
    target=folder/f'EverTerra-C9-P{c9.revision}-Perf419-playtest.zip'
    with zipfile.ZipFile(target, 'x') as z:
        for p in modules.values():
            z.write(p,'mods/'+p.name)
        for p in (folder/'SHA256.txt',c9.project/'C9_TRAVEL_SYSTEM.md',c9.project/'C9_README_VI.txt',report):
            z.write(p,p.name)
        for p in extras:
            z.write(p,p.relative_to(folder).as_posix())
    with zipfile.ZipFile(target) as z:
        for p in modules.values():
            if hashlib.sha256(z.read('mods/'+p.name)).hexdigest()!=c9.digest(p):
                raise RuntimeError('Archive mismatch')
    print('Verified playtest',target,c9.digest(target))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('action', choices=['stage', 'server', 'verify', 'candidate', 'survey', 'frontier-server', 'bearer-server', 'bundle'])
    parser.add_argument('release', type=Path)
    parser.add_argument('target', nargs='?')
    parser.add_argument('--client')
    parser.add_argument('--districts')
    parser.add_argument('--land')
    parser.add_argument('--seed',type=int,default=42)
    args = parser.parse_args()
    modules = verify(args.release.resolve())
    if args.action == 'bundle':
        bundle(args.release.resolve(),modules,args.target,args.client,args.land or args.districts,bool(args.land))
    elif args.action == 'stage':
        stage(modules, Path(args.target))
    elif args.action in ('server', 'candidate', 'survey', 'frontier-server', 'bearer-server'):
        if args.action=='bearer-server':
            import os
            os.environ.update(C9_EXPEDITION_ONLY='true',C9_BEARER_TEST='true',C9_NATIVE_ECO_ONLY='false')
        if not re.fullmatch('[a-z0-9-]+', args.target or ''):
            raise ValueError('Expected fresh run label')
        c9.root = c9.project / 'build' / ('c9-verified-' + args.target)
        if args.action == 'candidate':
            candidate(modules, c9.root)
            return
        c9.out = c9.root / 'modules'
        c9.out.mkdir(parents=True, exist_ok=False)
        stage(modules, c9.out)
        c9.base = ';'.join(str(p) for p in c9.out.glob('*.jar'))
        tests=c9.project/'src/c9frontier/test' if args.action=='frontier-server' else c9.src/'test'
        c9.compile_to(c9.root / 'test', sorted(tests.glob('*.java')))
        if args.action == 'survey':
            for name in ('BranchSurvey', 'FieldSurvey', 'SiteSurvey', 'GeometryTest', *(['C9OuterSurvey','C9SkyStyleAudit'] if c9.revision in ('144.21','144.22','144.23','144.24','144.25') else [])):
                c9.args(c9.root / 'survey.args', ['-cp', f'{c9.root}/test;{c9.base};{c9.deps}',
                        'com.everterra.next.c9.' + name, c9.root / 'geometry.md'])
                subprocess.run([c9.jdk/'java.exe', '@'+str(c9.root/'survey.args')], check=True)
            return
        c9.jar(c9.root / 'audit.jar', c9.root / 'test')
        for reload in [False, True]:
            c9.server('native', reload,seed=args.seed)


if __name__ == '__main__':
    main()
