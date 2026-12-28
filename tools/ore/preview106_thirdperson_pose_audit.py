"""Audit the actual 26.3 ItemInHandLayer -> baked model TP transform.
Model coordinates: +Y down; native arm +Y points wristwards.
ItemInHandLayer invokes ArmModel -> Rx(-90) -> Ry(180) -> hand offset.
BOW_AND_ARROW animateUseItem has no extra rotation (javap 26.3).
This audit measures geometry axes, not an in-game screenshot.
"""
from pathlib import Path
import json
import math as m

def dot(a,b): return sum(x*y for x,y in zip(a,b))
def mul(a,k): return [x*k for x in a]
def add(a,b): return [x+y for x,y in zip(a,b)]
def mv(a,v): return [dot(row,v) for row in a]
def mm(a,b): return [[dot(a[i],[b[k][j] for k in range(3)]) for j in range(3)] for i in range(3)]
def mat(*ms):
    a=ms[0]
    for b in ms[1:]: a=mm(a,b)
    return a
def rot(axis,d):
    a=m.radians(d); c,s=m.cos(a),m.sin(a)
    return {"x":[[1,0,0],[0,c,-s],[0,s,c]],"y":[[c,0,s],[0,1,0],[-s,0,c]],"z":[[c,-s,0],[s,c,0],[0,0,1]]}[axis]
def dist(a,b): return m.sqrt(sum((x-y)**2 for x,y in zip(a,b)))

root=Path(__file__).resolve().parents[2]
models=root/"src/main/resources/assets/everterra_next/models/item"
names=["moonhunter"]+[f"moonhunter_focus98_{n}" for n in range(1,6)]+[f"moonhunter_draw98_{n:02}" for n in range(1,21)]
h=m.sqrt(.5); shaft=[h,-h,0]; limb=[h,h,0]
layer=mat(rot("x",-90),rot("y",180))
minimum_forward=1.0; minimum_up=1.0; count=0
for name in names:
    display=json.loads((models/(name+".json")).read_text())["display"]
    for side,sign in (("righthand",1),("lefthand",-1)):
        t=display["thirdperson_"+side]
        x,y,z=t["rotation"]; tx,ty,tz=t["translation"]
        if sign<0: y,z,tx=-y,-z,-tx
        b=mat(rot("x",x),rot("y",y),rot("z",z))
        held=mat(layer,b)
        d=mv(held,shaft);u=mv(held,limb)
        assert dist(d,[0,1,0])<1e-7,(name,side,"shaft backwards",d)
        assert dist(u,[0,0,-1])<1e-7,(name,side,"limb tilted",u)
        assert t["scale"]==[1.5,1.5,1.5]
        # Layer's adult offset after Rx(-90)Ry180 plus baked translation.
        grip=mv(layer,add([sign/16,2/16,-10/16],[tx/16,ty/16,tz/16]))
        assert dist(grip,[0,9/16,0])<1e-7,(name,side,"grip off fist",grip)
        for pitch in (-115,-95,-90,-82,-70):
            for yaw in (-12,0,12):
                # Native animated ModelPart rotationZYX. The bow follows its
                # lead arm; a low X roll twists around arm-local Y only.
                a=mat(rot("z",sign*3),rot("y",yaw),rot("x",pitch))
                aim=mv(a,[0,1,0])
                for twist in (0,-sign*40,-sign*80):
                    arm=mat(a,rot("y",twist))
                    real=mv(mat(arm,held),shaft)
                    assert dot(real,aim)>.999999,(name,side,"shaft direction drift")
                    minimum_forward=min(minimum_forward,-real[2])
                    if pitch==-90 and twist==0:
                        up=mv(mat(arm,held),limb);minimum_up=min(minimum_up,-up[1])
                    if pitch==-115:
                        assert real[1]<-.25,(name,side,"moon bow doesn't raise")
                    count+=1
print(f"ARTEMIS106_TP PASS {len(names)} models, {count} poses; arm-local arrow +Y, grip y=9/16, min body forward dot={minimum_forward:.6f}, upright dot={minimum_up:.6f}.")
