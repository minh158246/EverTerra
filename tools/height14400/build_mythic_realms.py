from pathlib import Path
import hashlib, importlib.util, shutil, zipfile, sys
root=Path(__file__).resolve().parents[2]
base=root/'build/c9-savefix-lab/release'
out=root/'build/c9-mythic-realms-dev1'
source=root/'src/c9/java'
spec=importlib.util.spec_from_file_location("builder",root/'lowspec-chunks-c9/build.py')
builder=importlib.util.module_from_spec(spec);spec.loader.exec_module(builder)
names="""BearerBole C9 C9BranchDistricts C9FieldSites C9Sites C9Terrain C9Travel C9World CelestialSeal Frontier C9ChaosTravel C9MythicLayout C9PenglaiBlueprint C9PenglaiDiscoveryBlueprint C9SurfaceRelocation C9CourtsMixin C9PearlMixin C9TeleportMixin C9BossAltarMixin C9ChaosRiteMixin C9ChronosRiteMixin C9MonumentAccess C9StatueParts C9TempleAccess C9View C9Horizon C9SkyMixin C9FogMixin""".split()
sources=[p for p in source.rglob('*.java') if p.stem in names]
assert len(sources)==len(names),(len(sources),len(names))
jars=sorted(base.glob('everterra-*.jar'))
original=next(p for p in jars if p.name.startswith("everterra-c9-"))
assert hashlib.sha256(original.read_bytes()).hexdigest()=="67c34efea7af6cb24053d5a992b1dd2a81093b0e5ecdb29aa2bc223a2f2d54e6"
import tempfile
classes=Path(tempfile.mkdtemp(prefix='compile-',dir=out))/'classes'
builder.compile_java(sources,classes,jars)
modules=out/'modules';modules.mkdir(exist_ok=True)
replacements={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class')}
replacements['c9.mixins.json']=(root/'src/c9/resources/c9.mixins.json').read_bytes()
for p in jars:
    if p!=original:shutil.copy2(p,modules/p.name)
target=modules/'everterra-c9-1.0.0-preview.144.25-MythicRealms-dev1.jar'
with zipfile.ZipFile(original) as src,zipfile.ZipFile(target,'w',compression=zipfile.ZIP_DEFLATED) as dst:
    for info in src.infolist():
        dst.writestr(info,replacements.pop(info.filename,src.read(info.filename)))
    for name,data in replacements.items():dst.writestr(name,data)
print(target,hashlib.sha256(target.read_bytes()).hexdigest())


