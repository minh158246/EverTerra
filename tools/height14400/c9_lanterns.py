"""One source for the ten block meshes and their server-side selection/collision boxes."""
import itertools

NAMES = ('Lò than ba ngọn','Đèn hồn song trụ','Đèn hội mái đồng','Đèn khe nứt','Đèn tuyết mái cong',
         'Đèn ngọc trai','Đèn đuốc thánh','Đèn nanh thú','Đèn sen đào','Đèn sao Bắc Đẩu')


def pieces(i):
    # Each cuboid has a named material. Keep all volumes disjoint.
    result = []
    def box(x, y, z, a, b, c, mat='rim'):
        result.append(((x,y,z,a,b,c),mat))
    def band(r, lo, hi, mat='rim'):
        box(8-r,lo,8-r,8+r,hi,8+r,mat)
    def feet(lo, hi, offset, width=2):
        for x,z in itertools.product((offset,16-offset-width),repeat=2):
            box(x,lo,z,x+width,hi,z+width)
    if i==0:  # Open brazier with three tongues of fire
        band(6,0,2);band(4,2,5);band(7,5,8);band(6,8,10,'fire')
        box(3,10,4,6,13,10,'fire');box(6,10,6,10,16,11,'fire')
        box(10,10,5,13,14,9,'fire')
    elif i==1:  # Spirit caught between the two forked uprights
        band(7,0,2);band(3,2,5)
        for x in (1,12):
            box(x,2,5,x+3,13,11);box(x,13,6,x+3,16,10,'edge')
        band(4,5,10,'fire');band(2,10,13,'fire')
    elif i==2:  # Four timber posts and copper hip roof
        band(6,0,2);feet(2,11,2);band(4,2,11,'fire')
        band(7,11,13);band(5,13,15,'edge');band(2,15,16)
    elif i==3:  # Cleaved amethyst geode
        band(6,0,2);band(4,2,4,'edge')
        box(2,4,4,7,11,12,'fire');box(3,11,5,6,13,11,'fire')
        box(9,4,4,14,13,12,'fire');box(10,13,5,13,16,11,'fire')
        box(7,4,7,9,8,9)
    elif i==4:  # Snow pavilion, four upturned corners
        band(6,0,2);band(3,2,5);band(5,5,10,'fire')
        band(8,10,11);feet(11,13,0);band(6,11,12,'edge');band(4,12,14);band(1,14,16,'fire')
    elif i==5:  # Pearl in a ribbed scallop
        band(4,0,2);band(7,2,4,'edge')
        for x in (0,13):box(x,4,3,x+3,8,13)
        for z in (0,13):box(3,4,z,13,8,z+3)
        band(4,4,7,'fire');band(5,7,12,'fire');band(3,12,14,'fire')
    elif i==6:  # Fluted altar with golden cornice
        band(7,0,2);band(5,2,3,'edge');feet(3,11,1,3)
        band(3,3,11,'fire');band(7,11,13,'edge');band(6,13,14);band(4,14,16,'fire')
    elif i==7:  # Tusk rack
        band(7,0,2);band(4,2,9,'fire')
        for x in (1,12):
            box(x,2,5,x+3,11,11,'edge');box(x,11,6,x+3,15,10,'edge')
        box(3,15,6,6,16,10,'edge');box(10,15,6,13,16,10,'edge')
        band(3,9,12,'fire')
    elif i==8:  # Two whorls of petals
        band(4,0,2);band(6,2,4);feet(4,8,1,3)
        for x in (0,12):box(x,4,5,x+4,10,11,'edge')
        for z in (0,12):box(5,4,z,11,10,z+4,'edge')
        band(4,4,11,'fire');band(2,11,14,'fire')
    else:  # Four-pointed star and finial
        band(5,0,2);band(2,2,5);band(4,5,7,'fire')
        box(0,7,6,16,10,10,'fire')
        box(6,7,0,10,10,6,'fire');box(6,7,10,10,10,16,'fire')
        band(4,10,12,'fire');band(2,12,15,'fire');band(1,15,16,'edge')
    return result


def mesh(i, texture, binary):
    parts=pieces(i)
    binary.append(len(parts))
    model={'parent':'minecraft:block/block','ambientocclusion':False,
           'textures':{'particle':texture+'masonry','rim':texture+'masonry',
                       'fire':texture+'skystone','edge':texture+'frieze'},'elements':[]}
    voxels=set()
    for coords,mat in parts:
        assert all(0<=a<b<=16 for a,b in zip(coords[:3],coords[3:]))
        cells=set(itertools.product(*(range(a,b) for a,b in zip(coords[:3],coords[3:]))))
        assert not voxels & cells, (i,coords)
        voxels |= cells
        binary.extend(coords)
        face={'texture':'#'+mat}
        if mat=='fire':face['uv']=[4,4,12,12]
        model['elements'].append({'from':coords[:3],'to':coords[3:],
            'faces':{d:face for d in ('north','east','south','west','up','down')}})
    # Reject detached decorations as well as overlapping volumes.
    todo=[next(iter(voxels))]
    while todo:
        p=todo.pop()
        if p not in voxels:continue
        voxels.remove(p)
        for axis in range(3):
            for step in (-1,1):
                q=list(p);q[axis]+=step;todo.append(tuple(q))
    assert not voxels, i
    return model
