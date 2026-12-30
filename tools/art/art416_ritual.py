"""Original EverTerra insignia and ritual sprite redraw. Existing gameplay IDs unchanged."""
from pathlib import Path
import ast,math,struct,zlib,json,hashlib,shutil,argparse
import subprocess
ROOT=Path(__file__).resolve().parents[2]; MAIN=ROOT/'src/main/resources/assets/everterra_next'; C9=ROOT/'src/c9/resources/assets/everterra_next'
OUT=ROOT/'build/art416-ritual';STAGE=OUT/'stage';OUT.mkdir(parents=True,exist_ok=True)
args=argparse.ArgumentParser();args.add_argument('--apply',action='store_true');apply=args.parse_args().apply
s=ast.parse((ROOT/'tools/art/preview132_items.py').read_text(encoding='utf8'))
ns={'N':64,'math':math,'struct':struct,'zlib':zlib}
exec(compile(ast.Module(body=[x for x in s.body if isinstance(x,(ast.FunctionDef,ast.ClassDef)) and x.name in {'co','pal','png','Art','rects'}],type_ignores=[]),'<pixel-primitives>','exec'),ns)
Art=ns['Art'];pal=ns['pal'];png=ns['png'];rects=ns['rects']
# Each piece uses a hand-selected material palette; separate silhouettes, lit from upper left.
P={
 'athena':'26314d 49567b 8eacd0 cde6fa f9f2cc 5771b0 253855 e4bd75',
 'ares':'4b1c2c 913947 d6613e f0a95d ffe2a7 a62838 621b37 9c673c',
 'hephaestus':'442b32 745048 af8470 e4c495 ffe5a5 e75c23 902c22 fda94a',
 'hermes':'3c314b 987043 d5af62 f4dba0 fff9de 89c7dd 496da1 6a6c8f',
 'artemis':'172c58 3a5592 73aed9 c6edff f7ffff 90dded 5067b8 ddc9ff',
 'hera':'283451 356b7b 65b6ab a4ead7 f9ebba 6951ac b177cb c79a4c',
 'aphrodite':'5a2949 a85e76 e6a4a3 f9c8b9 fff0cf b34f81 743b5d d89650',
 'demeter':'3f4c35 80733d d4a84f f6da81 fff0b6 40934d 26653f a6c75e',
 'hestia':'542d30 8d5943 cd8a50 f5c66d fff4b0 ed6133 a43b32 ff9e39',
 'apollo':'6a3a32 b67129 e2a73b f9da7d fff8c5 f19a3b bf472f 8f57ad',
 'dionysus':'372a53 654c91 9b66bb c99ee3 f6d3f0 4c9561 2d5b55 d2a657',
 'pandora':'382d4e 776076 b78e79 e3c8a3 fff3d6 8a53c2 4a407e f1bf65',
 'ananke':'253653 5a639d 8d9bc8 cbd9ef f9f6d8 8163c7 3e588d d6b66a',
 'zeus':'49314f 97662e d4a343 f7d875 fff4b6 f7b33c 64549e c6eaff',
 'poseidon':'173c52 276d7e 53aeb5 a4e0d5 f6f5ce 3c8dc0 254c71 d9b66e',
 'hades':'2d2452 514067 7b6099 b38cdb ede0ff ae77dd 413052 73d9d6',
 'oath':'493e53 9e795c d6b88c f1ddac fff6df 4f76ba 283d6b dbb467',
 'tide':'173e4d 3d7c82 68b5a4 b8e4cc f5f8dc 437aae 244c84 d1b66d',
 'dawn':'60402f b5753e e3ac5b f7d98a fff7ba d65e44 9a4871 e8b158',
 'penglai':'204b46 508773 86b798 b5e2bb f4f3cf 2c8479 386454 c4a955',
 'fangzhang':'2a4d60 54828b 90b6b7 d2e7d4 f8fae4 3989a4 315870 e8c17c',
 'yingzhou':'283b63 526f9b 8daed2 cce8ed f2f8ea 6d86c8 425283 ebc78f',
 'jade':'1e4b3b 357c5a 64b68b 99dfb0 e6f8cb 51a7a0 285d50 c1a85d',
 'writ':'604236 a47b56 d5b07f ead5a4 fff3d0 9861a4 62446a d9b575',
 'witness':'352a51 715d9c b1a6d3 e1d9f2 fbf5f0 a45ae0 4b437a e0bc78',
 'germ':'211e3d 493983 7852b5 b184ec f1ddff 5ed2cf 342a70 ad6ded',
 'origin':'201e42 433668 7157aa b79ee0 f1ebff 9658d7 4f407e 67d9f4',
 'compass':'223f4e 4f7870 85b8a1 c7dfcb fbf4ce 3b8d91 274e65 e0b457',
 'fragment':'264538 53775a 89b78b c1e6ba f3f8db 4a9bb2 426c64 e8c271'
}
class Design:
 def __init__(self,p):self.raw=Art(p);self.p=p;self.pix=self.raw.pix
 def dot(self,x,y,c):
    self.raw.rect(int(x*2),int(y*2),int(x*2)+1,int(y*2)+1,c)
 def rect(self,x0,y0,x1,y1,c):
    self.raw.rect(int(x0*2),int(y0*2),int(x1*2)+1,int(y1*2)+1,c)
 def poly(self,pts,c):
    self.raw.poly([(round(2*x),round(2*y)) for x,y in pts],c)
 def ellipse(self,cx,cy,rx,ry,c):
    self.raw.ellipse(2*cx,2*cy,2*rx,2*ry,c)
 def path(self,pts,c,w=1):
    self.raw.path([(round(2*x),round(2*y)) for x,y in pts],c,w*2)
 def edge(self):
    old=self.pix[:];N=64
    for y in range(N):
      for x in range(N):
        if old[y*N+x][3]:continue
        nbr=[(x+dx,y+dy,dx,dy) for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)) if 0<=x+dx<N and 0<=y+dy<N and old[(y+dy)*N+x+dx][3]]
        if nbr:
          rgb=self.p[0];self.raw.dot(x,y,rgb if any(dx==-1 or dy==-1 for _,_,dx,dy in nbr) else tuple(min(255,int(v*1.27+4)) for v in rgb[:3])+(255,))
 def details(self,id):
    # Deliberate one-pixel engravings and pin highlights mapped to object anatomy.
    # Mask them against the existing opaque silhouette to prevent floating pixels.
    fine={
      'athena_emblem':[(3,[(10,22),(17,28),(20,37)]),(4,[(24,25),(24,28)]),(4,[(37,25),(37,28)]),(7,[(24,41),(31,48),(38,41)])],
      'ares_emblem':[(4,[(15,16),(22,10),(35,8)]),(2,[(48,34),(46,45),(40,49)]),(7,[(16,28),(21,26),(25,26)])],
      'hephaestus_emblem':[(4,[(12,18),(23,14),(47,14)]),(7,[(22,35),(29,40),(41,35)]),(4,[(14,49),(28,52),(42,51)])],
      'hermes_emblem':[(4,[(38,16),(39,22),(43,27)]),(3,[(47,19),(45,29),(42,33)]),(7,[(22,43),(32,46),(37,43)])],
      'artemis_emblem':[(4,[(15,15),(12,21),(10,31),(12,40),(17,45)]),(3,[(32,49),(38,47),(42,43)]),(4,[(45,17),(47,18)])],
      'hera_emblem':[(4,[(14,12),(17,15),(18,20)]),(4,[(32,9),(35,14),(35,19)]),(4,[(49,14),(53,18),(53,23)]),(7,[(20,51),(31,55),(44,51)])],
      'aphrodite_emblem':[(4,[(13,16),(19,15),(25,24)]),(4,[(19,12),(23,17),(29,24)]),(3,[(44,14),(39,21),(34,27)]),(7,[(22,54),(31,56),(40,53)])],
      'demeter_emblem':[(4,[(13,15),(15,19),(16,24)]),(4,[(24,9),(26,14),(27,19)]),(4,[(38,10),(40,15),(41,21)]),(4,[(50,16),(51,21),(49,25)]),(7,[(22,49),(32,51),(42,48)])],
      'hestia_emblem':[(4,[(31,16),(31,22),(34,28)]),(7,[(15,46),(27,49),(43,46)]),(2,[(20,51),(31,53),(42,51)])],
      'apollo_emblem':[(4,[(19,17),(24,13),(32,12)]),(7,[(16,28),(17,39),(22,45)]),(4,[(29,26),(34,25),(37,30)])],
      'dionysus_emblem':[(4,[(11,12),(17,14),(22,17)]),(4,[(14,23),(15,25)]),(4,[(30,20),(32,23)]),(4,[(20,34),(22,35)]),(3,[(35,44),(38,46)])],
      'pandora_emblem':[(4,[(11,21),(24,13),(42,13),(52,20)]),(7,[(13,34),(14,44),(24,47)]),(7,[(42,39),(49,37),(52,35)]),(4,[(31,40),(35,39)])],
      'ananke_emblem':[(4,[(13,16),(19,17),(27,25)]),(3,[(44,45),(49,43),(51,39)]),(4,[(21,43),(28,36),(37,26)]),(7,[(30,5),(35,7),(37,12)])],
      'zeus_seal':[(4,[(23,10),(38,14),(38,23)]),(3,[(14,26),(16,30),(14,36)]),(4,[(30,15),(23,27),(28,33)])],
      'poseidon_seal':[(4,[(13,17),(23,11),(40,13)]),(7,[(31,17),(31,43)]),(3,[(17,46),(23,50),(37,51)])],
      'hades_seal':[(3,[(12,20),(22,11),(39,11)]),(4,[(25,29),(26,30)]),(7,[(37,29),(38,30)]),(5,[(20,48),(30,54),(43,48)])],
      'oath_seal':[(4,[(20,18),(20,39),(23,44)]),(2,[(24,23),(36,23)]),(1,[(24,29),(39,28)]),(7,[(36,40),(42,37),(45,40)])],
      'tide_seal':[(4,[(12,21),(23,13),(40,16)]),(3,[(14,36),(22,27),(33,27),(45,33)]),(7,[(17,49),(29,53),(43,47)])],
      'dawn_seal':[(4,[(13,22),(20,14),(31,12)]),(7,[(11,40),(24,44),(39,42),(50,39)]),(3,[(28,20),(37,23)])],
      'penglai_seal':[(4,[(15,14),(25,9),(44,12)]),(3,[(17,39),(23,25),(31,32),(42,19),(49,38)]),(7,[(20,49),(34,48),(44,47)])],
      'fangzhang_seal':[(4,[(14,15),(47,15)]),(3,[(19,24),(19,46)]),(7,[(44,24),(44,46)]),(4,[(24,21),(32,18),(41,22)])],
      'yingzhou_seal':[(4,[(15,17),(21,12),(45,13)]),(3,[(26,16),(21,25),(23,34)]),(7,[(17,42),(23,45),(32,43),(41,46)])],
      'jade_seal':[(4,[(12,31),(23,24),(40,23)]),(5,[(19,40),(29,43),(28,46),(21,45)]),(7,[(41,42),(50,35)])],
      'jade_bowl':[(4,[(10,22),(19,17),(34,15),(47,18)]),(3,[(11,32),(16,42),(26,49)]),(7,[(27,52),(41,49),(49,43)])],
      'titan_writ':[(4,[(17,17),(20,37),(25,44)]),(2,[(24,23),(38,22)]),(2,[(25,29),(39,28)]),(3,[(25,41),(32,39),(37,42)])],
      'titans_witness':[(4,[(12,11),(52,11)]),(7,[(15,49),(49,49)]),(4,[(27,20),(32,28),(34,35)]),(3,[(25,45),(32,38),(39,45)])],
      'void_germ':[(5,[(12,48),(20,38),(27,33),(30,19)]),(3,[(42,45),(48,40),(51,31)]),(4,[(31,17),(34,20)])],
      'origin_sigil':[(4,[(13,23),(23,14),(30,12)]),(5,[(46,16),(52,25),(52,31)]),(7,[(25,31),(32,21),(40,31),(35,41)])],
      'norn_compass':[(4,[(15,19),(22,14),(30,13)]),(7,[(43,43),(48,35),(48,28)]),(3,[(18,33),(20,33)]),(3,[(44,33),(46,33)]),(4,[(32,19),(32,21)])],
      'world_root_fragment':[(4,[(17,47),(26,36),(31,30),(33,18)]),(7,[(19,50),(25,49),(29,45)]),(5,[(33,35),(43,31),(50,25)])]
    }
    mask=[px[3]>0 for px in self.pix]
    for col,pts in fine.get(id,[]):
      self.raw.path(pts,col,1)
    for i,v in enumerate(mask):
      if not v:self.pix[i]=(0,0,0,0)
 def jewel(self,cx,cy,w,h,base=5):
    u=w//2;v=h//2
    pts=[(cx,cy-v),(cx+u,cy-v//3),(cx+u-1,cy+v//2),(cx,cy+v),(cx-u,cy+v//3),(cx-u,cy-v//3)]
    self.poly(pts,base);self.poly([pts[0],pts[1],(cx,cy),pts[-1]],3)
    self.poly([pts[-1],(cx,cy),pts[3],pts[4]],2)
    self.poly([pts[1],pts[2],pts[3],(cx,cy)],6)
    self.path([pts[-1],pts[0],(cx,cy)],4);self.dot(cx-1,cy-2,4)
 def pin(self,x,y):
    self.ellipse(x,y,2.2,2.2,0);self.ellipse(x,y,1.5,1.5,7);self.dot(x-1,y-1,4)
 def metal(self,pts,inner,light):
    self.poly(pts,1);self.poly(inner,2);self.path(light,4,1)
 def plume(self,pts):
    self.path(pts,6,3);self.path(pts,3,2);self.path(pts,4,1)
 def smallspark(self,x,y):
    self.dot(x,y,4);self.dot(x-1,y,3);self.dot(x,y+1,3)
 def ovalmetal(self,cx,cy,rx,ry):
    self.ellipse(cx,cy+1,rx,ry,0);self.ellipse(cx,cy,rx,ry,1);self.ellipse(cx-1,cy-1,rx-1,ry-1,2)
    self.path([(cx-int(rx*.72),cy-int(ry*.45)),(cx-int(rx*.4),cy-int(ry*.8)),(cx+int(rx*.35),cy-int(ry*.85))],4)
def make(k):return Design(pal(P[k]))
art={}
def save(k,id,a=None):art[id]=(a or make(k),False)
# Athena -- sculpted owl brooch rather than a flat coin.
a=make('athena')
a.poly([(2,8),(9,10),(12,5),(16,8),(20,5),(23,10),(30,8),(27,18),(23,23),(17,28),(10,25),(5,19)],1)
a.poly([(3,9),(12,12),(11,22),(6,18)],2);a.poly([(29,9),(20,12),(21,22),(26,18)],6)
for u in [5,8,11]:
 a.path([(u,11),(u+3,16),(u+3,19)],3,1)
for u in [21,24,27]:a.path([(u,11),(u-2,16),(u-2,19)],2,1)
a.poly([(10,8),(14,6),(16,10),(18,6),(22,8),(22,17),(19,23),(16,26),(12,23),(10,17)],7)
a.poly([(11,10),(15,12),(14,18),(11,17)],3);a.poly([(21,10),(17,12),(18,18),(21,17)],2)
a.ellipse(13,14,2.5,2.4,0);a.ellipse(19,14,2.5,2.4,0);a.dot(12,13,4);a.dot(18,13,4)
a.poly([(15,16),(18,16),(16,21)],4);a.path([(10,9),(12,7),(14,9)],4);a.path([(17,26),(21,23),(25,19)],7)
save('athena','athena_emblem',a)
# Ares -- angular bronze Corinthian helmet brooch, crimson crest
a=make('ares');a.poly([(5,10),(6,6),(13,3),(22,2),(26,6),(24,11),(20,10),(17,8),(10,9),(9,14)],5)
a.poly([(6,9),(10,5),(20,3),(23,5),(15,5),(9,8)],3);a.path([(12,5),(17,3),(23,4)],4)
a.poly([(9,9),(22,9),(28,15),(27,22),(23,29),(17,26),(14,20),(11,25),(4,23),(5,15)],1)
a.poly([(8,12),(18,10),(24,13),(21,17),(12,17),(8,20),(5,19)],3);a.poly([(21,17),(27,14),(26,22),(23,28),(18,25),(17,20)],7)
a.poly([(9,14),(22,14),(23,17),(16,18),(13,24),(11,21),(12,18),(8,18)],0)
a.path([(8,12),(13,11),(20,11)],4);a.path([(24,19),(21,25),(20,23)],2);a.jewel(18,11,5,6);save('ares','ares_emblem',a)
# Hephaestus -- miniature anvil, angled top and forged glowing seams
a=make('hephaestus');a.poly([(3,10),(9,5),(26,5),(29,9),(25,14),(21,15),(20,20),(25,24),(26,27),(7,28),(5,24),(12,20),(12,15),(5,14)],1)
a.poly([(4,10),(10,6),(25,6),(28,9),(23,13),(12,13)],3);a.poly([(12,14),(21,15),(20,20),(16,22),(13,20)],2)
a.poly([(7,24),(13,21),(20,21),(25,25),(21,27),(8,27)],2);a.path([(4,10),(10,6),(25,6)],4);a.path([(16,14),(15,18),(17,19),(16,24)],5,2);a.path([(15,18),(17,19),(16,22)],4)
a.path([(8,13),(12,14),(22,14)],7);a.smallspark(25,3);a.smallspark(6,5);save('hephaestus','hephaestus_emblem',a)
# Hermes -- gold winged travel clasp (distinct diagonal silhouette)
a=make('hermes');a.poly([(7,25),(8,18),(16,11),(19,12),(18,7),(19,3),(22,7),(24,2),(25,9),(29,5),(28,15),(23,20),(18,27),(11,29)],1)
a.poly([(10,24),(10,19),(18,13),(22,15),(20,23),(15,26)],2);a.poly([(17,13),(19,4),(21,9),(24,4),(24,11),(28,7),(26,15),(21,19)],3)
a.path([(19,8),(20,13),(24,15)],4);a.path([(24,10),(23,14)],5);a.path([(10,18),(16,14),(20,16)],4)
a.path([(9,23),(14,22),(19,22)],7);a.jewel(14,19,6,7);a.path([(4,16),(7,14),(11,14)],5);save('hermes','hermes_emblem',a)
# Artemis -- silver lunar crescent with small blue star; visible negative space
a=make('artemis');a.ellipse(15,16,12.5,13,1);a.ellipse(14,15,11,12,2);a.ellipse(20,11,9,10,(0,0,0,0))
a.path([(8,6),(5,12),(5,18),(9,24),(15,27)],3,2);a.path([(9,7),(6,12),(6,17),(9,22)],4);a.path([(19,25),(23,21),(25,16)],5,2)
a.jewel(23,9,7,11);a.poly([(22,3),(24,7),(29,9),(24,11),(22,16),(20,11),(16,9),(20,7)],3);a.dot(22,9,4)
a.smallspark(12,12);save('artemis','artemis_emblem',a)
# Hera -- peacock-feather crown clasp
a=make('hera')
for pts in [[(16,25),(4,20),(3,9),(8,4),(12,9)],[(15,24),(11,12),(14,3),(20,4),(22,12)],[(17,25),(20,12),(26,5),(30,12),(27,21)]]:
 a.poly(pts,1);a.poly(pts[:-1]+[(16,20)],2)
for x,y in [(8,10),(17,8),(25,12)]:
 a.ellipse(x,y,4,5,5);a.ellipse(x,y,2.5,3.5,3);a.ellipse(x,y,1.5,2,6);a.dot(x-1,y-1,4)
a.poly([(8,21),(13,23),(16,18),(20,23),(25,21),(23,28),(10,28)],7)
a.path([(8,21),(13,23),(16,18),(20,23),(25,21)],4);a.jewel(16,25,6,7);save('hera','hera_emblem',a)
# Aphrodite -- iridescent rose shell with gemstone
a=make('aphrodite');a.poly([(4,11),(7,6),(12,4),(16,6),(20,4),(26,6),(29,12),(27,19),(22,25),(16,28),(9,24),(4,18)],1)
a.poly([(5,12),(8,7),(12,6),(16,8),(20,6),(26,8),(27,13),(23,20),(16,26),(9,22),(6,17)],2)
a.poly([(7,9),(12,7),(16,15),(10,12)],3);a.poly([(22,7),(26,9),(25,15),(16,15)],3)
for x,y in [(6,12),(10,7),(16,8),(22,7),(27,13)]:a.path([(x,y),(16,24)],5,1)
a.path([(6,12),(8,8),(12,6)],4);a.jewel(16,19,12,12);a.ellipse(16,26,4,2,7);a.dot(14,25,4);save('aphrodite','aphrodite_emblem',a)
# Demeter -- wheat sheaf with wrap, leaves
a=make('demeter')
for x,y in [(6,7),(12,3),(19,4),(26,7)]:
 a.path([(x,y+4),(x+2,y+12),(16,26)],1,2);a.path([(x+1,y+4),(x+3,y+11),(16,26)],3)
 for j in range(3):
  yy=y+j*4
  a.poly([(x,yy),(x-3,yy-2),(x-4,yy+1),(x,yy+5)],2);a.path([(x-3,yy),(x,yy+2)],4)
  a.poly([(x+1,yy+1),(x+4,yy-1),(x+5,yy+2),(x+1,yy+5)],3)
a.poly([(4,17),(10,17),(15,23),(8,22)],5);a.poly([(28,16),(23,17),(17,23),(24,21)],5)
a.poly([(11,22),(21,22),(23,25),(18,27),(18,30),(13,29),(14,26),(9,25)],6);a.path([(11,22),(21,22)],7,2);save('demeter','demeter_emblem',a)
# Hestia -- miniature bronze brazier with fire
a=make('hestia');a.poly([(8,16),(7,10),(11,5),(14,9),(17,2),(22,7),(24,12),(23,18),(19,22),(12,22)],5)
a.poly([(11,17),(10,13),(14,9),(15,15),(18,6),(21,12),(20,19),(16,21)],7)
a.poly([(14,18),(16,13),(19,18),(17,21)],4)
a.ellipse(16,19,13,5,0);a.ellipse(16,19,11,4,3);a.ellipse(16,19,8,2.5,6)
a.poly([(4,20),(7,25),(12,27),(20,27),(25,25),(28,20),(16,22)],1)
a.path([(5,20),(11,22),(21,22),(27,20)],4);a.path([(10,25),(14,26),(22,25)],2,2);a.rect(13,27,19,29,7);save('hestia','hestia_emblem',a)
# Apollo -- solar radiant brooch, asymmetrical beams and gemstone center
a=make('apollo')
for j in range(10):
 t=j*math.tau/10;u=t+.15
 Pts=[(int(16+math.cos(t)*7),int(16+math.sin(t)*7)),(int(16+math.cos(u)*14),int(16+math.sin(u)*14)),(int(16+math.cos(t+.31)*8),int(16+math.sin(t+.31)*8))]
 a.poly(Pts,2 if j%2 else 3)
a.ellipse(16,16,10,10,0);a.ovalmetal(16,16,9,9);a.ellipse(16,16,6.5,6.5,5);a.ellipse(15,15,5,5,3);a.ellipse(13,13,2,2,4)
a.jewel(16,16,8,9);a.smallspark(8,8);save('apollo','apollo_emblem',a)
# Dionysus -- grape bunch and curling vine (not cup)
a=make('dionysus');a.path([(13,10),(17,5),(25,4),(27,7),(23,9),(20,7)],7,2)
a.poly([(4,5),(10,4),(17,9),(9,12),(5,10)],5);a.poly([(12,7),(19,3),(23,6),(17,11)],6)
for x,y,r in [(8,12,4),(16,11,5),(23,13,4),(11,18,5),(20,19,5),(16,24,4),(20,27,3)]:
 a.ellipse(x,y,r,r,0);a.ellipse(x,y,r-1,r-1,2);a.ellipse(x-1,y-1,r-2,r-2,3);a.dot(x-2,y-2,4)
a.path([(4,7),(10,6),(13,8)],7);save('dionysus','dionysus_emblem',a)
# Pandora -- ornate small cube reliquary with turquoise/gold clasp and violet slit
a=make('pandora');a.poly([(4,11),(12,5),(22,4),(29,11),(28,24),(17,29),(4,24)],1)
a.poly([(4,11),(12,5),(22,4),(29,11),(17,17)],3);a.poly([(4,12),(17,17),(17,28),(5,24)],2);a.poly([(17,17),(29,11),(28,24),(17,28)],6)
a.path([(5,11),(12,6),(22,5),(27,11)],4);a.path([(7,15),(16,19),(27,14)],7,2);a.path([(7,22),(16,26),(26,21)],1,2)
a.rect(14,18,20,23,1);a.jewel(17,20,6,7);a.path([(7,9),(17,13),(24,8)],5,2);a.dot(16,13,4);save('pandora','pandora_emblem',a)
# Ananke -- loom/spindle of fate, interrupted figure-eight threads
a=make('ananke');a.poly([(14,2),(19,3),(21,8),(18,13),(21,19),(21,25),(17,30),(13,28),(11,23),(13,18),(12,12),(10,8)],1)
a.poly([(14,3),(18,4),(19,8),(16,12),(13,8)],7);a.poly([(13,20),(19,20),(19,25),(17,28),(14,25)],7)
a.jewel(16,16,10,14);a.path([(4,11),(7,7),(12,8),(20,20),(24,24),(28,21),(28,15),(25,12),(20,13),(11,23),(6,24),(3,20),(4,14)],5,3)
a.path([(4,11),(7,7),(12,8),(20,20),(24,24),(28,21)],3);a.path([(28,15),(25,12),(20,13),(11,23),(6,24),(3,20)],4);save('ananke','ananke_emblem',a)
# Six sanctuary seals: distinct three-dimensional tablets and relics.
a=make('zeus');a.poly([(10,3),(21,5),(21,10),(28,11),(25,18),(21,19),(21,27),(11,29),(10,24),(4,23),(6,16),(4,11),(10,9)],1)
a.poly([(11,5),(19,7),(19,12),(25,13),(23,17),(19,18),(19,25),(12,27),(12,21),(6,21),(8,16),(6,12),(12,10)],6)
a.path([(11,4),(20,6),(20,11),(27,12)],4);a.path([(10,23),(12,27),(20,25)],2)
a.poly([(17,6),(9,17),(14,17),(11,26),(23,14),(17,14),(21,8)],2);a.path([(17,7),(10,16),(15,16),(12,24)],4);a.smallspark(22,10);save('zeus','zeus_seal',a)
a=make('poseidon');a.poly([(7,6),(12,3),(20,4),(26,8),(29,15),(26,25),(19,29),(10,27),(4,22),(3,13)],1)
a.poly([(8,7),(12,5),(20,6),(25,9),(27,15),(23,24),(18,27),(11,25),(6,21),(5,13)],2)
a.path([(6,13),(8,8),(12,5),(20,6)],4);a.path([(6,22),(11,25),(18,27),(23,24)],6,2)
a.path([(16,6),(16,23)],7,3);a.path([(10,9),(10,14),(16,17),(22,14),(22,9)],7,2);a.path([(10,9),(10,13),(16,16),(22,13),(22,9)],4)
a.poly([(13,8),(16,5),(19,8)],4);a.path([(7,20),(10,18),(14,20),(18,22),(24,20)],3);save('poseidon','poseidon_seal',a)
a=make('hades');a.poly([(11,3),(20,3),(26,8),(27,19),(23,26),(16,30),(9,25),(4,19),(4,9)],0)
a.poly([(12,5),(19,5),(24,9),(25,19),(21,25),(16,28),(10,24),(6,18),(6,10)],6)
a.path([(6,10),(12,5),(19,5),(24,9)],3);a.poly([(10,10),(14,8),(18,8),(22,11),(22,18),(19,20),(19,24),(13,24),(13,20),(10,18)],2)
a.ellipse(13,15,2.5,2.5,0);a.ellipse(19,15,2.5,2.5,0);a.dot(12,14,7);a.dot(18,14,7);a.path([(14,19),(18,19)],4,1)
a.path([(9,8),(12,4),(16,10),(19,5),(23,9)],5,2);a.smallspark(17,6);save('hades','hades_seal',a)
a=make('oath');a.poly([(6,5),(24,4),(28,8),(24,12),(24,23),(27,27),(9,29),(4,25),(8,20),(8,10),(4,8)],1)
a.poly([(8,8),(23,8),(23,23),(25,26),(10,27),(7,24),(10,20),(10,10)],3)
a.path([(7,8),(11,6),(24,6)],4,2);a.path([(13,12),(20,11)],1);a.path([(12,15),(20,15)],1);a.path([(12,18),(18,18)],2)
a.ellipse(21,22,6,6,6);a.ellipse(20.5,21,5,5,5);a.poly([(17,21),(20,18),(24,20),(20,24)],7);a.dot(19,19,4);save('oath','oath_seal',a)
a=make('tide');a.poly([(2,15),(5,7),(13,4),(20,6),(26,11),(30,18),(24,25),(15,29),(7,24),(3,20)],1)
a.poly([(4,14),(7,9),(13,6),(20,8),(27,15),(28,18),(22,24),(15,27),(8,23),(5,20)],2)
a.path([(7,9),(13,6),(20,8),(26,13)],4);a.path([(6,19),(10,15),(15,13),(21,14),(25,18),(21,22),(17,20),(13,17),(10,17),(7,20)],5,3)
a.path([(7,18),(10,14),(15,12),(21,13),(25,17)],4,1);a.jewel(21,20,6,7);save('tide','tide_seal',a)
a=make('dawn');a.ellipse(16,17,12,12,1);a.ellipse(16,16,11,11,2)
a.path([(6,13),(8,8),(13,5),(19,5),(25,9)],4,2);a.poly([(5,18),(27,18),(25,23),(19,27),(13,27),(7,23)],6)
a.ellipse(16,14,7,6,3);a.ellipse(15,13,5,4,4)
for dx,dy in [(0,-10),(-8,-7),(8,-7),(-10,-2),(10,-2)]:a.path([(16+dx//2,14+dy//2),(16+dx,14+dy)],7,1)
a.path([(6,19),(11,20),(16,19),(21,20),(26,19)],4,2);a.pin(16,24);save('dawn','dawn_seal',a)
# Three temple seals: separate jade carving shapes.
a=make('penglai');a.poly([(6,7),(13,2),(24,4),(28,10),(26,25),(20,29),(8,27),(3,20)],1);a.poly([(7,8),(13,4),(23,6),(26,11),(24,24),(19,27),(9,25),(5,19)],2)
a.path([(6,9),(13,4),(23,6)],4,2);a.poly([(7,21),(12,12),(16,17),(21,9),(25,21),(20,24),(9,24)],5);a.path([(7,21),(12,12),(16,17),(21,9),(25,21)],3)
a.path([(9,26),(12,24),(20,24)],7,2);a.pin(15,8);save('penglai','penglai_seal',a)
a=make('fangzhang');a.poly([(6,5),(25,5),(28,8),(25,12),(25,27),(19,29),(16,20),(13,29),(7,27),(7,12),(3,9)],1);a.poly([(7,6),(24,6),(26,8),(23,11),(23,25),(20,27),(16,19),(12,27),(9,25),(9,11),(5,9)],2)
a.path([(6,6),(24,6),(26,8)],4,2);a.rect(11,12,21,18,5);a.path([(10,12),(16,9),(22,12)],4);a.path([(11,25),(16,19),(21,25)],7,2);a.pin(16,14);save('fangzhang','fangzhang_seal',a)
a=make('yingzhou');a.poly([(8,4),(23,4),(28,11),(28,21),(22,28),(10,28),(4,22),(4,11)],1);a.poly([(9,6),(22,6),(26,12),(26,20),(21,26),(11,26),(6,21),(6,12)],2)
a.path([(7,12),(9,6),(22,6),(26,12)],4,2);a.ellipse(16,14,7,7,6);a.ellipse(14,13,5,6,4);a.ellipse(17,11,4,5,6)
a.path([(8,21),(12,24),(16,22),(20,24),(24,21)],7,2);a.smallspark(21,9);save('yingzhou','yingzhou_seal',a)
# Carved jade stamp and bowl material utility.
a=make('jade');a.poly([(9,11),(11,7),(15,7),(15,2),(20,3),(22,6),(20,10),(26,13),(28,23),(20,29),(5,24),(4,15)],1)
a.poly([(5,15),(11,11),(21,10),(26,14),(20,18),(5,18)],3);a.poly([(5,18),(20,18),(20,27),(6,23)],2);a.poly([(20,18),(26,14),(27,22),(20,27)],5)
a.path([(5,15),(11,11),(21,10),(26,14)],4);a.path([(13,7),(17,4),(20,5),(19,9)],4);a.poly([(10,19),(16,20),(15,23),(11,22)],6);a.pin(23,20);save('jade','jade_seal',a)
a=make('jade');a.ellipse(16,12,14,6,1);a.poly([(3,12),(5,20),(10,25),(14,28),(21,27),(26,22),(29,12)],1);a.poly([(4,13),(7,21),(12,25),(21,25),(26,20),(28,13)],2)
a.ellipse(16,12,12,5,3);a.ellipse(16,12,10,3.5,6);a.ellipse(15,12,8,2.8,5);a.path([(5,11),(9,8),(17,7),(25,9)],4,2)
a.path([(6,16),(9,22),(14,24)],3);a.path([(13,26),(21,25),(25,21)],7,1);save('jade','jade_bowl',a)
# Chronos legacy ritual paper + witness hourglass, distinct from crown material
a=make('writ');a.poly([(5,4),(22,3),(27,7),(24,12),(23,23),(27,27),(22,29),(8,28),(3,24),(7,19),(8,9)],1)
a.poly([(8,8),(22,8),(22,23),(24,26),(9,26),(6,24),(9,19)],3);a.path([(6,7),(10,5),(23,5)],4,2)
for y in [11,14,17]:a.path([(12,y),(20 if y!=17 else 17,y)],2)
a.ellipse(16,22,6,6,6);a.ellipse(16,21,5,5,5);a.path([(13,18),(19,18),(17,21),(19,24),(13,24),(15,21),(13,18)],4);save('writ','titan_writ',a)
a=make('witness');a.poly([(5,4),(27,4),(28,9),(22,11),(20,16),(22,21),(28,23),(27,28),(5,28),(4,23),(10,21),(12,16),(10,11),(4,9)],1)
a.poly([(8,8),(24,8),(20,12),(17,16),(21,21),(24,24),(8,24),(12,21),(15,16),(12,12)],2)
a.poly([(12,10),(20,10),(16,15)],3);a.poly([(16,18),(21,24),(11,24)],5);a.path([(6,5),(26,5),(27,8)],4);a.path([(6,24),(26,24)],7,2);a.path([(16,12),(16,22)],4);a.smallspark(20,16);save('witness','titans_witness',a)
a=make('germ');a.poly([(3,25),(7,15),(12,13),(9,7),(15,2),(19,8),(25,5),(24,14),(29,19),(25,26),(15,29),(10,25)],6)
a.poly([(7,24),(12,16),(14,9),(19,8),(22,13),(25,20),(20,27),(15,27),(12,22)],1)
a.jewel(17,17,14,19);a.path([(6,25),(9,19),(13,17),(15,9)],3,2);a.path([(19,23),(24,20),(27,15)],5);a.smallspark(13,8);save('germ','void_germ',a)
a=make('origin');a.poly([(11,3),(21,3),(28,10),(29,21),(22,28),(12,29),(4,24),(3,14),(8,8)],6)
a.ellipse(16,16,11,11,1);a.ellipse(16,16,8,8,3);a.ellipse(16,16,6,6,0)
for pts in [[(6,12),(10,8),(15,6)],[(20,6),(25,10),(27,15)],[(26,19),(22,25),(17,26)],[(12,26),(7,22),(6,18)]]:a.path(pts,5,3);a.path(pts,4)
a.poly([(16,8),(23,14),(16,24),(9,16)],0);a.path([(11,15),(16,10),(21,15),(17,21)],7);a.dot(16,15,4);save('origin','origin_sigil',a)
# C9 compass, root fragment original, readable on gray inventory background
a=make('compass');a.poly([(12,3),(21,3),(21,6),(26,9),(29,17),(26,25),(21,29),(11,29),(4,24),(2,16),(6,9),(12,6)],1)
a.ovalmetal(16,17,12,11);a.ellipse(16,17,8,8,6);a.ellipse(15,16,7,7,5)
for x,y in [(16,9),(16,25),(8,17),(24,17)]:a.dot(x,y,4)
a.poly([(16,8),(19,16),(16,24),(13,18)],7);a.poly([(16,8),(19,16),(16,17),(13,18)],4);a.dot(16,17,3);a.ellipse(16,4,3,2,7);a.dot(15,3,4)
art['norn_compass']=(a,True)
a=make('fragment');a.poly([(3,26),(7,17),(12,15),(10,9),(14,3),(19,5),(22,11),(28,9),(29,16),(24,22),(19,28),(11,29)],1)
a.poly([(5,25),(9,18),(15,16),(14,10),(16,5),(19,8),(20,14),(26,12),(27,16),(22,22),(18,27),(11,27)],2)
a.poly([(8,21),(13,16),(15,9),(17,5),(19,8),(19,16),(14,23),(10,26)],3)
a.path([(8,24),(13,18),(16,15),(17,8)],5,2);a.path([(16,17),(22,16),(25,13)],5,2);a.path([(8,24),(13,18),(16,15)],4);a.smallspark(17,6)
art['world_root_fragment']=(a,True)
written=[];previews=[]
def stage(p,data):
    q=STAGE/p.relative_to(ROOT);q.parent.mkdir(parents=True,exist_ok=True);q.write_bytes(data);written.append((p,q));return q
for id,(a,c9) in art.items():
    a.details(id);a.edge();r=C9 if c9 else MAIN
    p=r/'textures/item'/f'{id}.png' if c9 else r/'textures/item/p132'/f'{id}.png'
    q=STAGE/p.relative_to(ROOT);png(q,64,64,a.pix);written.append((p,q));previews.append((id,p,q))
    model=r/'models/item/p132'/f'{id}_relief.json'
    if model.exists() and not c9:
        old=json.loads(model.read_text()); first=old['elements'][0];depth=first['to'][2]-first['from'][2]
        els=[]
        for x0,y0,x1,y1 in rects(a.pix):
            uv=[x0/4,y0/4,x1/4,y1/4];side={'texture':'#side','uv':[0,0,16,16]}
            els.append({'from':[x0/4,(64-y1)/4,8-depth/2],'to':[x1/4,(64-y0)/4,8+depth/2],'faces':{'north':{'texture':'#front','uv':uv},'south':{'texture':'#front','uv':uv},'up':side,'down':side,'east':side,'west':side}})
        assert 0<len(els)<=256,(id,len(els));old['elements']=els;old['gui_light']='front';stage(model,json.dumps(old,indent=2).encode())
        side=r/'textures/item/p132'/f'{id}_side.png';sd=STAGE/side.relative_to(ROOT);png(sd,4,4,[a.p[2] if y<2 else a.p[1] if y<3 else a.p[0] for y in range(4) for x in range(4)]);written.append((side,sd))
# Native-size comparison plus enlarged pixels on gray UI.
def decode(p,n=64):
    return subprocess.check_output(['ffmpeg','-v','error','-i',str(p),'-vf',f'scale={n}:{n}:flags=neighbor','-frames:v','1','-threads','1','-pix_fmt','rgba','-f','rawvideo','-'])
W=6*148;H=((len(previews)+5)//6)*86;bg=bytearray([58,62,68,255])*(W*H)
for j,(id,p,q) in enumerate(previews):
    for side,src in enumerate((p,q)):
      raw=decode(src);x=j%6*148+5+70*side;y=j//6*86+5
      for row in range(64):
        for col in range(64):
          alpha=raw[(row*64+col)*4+3];k=((y+row)*W+x+col)*4
          tone=145 if ((row//8)+(col//8))%2==0 else 151
          bg[k:k+3]=bytes((raw[(row*64+col)*4+v]*alpha+tone*(255-alpha))//255 for v in range(3))
      for col in range(64):bg[((y+67)*W+x+col)*4:((y+67)*W+x+col)*4+4]=bytes([176,101,75,255] if side==0 else [115,206,165,255])
png(OUT/'ritual-before-after.png',W,H,[tuple(bg[i:i+4]) for i in range(0,len(bg),4)])
(OUT/'previews.json').write_text(json.dumps([id for id,_,_ in previews],indent=2))
manifest=[{'path':p.relative_to(ROOT).as_posix(),'sha256Before':hashlib.sha256(p.read_bytes()).hexdigest() if p.exists() else None,'sha256After':hashlib.sha256(q.read_bytes()).hexdigest()} for p,q in written]
assert len({e['path'] for e in manifest})==len(manifest)
(OUT/'manifest.json').write_text(json.dumps(manifest,indent=2))
if apply:
    for p,q in written:
        bk=OUT/'backup'/p.relative_to(ROOT);bk.parent.mkdir(parents=True,exist_ok=True)
        if p.exists() and not bk.exists():shutil.copy2(p,bk)
        p.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(q,p)
print(len(previews),"hand-designed original icons",len(written),"files; applied",apply)
