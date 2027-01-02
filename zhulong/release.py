"""Package only artifacts that match the two isolated QA runs."""
from build import root,base,mods,gecko,deps
import sys,hashlib,zipfile,re,json
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
tag,seed=sys.argv[1:3]
assert re.fullmatch('[a-z]+[0-9]+',tag)
work=root/'build/zhulong'/tag
out=base/'build'/tag
client=work/'client-taixu'
server=work/f'server{int(seed)}'/'qa-bell'
c=(client/'stdout.txt').read_text(errors='replace')
create=(server/'create.log').read_text(errors='replace')
reload=(server/'reload.log').read_text(errors='replace')
assert 'ZHU CLIENT PASS' in c and c.count('ZHU ART ')==12
assert 'C9 AUDIT PASS create' in create and 'ZHU pool freeze/thaw PASS' in create
assert 'C9 AUDIT PASS reload' in reload
boss=out/f'zhulong-taixu-{tag}+mc26.3.jar'
assert (out/'SHA256.txt').read_text().split()[0]==sha(boss)
with zipfile.ZipFile(boss) as z:
    assert z.testzip() is None
    assert json.loads(z.read('zhulong.mixins.json'))['client']==['QuakeMixin']
    for file in z.namelist():
        if file.endswith('.class'):
            assert not any(symbol in z.read(file) for symbol in [b'SkyRenderState',b'FogRenderer',b'LightmapRenderState',b'setDarkenScreen'])
    for view in ['before','daybreak_gaze','nightfall_nine_darknesses','eclipse_judgment']:
        assert (client/f'taixu-{view}.png').is_file()
    info=json.loads(z.read('fabric.mod.json'))
    assert info['id']=='zhulong' and not any(n.endswith(('ZhuTest.class','Audit.class')) for n in z.namelist())
    cues=json.loads(z.read('assets/zhulong/sounds.json'))
    assert len(cues)==30 and len({hashlib.sha256(z.read('assets/zhulong/sounds/'+key+'.ogg')).digest() for key in cues})==30
    animations=json.loads(z.read('assets/zhulong/geckolib/animations/zhulong.animation.json'))['animations']
    for skill in re.findall(r'ZHU ART (\w+)',c):
        key=re.sub('([a-z])([A-Z])',r'\1_\2',skill).lower()
        assert 'animation.zhulong.'+key in animations and key in cues
for f in [boss,*deps]:
    assert sha(f)==sha(client/'mods'/f.name)==sha(server/'mods'/f.name),f
old={}
for line in (mods/'SHA256.txt').read_text(encoding='utf-8-sig').splitlines():
    checksum,n=line.split()
    assert '/' not in n and '\\' not in n and n.endswith('.jar') and sha(mods/n)==checksum
    old[n]=mods/n
assert len(old)==7 and all(f.name in old for f in deps[1:])
assert 'fabric-api-0.166.0+26.3.jar' in old
with zipfile.ZipFile(gecko) as z:license=z.read('LICENSE.txt')
def readings(log):
    return '\n'.join(x.split('[STDOUT]: ')[-1] for x in log.splitlines() if 'ZHU ' in x or 'C9 AUDIT PASS' in x)
stalls=re.findall(r'Running (\d+)ms or \d+ ticks behind',c)
report=f"""# Chúc Long {tag} • Taixu

JAR đã thử là `{boss.name}`. SHA-256 `{sha(boss)}`.

## Minecraft 26.3 với Fabric Loader 0.20.1

Client OpenGL dùng preset Nine Heavens và seed 42, khoảng nhìn 5 chunk, giới hạn 40 FPS, tắt sinh mob tự nhiên. Bài thử dùng Survival có lệnh, tăng máu nhân vật và chọn từng chiêu để chụp ảnh. Tới tầng 3, vào Chung Sơn, dùng chuông bằng tay chính, kiểm tra không gọi trùng, gây sát thương qua vùng cuối đuôi có thể đánh trúng, qua hai ngưỡng chuyển pha, hạ boss, kiểm tra dọn vùng va chạm và trở về Tâm Taixu. Số máu in sau mỗi chiêu là máu người thử ở cuối lượt.

```text
{readings(c)}
```

## Máy chủ riêng

World thử có seed {seed}. Đo độ khớp của 81 đoạn sống lưng và khoảng cách từ phần đuôi mới đến đầu, vị trí vai đối xứng, độ dài hai đoạn xương của từng chân, độ cao bàn chân và tư thế bắt đầu ngã. Mỗi chiêu được kiểm tra tại những pha cho phép dùng chiêu đó. Thử vùng trúng đòn và vùng tránh, đóng băng và tan băng, lưu giữa Winter Breath, khởi động lại và đọc UUID, máu, pha, chiêu và thời điểm đang thi triển.

```text
{readings(create)}
{readings(reload)}
```

## Phạm vi còn lại

- Có {len(stalls)} cảnh báo máy chủ tích hợp chậm nhịp trong lượt chạy, cao nhất {max([0,*map(int,stalls)])} ms. Hai tiến trình kiểm thử có chạy đồng thời. Số này gồm cả thời gian sinh và nạp world, không thể dùng làm chi phí riêng của boss. Chưa đo FPS trong một trận đấu tự do.
- Các bài thử dùng bộ mod nền alpha41 và Fabric API 0.166.0+26.3 từ môi trường phát triển. Gói cài đóng lại cùng bản mod và cùng phiên bản API. Chưa thử mọi tổ hợp shader, Sodium, Better Combat, mạng nhiều người hay chuyển đổi save cũ.
- Thử có điều khiển, chưa xác minh độ khó bằng trận Survival bình thường. Thân và móng sử dụng lưới chuyển động phía client và vùng nhận đòn xấp xỉ. Râu, bờm, sừng, chót đuôi là chi tiết trang trí. Hiệu ứng nhật thực và chuyển mùa nằm trên boss và trong sân. Night Seal vẫn làm giảm tầm nhìn tạm thời khi người chơi trúng đòn.
- Bộ ảnh taixu-*.png dùng chung góc máy trước khi triệu hồi, khi mở mắt, khi nhắm mắt và lúc nhật thực. JAR không còn can thiệp vào kết xuất trời, sương và ánh sáng của Taixu. Log máy thử có cảnh báo tùy chọn lọc ảnh và dịch vụ tài khoản ngoại tuyến, cả hai bài chạy vẫn hoàn tất.
"""
if (out/'TAIXU.md').exists():
    report+='\n'+(out/'TAIXU.md').read_text(encoding='utf-8')
(out/'TEST.md').write_text(report,encoding='utf-8')
targets=[]
for kind in ('ADDON','FULL'):
    files=[boss,gecko]+(list(old.values()) if kind=='FULL' else [])
    f=out/f'Zhulong-Taixu-{tag}-26.3-{kind}.zip'
    checks=''.join(sha(p)+'  mods/'+p.name+'\n' for p in files)
    with zipfile.ZipFile(f,'x',compression=zipfile.ZIP_STORED) as z:
        for p in files:z.write(p,'mods/'+p.name)
        z.write(base/'README.md','HUONG-DAN.md')
        z.write(out/'TEST.md','TEST.md')
        z.writestr('GeckoLib-LICENSE.txt',license)
        z.writestr('SHA256.txt',checks)
    with zipfile.ZipFile(f) as z:
        assert z.testzip() is None
        for p in files:assert hashlib.sha256(z.read('mods/'+p.name)).hexdigest()==sha(p)
    targets.append(f)
    print(kind,f,len(files),'mods',sha(f))
(out/'SHA256-ZIP.txt').write_text(''.join(sha(f)+'  '+f.name+'\n' for f in targets))
with zipfile.ZipFile(out/f'Zhulong-Taixu-{tag}-screenshots.zip','x',compression=zipfile.ZIP_STORED) as z:
    for p in sorted(client.glob('*.png')):
        assert p.read_bytes().startswith(b'\x89PNG')
        z.write(p,p.name)
    print('Screenshots',len(z.namelist()))
