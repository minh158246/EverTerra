"""Fabric modular distribution from a fully tested, remapped EverTerra release.
Use one monolith OR Core + selected modules. All registry names remain everterra_next.
Shared code and builtin packs remain in Core; only installed modules register feature
callbacks. The asset/data split saves loading almost all optional art and sound data.
"""
import argparse, json, hashlib, zipfile
from pathlib import Path
from collections import defaultdict

MODULES = {
    "core": ("everterra_next", "EverTerra Core"),
    "world": ("everterra_world", "EverTerra World"),
    "ocean": ("everterra_ocean_weather", "EverTerra Ocean & Weather"),
    "mythology": ("everterra_mythology", "EverTerra Mythology"),
}
WORLD_COMMON = set("PlanetTerrainCompileContextMixin PlanetSpawnMixin OceanLocateMixin OceanMonumentFoundationMixin WaterConsumptionMixin CropGrowthMixin LivestockFeedingMixin TerrainSurveyDecorationMixin KunlunClimateSamplerMixin KunlunRandomStateMixin".split())
OCEAN_COMMON = set("RiverFluidCurrentMixin WhirlpoolContactMixin BoatCurrentMixin PlayerWaterSurfaceMixin".split())
OCEAN_CLIENT = set("WhirlpoolMeshMixin WhirlpoolFluidRoutingMixin WhirlpoolCameraMixin BoatSwellRenderMixin MarineWeatherRenderMixin".split())
CORE_COMMON = {"ChunkTerrainMixin", "DedicatedWorldPacksMixin", "LightningStyleMixin"}
CORE_CLIENT = {"CreateWorldPacksMixin", "LightningRendererMixin"}
OCEAN_SOUNDS = ("wave_break","ocean_swell","whirlpool","river_rapids","river_cascade","lake_seiche")
WORLD_SOUNDS = ("valley_thunder","valley_storm","spirit_spring","elysium_wind","avalon_mist","kunlun_thermal","olympus_wind")
def sound_owner(event):
    if not event.startswith("world."): return "mythology"
    n=event[6:]
    return "ocean" if n in OCEAN_SOUNDS else "world" if n in WORLD_SOUNDS else "mythology"
def mixin_owner(n, client):
    if n in (CORE_CLIENT if client else CORE_COMMON): return "core"
    if n in (OCEAN_CLIENT if client else OCEAN_COMMON): return "ocean"
    if not client and n in WORLD_COMMON: return "world"
    return "mythology"

def resource_owner(n):
    if "engineered_span" in n and not n.startswith("resourcepacks/"): return "world"
    if n.startswith("assets/everterra_next/lang/"): return "core"
    if n.startswith("assets/everterra_next/textures/particle/") and "penglai_ritual_ring" not in n: return "ocean"
    if n.startswith("assets/everterra_next/sounds/world/"):
        return sound_owner("world."+Path(n).stem.rsplit("_",1)[0])
    if n.startswith("assets/"): return "mythology"
    if n.startswith("data/everterra_next/worldgen/"):
        if "/ore_" in n: return "mythology"
        return "world"
    if n.startswith("data/everterra_next/dimension_type/"): return "world"
    if n.startswith("data/minecraft/tags/worldgen/"): return "world"
    if n.startswith("data/everterra_next/tags/worldgen/"): return "world"
    if n == "data/everterra_next/tags/block/riparian_cover.json": return "core"
    if n.startswith("data/"): return "mythology"
    if n.startswith("META-INF/") and "attribution" in n.lower(): return "mythology"
    return "core"

def json_bytes(o):
    return (json.dumps(o, ensure_ascii=False, indent=2)+"\n").encode()

def main():
    p=argparse.ArgumentParser()
    p.add_argument("jar",type=Path); p.add_argument("output",type=Path)
    a=p.parse_args()
    a.output.mkdir(parents=True,exist_ok=True)
    files={m:{} for m in MODULES}
    with zipfile.ZipFile(a.jar) as source:
        meta=json.loads(source.read("fabric.mod.json"))
        orig_mixin=json.loads(source.read("everterra_next.mixins.json"))
        mixins={m:{**orig_mixin,"mixins":[],"client":[]} for m in MODULES}
        own={}
        for section in ("mixins","client"):
            for n in orig_mixin[section]:
                owner=mixin_owner(n, section=="client")
                mixins[owner][section].append(n); own[n]=owner
        for n in source.namelist():
            if n.endswith("/") or n in {"fabric.mod.json","everterra_next.mixins.json","assets/everterra_next/sounds.json"}: continue
            if n == "assets/minecraft/atlases/particles.json":
                atlas=json.loads(source.read(n))
                for mod in ("ocean","mythology"):
                    values=[v for v in atlas["sources"] if ("penglai_ritual_ring" in v.get("resource",""))==(mod=="mythology")]
                    if values: files[mod][n]=json_bytes({**atlas,"sources":values})
                continue
            if n == "data/minecraft/tags/block/mineable/pickaxe.json":
                tag=json.loads(source.read(n))
                world=[v for v in tag["values"] if v=="everterra_next:engineered_span"]
                myth=[v for v in tag["values"] if v not in world]
                for mod,values in (("world",world),("mythology",myth)):
                    if values: files[mod][n]=json_bytes({**tag,"values":values})
                continue
            if n.startswith("com/everterra/next/mixin/") and n.endswith(".class"):
                owner=own.get(Path(n).stem.split("$")[0], "core")
            else: owner=resource_owner(n)
            files[owner][n]=source.read(n)
        sounds=json.loads(source.read("assets/everterra_next/sounds.json"))
        for m in MODULES:
            entries={k:v for k,v in sounds.items() if sound_owner(k)==m}
            if entries: files[m]["assets/everterra_next/sounds.json"]=json_bytes(entries)
        version=meta["version"]
        for m,(modid,name) in MODULES.items():
            cur={k:v for k,v in meta.items() if k not in ("mixins","entrypoints","custom","id","name","description","depends")}
            cur.update(id=modid,name=name,description={
                "core":"Shared APIs, registry namespace and simulation infrastructure. Requires selected feature modules for optional gameplay.",
                "world":"Procedural terrain, biomes, hydrology carving, Nine Heavens and regional simulations.",
                "ocean":"Ocean circulation, waves, weather, whirlpools and water physics.",
                "mythology":"Divine items, armor, temples, bosses, skills, animation and effects."
            }[m])
            deps=dict(meta["depends"])
            if m=="core":
                cur["entrypoints"]=meta["entrypoints"]
                cur["custom"]={"everterra:modular":True}
                cur["provides"]=["everterra_core_modular"]
            else:
                deps["everterra_next"]="="+version
                deps["everterra_core_modular"]="="+version
            cur["depends"]=deps
            cfg=f"{modid}.mixins.json"
            cur["mixins"]=[cfg]
            files[m][cfg]=json_bytes(mixins[m])
            files[m]["fabric.mod.json"]=json_bytes(cur)
        # All optional data/assets must be owned by exactly one module; validate sound
        # mapping match, except vanilla/explicit external resource references.
        for m in MODULES:
            sj=files[m].get("assets/everterra_next/sounds.json")
            if not sj: continue
            for event, value in json.loads(sj).items():
                for sound in value.get("sounds",[]):
                    path=sound if isinstance(sound,str) else sound.get("name","")
                    if path.startswith("everterra_next:"):
                        f="assets/everterra_next/sounds/"+path.split(":",1)[1]+".ogg"
                        if not any(f in d for d in files.values()): raise ValueError("Missing "+f+" for "+event)
        manifest={"version":version,"source_sha256":hashlib.sha256(a.jar.read_bytes()).hexdigest(),"modules":[]}
        for m,(modid,name) in MODULES.items():
            out = a.output / (("everterra-core" if m=="core" else modid.replace("_","-"))+"-"+version+".jar")
            with zipfile.ZipFile(out,"w",zipfile.ZIP_DEFLATED,compresslevel=6) as z:
                for n,b in sorted(files[m].items()):
                    z.writestr(n,b)
            with zipfile.ZipFile(out) as z:
                assert z.testzip() is None
            manifest["modules"].append({"id":modid,"name":name,"file":out.name,"size_bytes":out.stat().st_size,"sha256":hashlib.sha256(out.read_bytes()).hexdigest(),"files":len(files[m])})
        (a.output/"manifest.json").write_bytes(json_bytes(manifest))
        print(json.dumps(manifest,indent=2))
if __name__=="__main__": main()
