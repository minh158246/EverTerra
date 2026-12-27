"""Export the actual neutral native Chaos mesh as a static, textured GLB.
No external image, model, skeleton or generated motion is embedded. Native
Java choreography in EverTerra remains the animated runtime asset."""
import argparse,json,struct,math
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument("source",type=Path);p.add_argument("atlas",type=Path);p.add_argument("output",type=Path);a=p.parse_args()
raw=a.source.read_bytes();n=struct.unpack_from(">I",raw,0)[0]
assert len(raw)==4+40*n and n%4==0
vertices=list(struct.iter_unpack(">8fII",raw[4:]))
buf=bytearray();views=[];access=[]
def view(data,target=None):
    while len(buf)%4:buf.append(0)
    offset=len(buf);buf.extend(data);d={"buffer":0,"byteOffset":offset,"byteLength":len(data)}
    if target is not None:d["target"]=target
    views.append(d);return len(views)-1
def accessor(data,typ,component,count,target=None,minimum=None,maximum=None,normalized=False):
    i=view(data,target);d={"bufferView":i,"componentType":component,"count":count,"type":typ}
    if minimum is not None:d["min"]=minimum
    if maximum is not None:d["max"]=maximum
    if normalized:d["normalized"]=True
    access.append(d);return len(access)-1
pack=lambda fmt,vals:b"".join(struct.pack(fmt,*v) for v in vals)
bounds_min=[min(v[i] for v in vertices) for i in range(3)];bounds_max=[max(v[i] for v in vertices) for i in range(3)]
# bottom origin, exact native dimensions in Minecraft blocks.
position=accessor(pack("<3f",[(v[0],v[1]-bounds_min[1],v[2]) for v in vertices]),"VEC3",5126,n,34962,[bounds_min[0],0,bounds_min[2]],[bounds_max[0],bounds_max[1]-bounds_min[1],bounds_max[2]])
normal=accessor(pack("<3f",[v[3:6] for v in vertices]),"VEC3",5126,n,34962)
uv=accessor(pack("<2f",[v[6:8] for v in vertices]),"VEC2",5126,n,34962)
color=accessor(bytes(c for v in vertices for c in ((v[8]>>16)&255,(v[8]>>8)&255,v[8]&255,(v[8]>>24)&255)),"VEC4",5121,n,34962,normalized=True)
groups=[[],[],[]]
def area(i,j,k):
    a,b,c=vertices[i],vertices[j],vertices[k];u=[b[t]-a[t] for t in range(3)];v=[c[t]-a[t] for t in range(3)]
    return sum(x*x for x in (u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]))
for i in range(0,n,4):
    u,v=vertices[i][6:8];tile=int(u*4)+int(v*4)*4
    g=groups[2] if ((vertices[i][8]>>24)&255)<255 else groups[1] if tile in (5,10,12,13,14) else groups[0]
    for tr in ((i,i+1,i+2),(i,i+2,i+3)):
        if area(*tr)>1e-12:g.extend(tr)
prims=[]
for g,mi in zip(groups,range(3)):
    if not g:continue
    ix=accessor(struct.pack("<"+"I"*len(g),*g),"SCALAR",5125,len(g),34963,[min(g)],[max(g)])
    prims.append({"attributes":{"POSITION":position,"NORMAL":normal,"TEXCOORD_0":uv,"COLOR_0":color},"indices":ix,"material":mi,"mode":4})
image_view=view(a.atlas.read_bytes())
mat={"pbrMetallicRoughness":{"baseColorTexture":{"index":0},"metallicFactor":0.05,"roughnessFactor":0.82},"doubleSided":True}
materials=[{"name":"Primordial solid plates and star matter",**mat},{"name":"Luminous celestial energy",**mat,"emissiveTexture":{"index":0},"emissiveFactor":[0.8,0.8,0.8],"extensions":{"KHR_materials_unlit":{}}},{"name":"Spectral translucent limbs and lower ribbons",**mat,"alphaMode":"BLEND","extensions":{"KHR_materials_unlit":{}}}]
gltf={"asset":{"version":"2.0","generator":"EverTerra native model export"},"extensionsUsed":["KHR_materials_unlit"],"scene":0,"scenes":[{"name":"Chaos native neutral review","nodes":[0]}],"nodes":[{"name":"Chaos_Uncreated_Origin_Phase4_static_review","mesh":0}],"meshes":[{"name":"Native neutral posed geometry","primitives":prims}],"buffers":[{"byteLength":len(buf)}],"bufferViews":views,"accessors":access,"images":[{"bufferView":image_view,"mimeType":"image/png"}],"samplers":[{"magFilter":9729,"minFilter":9987,"wrapS":33071,"wrapT":33071}],"textures":[{"source":0,"sampler":0}],"materials":materials,"extras":{"runtime":"EverTerra native articulated six-arm rig; this GLB is a static neutral pose, not the runtime animation","height_blocks":bounds_max[1]-bounds_min[1],"model":"Chaos - The Uncreated Origin"}}
js=json.dumps(gltf,separators=(",",":")).encode("utf-8");js+=b" "*(-len(js)%4)
buf.extend(b"\0"*(-len(buf)%4));a.output.parent.mkdir(parents=True,exist_ok=True)
a.output.write_bytes(struct.pack("<4sII",b"glTF",2,12+8+len(js)+8+len(buf))+struct.pack("<I4s",len(js),b"JSON")+js+struct.pack("<I4s",len(buf),b"BIN\0")+buf)
print(f"Exported {a.output}: {n:,} vertices / {sum(len(g)//3 for g in groups):,} nondegenerate triangles; height {bounds_max[1]-bounds_min[1]:.2f} blocks; {a.output.stat().st_size:,} bytes")
