"""Generate Apeiron's original voxel fallback and editable material atlas.
Native held/dropped mesh is authored in ApeironWeaponModel.java.
No third-party assets or sources.
"""
from pathlib import Path
import math,json,zlib,struct,random
root=Path(__file__).resolve().parent.parent
asset=root/'src/main/resources/assets/everterra_next'
atlas=asset/'textures/item/apeiron_material.png'
model=asset/'models/item/apeiron_3d.json'
palette=[(14,13,22),(44,38,61),(92,83,116),(30,33,50),
         (255,219,145),(119,238,221),(168,236,255),(214,130,229),
         (33,72,158),(92,153,223),(254,252,236),(80,35,70),
         (57,24,42),(210,55,89),(104,78,154),(191,203,219)]
pixels=[]; W=128; rng=random.Random(98117)
for y in range(W):
 row=bytearray()
 for x in range(W):
  tile=x//32+4*(y//32); u=x%32;v=y%32
  base=palette[tile]
  noise=rng.uniform(-.075,.075)+.12*math.sin(u*.36+v*.18+tile)+.08*math.sin(v*.65-u*.21)
  c=[max(0,min(255,round(k*(1+noise)))) for k in base]
  if tile in (0,1,2,3,11,12,14):
   fissure=abs(v-16-4*math.sin(u*.28+tile)-2*math.sin(u*.77))<.6
   if fissure: c=list(palette[(4,5,6,7)[tile%4]])
   if rng.random()<.012: c=[min(255,k+45) for k in c]
  if tile in (4,5,6,10,13) and abs(u-16)+abs(v-16)<4:
   c=[min(255,int(k*1.2+12)) for k in c]
  row.extend(c+[255])
 pixels.append(b'\x00'+row)
def chunk(t,b):return struct.pack('!I',len(b))+t+b+struct.pack('!I',zlib.crc32(t+b)&0xffffffff)
atlas.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!2I5B',W,W,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(b''.join(pixels),9))+chunk(b'IEND',b''))
def uv(tile):
 x=(tile%4)*4;y=(tile//4)*4;return [x+.05,y+.05,x+3.95,y+3.95]
elements=[]
def box(c,w,tile,rot=None,bright=None):
 a=[round(c[i]-w[i]/2,4) for i in range(3)];b=[round(c[i]+w[i]/2,4) for i in range(3)]
 f={k:{"texture":"#atlas","uv":uv(bright if k=='up' and bright is not None else tile)} for k in ('north','south','east','west','up','down')}
 d={'from':a,'to':b,'faces':f,'shade':False}
 if rot:
  d['rotation']={'origin':[round(i,4) for i in c],'axis':rot[0],'angle':rot[1],'rescale':False}
 elements.append(d)
# Nested primordial seed and miniature stellar matter, visible through shell gaps.
box((8,8,8),(2.5,2.5,2.5),0,('y',45),10)
box((8,8,8),(1.1,3.0,1.1),4,('z',45),10)
for i in range(11):
 yy=1-2*(i+.5)/11; rad=math.sqrt(1-yy*yy); angle=i*2.399963
 c=(8+2.75*rad*math.cos(angle),8+2.75*yy,8+2.75*rad*math.sin(angle))
 box(c,(.65,.65,.65),[4,5,6,7,10][i%5],('x',45))
# Twelve-to-twenty-four distinct shell fragments with a visible hollow center.
for i in range(18):
 y=1-2*(i+.5)/18;r=math.sqrt(1-y*y);a=i*2.399963
 c=(8+6.2*r*math.cos(a),8+5.8*y,8+6.2*r*math.sin(a))
 w=(1.8+(i%3)*.35,2.15+(i%4)*.25,1.55+(i%2)*.65)
 box(c,w,[0,1,2,3][i%4],(['x','z','y'][i%3],[-45,-22.5,22.5,45][i%4]),[4,5,6,7][i%4])
# Broken asymmetric orbit sections, not mechanical rings.
for j in range(3):
 for i in range(5):
  a=j*2.0+i*.29;rr=6.8+j*.22
  c=(8+rr*math.cos(a),8+rr*.40*math.sin(a+j),8+rr*.83*math.sin(a))
  box(c,(.50,.42,.74),[4,5,6][j],('y',22.5))
old=json.loads((asset/'models/item/chaos_orb_3d.json').read_text(encoding='utf-8-sig'))
display=old['display']
for key in ('firstperson_righthand','firstperson_lefthand'):display[key]['scale']=[.67]*3
for key in ('thirdperson_righthand','thirdperson_lefthand'):display[key]['scale']=[.76]*3
d={'gui_light':'front','ambientocclusion':False,'textures':{'atlas':'everterra_next:item/apeiron_material','particle':'everterra_next:item/apeiron_material'},'elements':elements,'display':display}
model.write_text(json.dumps(d,indent=2),encoding='utf8')
print('Apeiron fallback',len(elements),'cuboids',atlas.stat().st_size,'bytes')
