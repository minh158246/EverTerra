from pathlib import Path
import zipfile,io,json,hashlib,re,collections
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'build/c9-mythic-realms-dev4-unified'
REL=OUT/'release'
PUB=OUT/'publish'
TAG='v1.0.0-c9-preview.144.25-mythic-realms.dev4'
RELEASE=f'https://github.com/minh158246/EverTerra/releases/tag/{TAG}'
NAME='EverTerra-C9-P144.25-MythicRealms-dev4-Unified-FULL-INSTALL.zip'
URL=f'https://github.com/minh158246/EverTerra/releases/download/{TAG}/{NAME}'
def wr(n,s): (ROOT/n).write_text(s,encoding='utf8')
def rd(n): return (ROOT/n).read_text(encoding='utf-8-sig')
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def compact(o):return json.dumps(o,ensure_ascii=False,separators=(',',':'))
jars=sorted(REL.glob('*.jar')); assert len(jars)==8
expected={l.split()[1]:l.split()[0] for l in (REL/'SHA256.txt').read_text().splitlines() if l}
assert all(sha(p)==expected[p.name] for p in jars)
# Public archive keeps tested bytes, but conforms to the release pack policy.
PUB.mkdir(exist_ok=False)
install=f"""EVERTERRA C9 — P144.25 MYTHIC REALMS DEV4 UNIFIED
Minecraft Java 26.3 | Fabric Loader 0.20.1+ | Java 25
1. Sao lưu save và tạo instance riêng, chọn đúng Minecraft/Fabric/Java.
2. Giải nén ZIP, chép TOÀN BỘ 8 file trong mods/ vào mods của instance.
   Không chép ZIP vào mods. Xóa bản trùng ID khỏi instance thử:
   không cài Fenrir, Root Abyss hay Zhulong riêng vì chúng đã nằm trong C9.
   Không cài cùng Mythic Split standalone hoặc monolith EverTerra.
3. Chọn preset Nine Heavens khi tạo world mới. Không cần cờ JVM độ cao trên client.
4. Fabric API 0.166.0+26.3 và GeckoLib 5.5.7 đã kèm, bắt buộc.
   Sodium, LowSpec, Better Combat, Trinkets không bắt buộc; nếu dùng,
   kiểm tra đúng phiên bản. Trinkets Back chỉ khi có Trinkets tương thích.
5. Xem cẩm nang: {RELEASE}
   C9 mod id vẫn phiên bản 144.25, phân biệt bằng file và SHA-256.
   World cũ không tự sinh lại đảo/đền đã sinh; luôn sao lưu.
"""
(PUB/'INSTALL-VI.txt').write_text(install,encoding='utf8')
checks=''.join(f'{sha(p)}  mods/{p.name}\n' for p in jars)
(PUB/'SHA256.txt').write_text(checks,encoding='utf8')
pack=PUB/NAME
with zipfile.ZipFile(pack,'x',compression=zipfile.ZIP_DEFLATED,compresslevel=3) as z:
 for p in jars:z.write(p,'mods/'+p.name)
 for p in (PUB/'INSTALL-VI.txt',PUB/'SHA256.txt'):z.write(p,p.name)
 for f,key,dest in [('fabric-api-','LICENSE-fabric-api','Fabric-API-LICENSE.txt'),('geckolib-','LICENSE.txt','GeckoLib-LICENSE.txt')]:
  with zipfile.ZipFile(next(p for p in jars if p.name.startswith(f))) as c:z.writestr(dest,c.read(key))
 z.write(OUT/'INTEGRATION-QA.json','INTEGRATION-QA.json')
with zipfile.ZipFile(pack) as z:
 assert z.testzip() is None and all(hashlib.sha256(z.read('mods/'+p.name)).hexdigest()==sha(p) for p in jars)
(PUB/'FULL-INSTALL-SHA256.txt').write_text(f'{sha(pack)}  {NAME}\n')
print('PUBLIC ZIP',pack.stat().st_size,sha(pack))
# Inspect actual production JARs, including nested components (no developer fixtures).
recipes={}; optional={}; loot={}; lang={}; duplicate=[]
def collect(z):
 for n in z.namelist():
  if n.endswith('/lang/en_us.json'):
   lang.update(json.loads(z.read(n)))
  if n.endswith('.json') and '/recipe/' in n:
   key=n if n.startswith('data/') else n
   target=recipes if n.startswith('data/') else optional
   if key in target: duplicate.append(key)
   target[key]=json.loads(z.read(n))
  if n.startswith('data/') and '/loot_table/' in n and n.endswith('.json'):
   if n in loot:duplicate.append(n)
   loot[n]=json.loads(z.read(n))
  if n.endswith('.jar') and n.startswith('META-INF/jars/'):
   with zipfile.ZipFile(io.BytesIO(z.read(n))) as c:collect(c)
for p in jars:
 if p.name.startswith('everterra-'):
  with zipfile.ZipFile(p) as z:collect(z)
assert not duplicate,duplicate
assert len(recipes)==71 and len(optional)==3
def ident(n,kind):
 a=n.split('/');i=a.index(kind);return a[i-1]+':'+('/'.join(a[i+1:])[:-5])
def display(i):
 return lang.get('item.'+i.replace(':','.'),lang.get('block.'+i.replace(':','.'),i))
def esc(x):return str(x).replace('|','\\|').replace('\n',' ')
def ingredient(i):
 if isinstance(i,str): return '`'+i+'`'
 return '`'+compact(i)+'`'
def row(path,d):
 typ=d.get('type','').replace('minecraft:','');rid=ident(path,'recipe');result=d.get('result',{})
 if isinstance(result,str):result={'id':result}
 item=result.get('id',result.get('item','?'))
 if 'pattern' in d:
  detail=' / '.join('`'+x.replace(' ','·')+'`' for x in d['pattern'])+'; '+', '.join(k+' = '+ingredient(v) for k,v in d['key'].items())
 elif 'ingredients' in d:
  count=collections.Counter(compact(i) for i in d['ingredients'])
  detail=' + '.join((str(c)+' × ' if c>1 else '')+ingredient(json.loads(i)) for i,c in count.items())
 else:detail=ingredient(d.get('ingredient','?'))
 if 'cookingtime' in d:detail+='; '+str(d['cookingtime'])+' tick'
 return '| `'+rid+'` | '+str(result.get('count',1))+' × '+esc(display(item))+' (`'+item+'`) | '+typ+' | '+esc(detail)+' |'
header='| ID recipe | Kết quả | Kiểu | Nguyên liệu / bố cục |\n|---|---|---|---|\n'
rec=f"""# Công thức EverTerra — Mythic Realms dev4 Unified
Dữ liệu trích trực tiếp từ 8 JAR phát hành, gồm module con trong C9. Tổng **{len(recipes)} recipe chính** và **{len(optional)} recipe trong resource pack tùy chọn** (không khẳng định tất cả đều hiện nếu pack chưa bật). Dấu · là ô trống. Không suy diễn công thức từ tên item.
[Tải trọn bộ]({URL}) · [Cẩm nang](EVERTERRA_GUIDE_VI.md) · [Loot](EVERTERRA_LOOT_VI.md)

## Công thức chính
"""+header+'\n'.join(row(n,d) for n,d in sorted(recipes.items()))+'\n\n## Resource pack tùy chọn\n'+header+'\n'.join(row(n,d) for n,d in sorted(optional.items()))+'\n\n## Lưu ý\n- Fenrir chỉ còn Vanargandr và Mantle là trang bị chính. Gleipnir và Heart of Ragnarök không còn recipe trang bị.\n- Rootgnawer có hai công thức thay thế; chế hai chiếc để kích hoạt Gnarled Hunger.\n- Chúc Long chưa có recipe trang bị riêng.\n\n## SHA-256 JAR\n'+''.join('- `'+p.name+'`: `'+sha(p)+'`\n' for p in jars)
wr('EVERTERRA_RECIPES_VI.md',rec)
# Loot data: summarize every pool, retain conditions/functions rather than invent odds.
def pool_text(p):
 return '`'+compact(p)+'`'
loottext=f"""# EverTerra Mythic Realms dev4 — Loot và ID
[Tải đầy đủ]({URL}) · [Công thức]({RELEASE}) · [Cẩm nang](EVERTERRA_GUIDE_VI.md)

## Boss và vật phẩm rơi bằng logic Java
- **Fenrir** (Lyngvi/Midgard): mỗi chiến thắng rơi 1 Divine Fang, Heart of Vanargandr, Gleipnir Remnant, Rune of Ragnarok, God-Eater's Claw, Primordial Wolf Hide. Hai vật phẩm đã chế tạo là Vanargandr và Fenrir's Mantle; các mảnh còn lại là nguyên liệu/lưu niệm, không có kỹ năng trang bị hay recipe cũ được hứa hẹn.
- **Nidhogg** (Niflheim Root Abyss): 1 Nidhogg Fang, Rootheart Shard, Corpse Wing Fragment, Nidhogg Scale mỗi loại; Root Devourer Core 5% (1/20) khi hạ boss thành công. Fang hoặc Scale + Netherite Ingot thành Rootgnawer; Wing Fragment + Rootheart Shard + Elytra thành Corpsewing. Core chưa có công thức trang bị riêng.
- **Chúc Long** (Bell Mountain/Taixu): 1 Nether Star, 1 Echo Shard, 1 Heavy Core khi kết trận; **chưa có trang bị độc quyền**.
- Zeus, Poseidon, Hades, Chronos giữ các trophy Thunderheart, Abyssal Pearl, Stygian Soul, Crown of Eternity để triệu hồi Chaos; không nhầm Seal/Emblem tìm trong đền với trophy thắng boss.
- Boss mới không tự respawn sau chiến thắng trong cùng world; loot là vật phẩm rơi trong arena, nên nhặt trước khi rời đi.

## Loot table JSON ({len(loot)} bảng)
Dữ liệu đúng theo các JAR phát hành. Mỗi hàng là ID và các pool gốc; rolls, weight, conditions và functions giữ nguyên. Không diễn giải weight thành phần trăm nếu nhiều pool/điều kiện. Loot bằng Java không nhất thiết có loot table.
"""
groups=collections.defaultdict(list)
for n,d in sorted(loot.items()):
 a=n.split('/');i=a.index('loot_table');groups[a[i+1]].append((n,d))
for section,entries in sorted(groups.items()):
 loottext+='\n### '+section+'\n| Loot table ID | Pools / điều kiện |\n|---|---|\n'
 for n,d in entries:
  loottext+='| `'+ident(n,'loot_table')+'` | '+ ' ; '.join(esc(pool_text(p)) for p in d.get('pools',[]))+' |\n'
loottext+='\n## Tên và ID theo bản dịch en_us (không phải toàn bộ registry)\n| ID | Tên |\n|---|---|\n'
for k,v in sorted(lang.items()):
 if k.startswith(('item.','block.')):loottext+='| `'+k.split('.',1)[1].replace('.',':',1)+'` | '+esc(v)+' |\n'
wr('EVERTERRA_LOOT_VI.md',loottext)
wr('C9_MYTHIC_REALMS_VI.md',f"""# C9 Mythic Realms dev4 Unified — Cẩm nang boss và kiến trúc
[Tải FULL-INSTALL (8 JAR)]({URL}) · [Release]({RELEASE}) · [Cẩm nang tổng](EVERTERRA_GUIDE_VI.md) · [Công thức](EVERTERRA_RECIPES_VI.md) · [Loot](EVERTERRA_LOOT_VI.md)

## Bố trí theo world Nine Heavens mới
| Cõi | Tâm Y | Boss / công trình |
|---|---:|---|
| Nether Root | -1536 | Nidhogg, Niflheim Root Abyss, Hvergelmir Hall |
| Underworld 1 | 1536 | Hades; ba Elysium, ba Tartarus |
| Midgard 2 | 3072 | Fenrir trên đảo Lyngvi; ba Avalon, Mimir Well |
| Taixu 3 | 4608 | Chúc Long tại Chung Sơn / Bell Mountain |
| Kunlun 4 | 6144 | Chưa có boss thần thoại riêng mới trong dev4 |
| Penglai 5 | 7680 | Ba thánh địa Bồng Lai, Phương Trượng, Doanh Châu và năm công trình phụ |
| Olympus 6 | 9216 | Zeus, Poseidon cùng cõi; Chronos ở citadel riêng; Pantheon, Athena, Poseidon Oracle, Apollo, Hera |
| Shanhai 7 | 10752 | Chưa có boss thần thoại riêng mới trong dev4 |
| Immortal Spirit Forest 8 | 12288 | Chưa có boss thần thoại riêng mới trong dev4 |
| Crown 9 | 13824 | Urd Shrine |
| Primordial Void | 14160 | Chaos: đấu trường riêng phía trên Crown, không phải tầng 10 |

Tọa độ X/Z phụ thuộc seed. Midgard nằm trong Overworld Nine Heavens, không phải dimension riêng. 25 công trình gốc của Mythic Realms dev1 vẫn giữ. Vào Primordial Void từ Heart ở Crown đã mở; Shift + chuột phải chọn đích, chuột phải để đi. Chuột phải Heart tại đích để trở lại.

## Boss và cách gặp
- **Nidhogg:** mở Nether Root, đứng cạnh Heart tầng 0, `/nidhogg enter`; đợi đủ bốn neo rễ, `/nidhogg awaken`. `/nidhogg skip` bỏ intro, `/nidhogg leave` về tầng 0. `/nidhogg locate` hiện tọa độ. Ba pha và bộ VFX alpha9 được giữ nguyên trong Root Abyss alpha41. Không triệu hồi trực tiếp bằng /summon.
- **Fenrir:** tạo Fetter Compass (Compass + Bone + Iron Ingot), đứng tại Heart Midgard đã mở, chuột phải hoặc `/fenrir enter`. Lyngvi cách Heart 1840 block về đông. Tại sáu bia lễ vật: Feather, String, Iron Ingot, Leather, Prismarine Shard, Gold Ingot (mỗi loại 1 mặc định). Nhấp tảng khắc ở tâm sau khi đủ bia. Ba pha ngưỡng 70% và 30%; không còn skill gọi sói/đầu sói. `/fenrir locate`, `/fenrir leave`.
- **Chúc Long:** mở Taixu, đứng cạnh Heart tầng 3, `/zhulong enter`. Chung Sơn cách Heart 1824 block về nam; `/zhulong locate` hiện tâm. Chuột phải vào chuông giữa sàn (hoặc `/zhulong awaken` trong phạm vi 7 block). 1200 HP mặc định, ba pha ngưỡng 65% và 30%. 81 đoạn sống × 1.59 block, bốn chân; tông đỏ huyết/vàng ngày, đỏ tím đêm, không đổi trời Taixu. `/zhulong leave` trở về Heart. Vật phẩm riêng chưa được làm.
- Zeus, Poseidon, Hades: ba mini-boss 1 pha, 5 chiêu mỗi boss. Chronos: xoay ba đồng hồ theo gợi ý. Chaos: bốn trophy từ Zeus, Poseidon, Hades, Chronos.
- Lệnh quản trị cũ: `/c9 boss zeus|poseidon|hades|chronos|chaos|nidhogg` chọn một tên; `/c9 locate monument <id>`, `/c9 mythicvisit <id>`, `/c9 chaos enter`, `/c9 chaos leave`. Dùng lệnh riêng Fenrir/Zhulong ở trên.

## Chúc Long — 12 chiêu
| Pha | Chiêu |
|---|---|
| 1 | Daybreak Gaze, Nightfall Nine Darknesses, Scarlet Serpent Sweep, Torch Breath |
| 2 | Winter Breath, Summer Breath, Heaven Splitting Wind, Red Rain Northern Wilderness |
| 3 | Eclipse Judgment, Torch of Nine Darknesses, Primordial Daybreak, Eternal Night Collapse |
Đọc cảnh báo trước khi ra đòn: tránh đường quét thân, né vùng sáng/tối, trú sau cột khi gió, rời hồ đỏ và vùng băng. Có thể tấn công các vùng va chạm thân/đuôi thật. `config/zhulong.properties`: health=1200, damage=1, effectTicks=90, shake=0.45, quality=1, debug=false; quality 0/1/2. Debug skill chỉ dành QA/admin, không phải Survival bình thường.

## Trang bị Legendary mới
| Item / ID | Nội tại, kỹ năng |
|---|---|
| Vanargandr (`fenrir:vanargandr`) | Predator's Brand: tối đa 3 dấu trên một mob, hết sau 7s. Chuột phải Fetterbreaker lao/chém tiêu dấu, damage cơ bản 15+4 mỗi dấu, hồi 6s. |
| Fenrir's Mantle (`fenrir:mantle`) | Giáp ngực lông thú; chống đóng băng, Resistance I khi dưới 35% máu. |
| Rootgnawer (`everterra_abyss:rootgnawer`) | Dread Rot: 3 dấu cận chiến giảm giáp 3 trong 5s. Cầm hai vuốt, chuột phải Gnarled Hunger, 3 cụm rễ, damage 12–15 trước giáp, Slowness IV 36 tick, hút 18% máu đã gây mất (cap 4 HP), hồi 7s. |
| Corpsewing (`everterra_abyss:corpsewing`) | Chest hoặc Back với Trinkets tương thích. Left Alt cất cánh khi đứng đất / Abyssal Surge khi bay; chuột điều hướng, Sprint tách biệt khỏi boost. Boost 45 tick, hồi 70 tick; tốn độ bền và thức ăn. Gravefall: Sprint+Shift khi bay tự do hoặc Shift lúc lướt, hồi 15s. Đáp đất như bình thường. |

Bộ giáp Mythic Athena (Owlcrest Helm), Ares (Warborn Plate), Hephaestus (Divine Forged Greaves), Hermes (Talaria) dùng mesh mới; cơ chế và công thức gốc không đổi. Xem [cẩm nang tổng](EVERTERRA_GUIDE_VI.md).

## Tương thích
Cài đủ 8 JAR từ FULL-INSTALL, không cài child Fenrir, Root Abyss, Zhulong riêng. GeckoLib 5.5.7 và Fabric API 0.166.0+26.3 đã có trong ZIP. Better Combat, Trinkets, Sodium, LowSpec tùy chọn, chưa kiểm thử lại mọi tổ hợp ở dev4. Tạo world mới để sinh đúng đảo/đền; không xóa hoặc ép nâng save cũ. Test OpenGL tích hợp đã nhận 3 boss, 4 gear Legendary, 4 giáp và chạy 12 chiêu Chúc Long đủ pha, chết, dọn va chạm và trở về Taixu. Không khẳng định cân bằng Survival tự nhiên hoặc FPS. 
""")
# Preserve detailed original world/mechanics documentation, correct outdated edition and crosslink new boss guide.
s=rd('EVERTERRA_GUIDE_VI.md')
lines=s.splitlines()
lines[2]=f'> P144.25 Mythic Realms dev4 Unified / Minecraft 26.3. [Tải đủ 8 JAR]({URL}). Playtest: sao lưu, tạo world mới.'
s='\n'.join(lines)+'\n'
s=s.replace('chép sáu JAR và Fabric API','chép cả 8 JAR trong FULL-INSTALL: sáu module, Fabric API và GeckoLib 5.5.7')
s=s.replace('Poseidon ở Penglai 5, Zeus ở Olympus 6','Zeus và Poseidon cùng Olympus 6')
s=s.replace('sân Zeus.','sân Zeus/Poseidon; citadel Chronos riêng.')
marker='## 7. Các thần, thần khí và phụ kiện'
assert marker in s
s=s.replace(marker,marker+'\n\n**Dev4:** [Cẩm nang 8 boss và trang bị mới](C9_MYTHIC_REALMS_VI.md). Nidhogg tại Nether Root, Fenrir tại Midgard, Chúc Long tại Taixu; Zeus/Poseidon/Chronos ở Olympus, Hades Underworld, Chaos Primordial Void trên Crown. Không cài các add-on riêng; chúng đã nằm trong C9.\n')
s=s.replace('sáu JAR P144.25','các JAR Mythic Realms dev4 và module con')
s=s.replace('[QA](C9_P144_25_RELEASE_QA.md)','[QA dev4](C9_MYTHIC_REALMS_DEV4_QA.md)')
s=s.replace('Khong','Khong')
wr('EVERTERRA_GUIDE_VI.md',s)
# All major player-facing guide entry points direct to the same verified pack.
s=rd('C9_TRAVEL_SYSTEM.md')
a=s.index('2. ');b=s.index('\n3. ',a)
s=s[:a]+f'2. Giải nén [FULL-INSTALL Mythic Realms dev4]({URL}) và chép đủ 8 JAR trong mods/. Không cài Fenrir, Root Abyss, Zhulong rời; đã tích hợp trong C9. GeckoLib 5.5.7 và Fabric API đã kèm. Giữ Height Engine storagefix.2.'+s[b:]
wr('C9_TRAVEL_SYSTEM.md',s+'\n## Boss mới\nXem [vị trí, điều kiện vào và lệnh boss dev4](C9_MYTHIC_REALMS_VI.md).\n')
wr('C9_README_VI.txt',install+'\nCẩm nang chi tiết: EVERTERRA_GUIDE_VI.md, C9_MYTHIC_REALMS_VI.md, EVERTERRA_LOOT_VI.md, EVERTERRA_RECIPES_VI.md.\n')
s=rd('C9_REALM_LAYER_REFERENCE.md')
wr('C9_REALM_LAYER_REFERENCE.md',s+'\n## Bố trí boss thực tế Mythic Realms dev4\nXem [bảng vùng/boss mới](C9_MYTHIC_REALMS_VI.md). Các tầng 4,5,7,8,9 chưa có boss thần thoại riêng mới; không nhầm kế hoạch với nội dung phát hành.\n')
qa=json.loads((OUT/'INTEGRATION-QA.json').read_text())
wr('C9_MYTHIC_REALMS_DEV4_QA.md',f"""# Mythic Realms dev4 Unified — Native QA
[Release]({RELEASE}) / [Full installation]({URL})
- ZIP SHA-256: `{sha(pack)}`. Eight exact JARs; license files and ZIP hashes included.
- Same prior verified six-module baseline, with approved Core Perf419 armor renderer, C9 nested Fenrir alpha41, Root Abyss alpha41 (Nidhogg alpha9 + gear), Zhulong alpha5. C9 original content unchanged outside nested metadata and new child.
- Minecraft 26.3, Java 25, OpenGL; new seed 42 Nine Heavens, controlled Survival client test. Loader registered all 3 new bosses, 4 Legendary gear and 4 new Divine armor mesh resources. Full 12-skill sequence in 3 phases: {', '.join(qa['skills_executed'])}. Real bell interaction, victory, cleanup and leave passed.
- Original Greek boss mechanics and Fenrir/Nidhogg gear binaries unchanged from prior tested releases. Their attacks and flight were not rerun in this specific integration test. No new Sodium/multiplayer/old-save migration guarantee. Chunk-load stalls observed, no FPS certification.
- Source integration: `zhulong/integrate.py`; integration client test `zhulong/integration-preview.ps1`. Existing build dependencies are local; use verified public binaries for gameplay.
""")
s=rd('README.md');start=s.index('## Latest C9 playtest:');end=s.index('## Previous C9 playtest:',start)
intro=f"""## Latest C9 playtest: P144.25 Mythic Realms dev4 Unified

[Download complete 8-JAR installer]({URL}) · [Release]({RELEASE}) · [Vietnamese boss guide](C9_MYTHIC_REALMS_VI.md) · [Native QA](C9_MYTHIC_REALMS_DEV4_QA.md)
- Minecraft 26.3, Fabric Loader 0.20.1+, Java 25. Six EverTerra modules plus Fabric API 0.166.0+26.3 and GeckoLib 5.5.7, both included. Extract ZIP and copy all eight JARs from mods/ into a new instance. Do not install separate Fenrir, Root Abyss or Zhulong JARs.
- Fenrir alpha41 in Midgard and Nidhogg alpha9 with Root Abyss Legendary alpha41 gear; Zhulong alpha5 in Taixu, latest four Olympian armor meshes. Zeus/Poseidon/Chronos share Olympus, Hades in Underworld, Chaos above Crown. Eight mythic bosses; no change to Taixu sky.
- Integrated native test: three boss registrations, four Legendary items, four Divine armor models, all 12 Zhulong skills / 3 phases / victory and return passed. Fresh worlds recommended; not a performance certification.
- [Player handbook](EVERTERRA_GUIDE_VI.md) · [71 active recipes + 3 optional-pack recipes](EVERTERRA_RECIPES_VI.md) · [Loot / item IDs](EVERTERRA_LOOT_VI.md).
- [Previous Mythic Realms dev1 rollback](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-c9-preview.144.25-mythic-realms.dev1).

"""
wr('README.md',s[:start]+intro+s[end:])
s=rd('HANDOFF.md')
wr('HANDOFF.md',f'# Current C9 checkpoint: Mythic Realms dev4 Unified\n\n{RELEASE}\n8 JARs, embedded Fenrir alpha41, Root Abyss alpha41, Zhulong alpha5. QA: [dev4](C9_MYTHIC_REALMS_DEV4_QA.md), ZIP SHA-256 `{sha(pack)}`. Preserve local saves. Historical checkpoints below.\n\n'+s)
# Keep standalone/prototype guides historical instead of giving obsolete install directions up front.
for f in ('fenrir/README.md','root-abyss/README.md','zhulong/README.md'):
 s=rd(f)
 wr(f,f'> **C9 dev4 Unified đã tích hợp module này.** Khi chơi mod nền, dùng [FULL-INSTALL]({URL}) và [cẩm nang hiện tại](../C9_MYTHIC_REALMS_VI.md); không cài add-on rời. Phần bên dưới mô tả bản prototype lịch sử.\n\n'+s)
body=f"""## P144.25 Mythic Realms dev4 Unified — Minecraft 26.3

Nidhogg + Fenrir + Zhulong trong cùng C9; bốn trang bị Legendary mới và bốn bộ phận giáp thần thoại đã duyệt. Giữ đủ năm boss Hy Lạp và bố trí 25 công trình dev1. 
**Tải FULL-INSTALL.zip**, giải nén, chép đủ 8 JAR trong mods/. Fabric Loader 0.20.1+, Java 25, không cần chỉnh JVM độ cao ở client. Tạo world Nine Heavens mới và sao lưu world cũ.

### Tất cả mod bắt buộc (đã kèm)
"""+'\n'.join('- `'+p.name+'`' for p in jars)+f"""

Fenrir/Root Abyss/Zhulong đã nhúng vào C9, không cài riêng. LowSpec, Sodium, Better Combat, Trinkets là tùy chọn.
Cẩm nang: [Boss và tiến trình](https://github.com/minh158246/EverTerra/blob/main/C9_MYTHIC_REALMS_VI.md) · [Cẩm nang tổng](https://github.com/minh158246/EverTerra/blob/main/EVERTERRA_GUIDE_VI.md) · [Loot](https://github.com/minh158246/EverTerra/blob/main/EVERTERRA_LOOT_VI.md) · [Recipe](https://github.com/minh158246/EverTerra/blob/main/EVERTERRA_RECIPES_VI.md)
QA: OpenGL, 3 boss đăng ký, 4 gear Legendary, 4 mesh thần thoại, 12 chiêu Chúc Long / 3 pha / hạ boss / dọn va chạm / trở về Taixu PASS. Không cam kết FPS, shader, mọi tổ hợp mod hoặc di trú save.
FULL-INSTALL SHA-256: `{sha(pack)}`. Các JAR riêng có SHA256.txt. Rollback: [Mythic Realms dev1](https://github.com/minh158246/EverTerra/releases/tag/v1.0.0-c9-preview.144.25-mythic-realms.dev1).
"""
(PUB/'RELEASE.md').write_text(body,encoding='utf8')
print('DOCS',len(recipes),len(optional),len(loot),len(lang))
