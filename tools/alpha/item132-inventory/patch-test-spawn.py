"""Patch only the default spawn in an isolated replay world copied from the arena audit."""
import gzip,struct,sys
from pathlib import Path
p=Path(sys.argv[1]).resolve()
if p.name!="level.dat" or p.parent.name not in ("ArenaCronus","ArenaChaos","ArenaFilm") or "build" not in p.parts or not any(part.startswith(("alpha-client-item132-inventory-",)) for part in p.parts):
    raise SystemExit("refusing non-isolated replay")
a=bytearray(gzip.decompress(p.read_bytes()));i=0;found=[]
def byte():
    global i
    v=a[i];i+=1;return v
def i32():
    global i
    v=struct.unpack_from(">i",a,i)[0];i+=4;return v
def string():
    global i
    n=struct.unpack_from(">H",a,i)[0];i+=2;v=a[i:i+n].decode("utf8","replace");i+=n;return v
def payload(t,path):
    global i
    if 1<=t<=6:i+={1:1,2:2,3:4,4:8,5:4,6:8}[t]
    elif t==7:n=i32();i+=n
    elif t==8:string()
    elif t==9:
        typ=byte();n=i32()
        for x in range(n):payload(typ,path+f"[{x}]")
    elif t==10:
        while True:
            typ=byte()
            if typ==0:break
            name=string();payload(typ,path+"/"+name)
    elif t in (11,12):
        n=i32()
        if path=="/Data/spawn/pos" and t==11 and n==3:found.append(i)
        i+=n*(4 if t==11 else 8)
    else:raise RuntimeError(f"unexpected NBT tag {t}")
t=byte();name=string();payload(t,name)
if i!=len(a) or len(found)!=1:raise SystemExit("spawn tag not uniquely identified")
offset=found[0];old=struct.unpack_from(">3i",a,offset);new=tuple(int(x) for x in sys.argv[2:5])
struct.pack_into(">3i",a,offset,*new)
p.write_bytes(gzip.compress(a,mtime=0))
assert struct.unpack_from(">3i",gzip.decompress(p.read_bytes()),offset)==new
print(f"Isolated replay spawn {old} -> {new}")
