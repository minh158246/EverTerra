"""Offline guide for the captured seed. Source coordinates come from the shipped C9 planner."""
from pathlib import Path
import csv
import math
import sys

folder=Path(sys.argv[1])
revision=next((folder/'modules').glob('everterra-c9-*.jar')).stem.split('preview.')[1]
rows=list(csv.DictReader((folder/'seed42.csv').open(encoding='utf-8-sig')))
names=['Nether Root','Root Underworld','Mortal Midgard','End Taixu','Kunlun Jotun',
       'Penglai Alfheim','Olympus Heavenly Court','Shanhai Beast Frontier','Immortal Spirit Forest','Yggdrasil Crown']
features=['Lò luyện','Bia đá linh hồn','Chợ ngoài trời','Vòm tinh thể','Tháp canh',
          'Hải đăng','Sảnh cột','Trại lều','Vườn anh đào','Đài thiên văn']
color={'SMALL':'#5ba399','MEDIUM':'#93cfee','LARGE':'#fabd73','GREAT':'#dd96c0','FIELD':'#fff49a'}
sizes=['Nhỏ','Vừa','Lớn','Rất lớn','Trên đất khô']
legend=''.join(f'<span style="color:{col}">● {name}</span>' for col,name in zip(color.values(),sizes))
nav=''.join(f'<a href="#r{i}">{i} · {name}</a>' for i,name in enumerate(names))
gallery=''.join(f'<a href="#r{i}"><img alt="{name}" src="views/material-{i}.png"><b>{i} · {name}</b></a>'
                for i,name in enumerate(features))
parts=[]
for i,name in enumerate(names):
    group=[r for r in rows if int(r['realm'])==i]
    field=0
    markers=[]
    lines=[]
    for n,r in enumerate(group):
        x,z=int(r['relative_x']),int(r['relative_z'])
        xyz=f'{int(r["world_x"])} {int(r["world_y"])} {int(r["world_z"])}'
        kind=r['scale']
        key=f'q{i}-{n}'
        size=sizes[list(color).index(kind)]
        if kind=='FIELD':
            field+=1
            cmd=f'/c9 vista {i} {field}'
            label=f'{features[i]} {field}'
            if i==2:label+=f' · {r["diameter"]}×{r["diameter"]}'
            shape=f'<circle cx="{x}" cy="{z}" r="19" stroke="#302614" stroke-width="4"/>'
        else:
            cmd='/tp @s '+xyz
            label=size
            w=max(16,int(r['diameter']))
            shape=f'<rect x="{x-w/2}" y="{z-w/2}" width="{w}" height="{w}" rx="3"/>'
        markers.append(f'<a href="#{key}" fill="{color[kind]}"><title>{label} · {cmd}</title>{shape}</a>')
        lines.append((kind!='FIELD',f'<tr id="{key}"><td>{label}</td><td>{round(math.hypot(x,z))}</td><td><code>{cmd}</code></td></tr>'))
    lines.sort(key=lambda p:p[0])
    market='' if i!=2 else """<p>Quảng trường có tám sạp, một đài phun nước và nhà hội. Hai ảnh dưới đây cho thấy mặt đường ở cổng và quầy bán hàng.</p>
<div class="pair"><a href="views/land-entry-2.png"><img loading="lazy" alt="Cổng chợ" src="views/land-entry-2.png"></a>
<a href="views/market-stall.png"><img loading="lazy" alt="Quầy hàng" src="views/market-stall.png"></a></div>"""
    parts.append(f"""<section id="r{i}"><h2>{i} · {name}</h2>
<p>{len(group)-field} điểm trên đảo và {field} công trình trên nền đất. Xem {features[i].lower()} bằng <code>/c9 vista {i}</code>.</p>
<a href="views/material-{i}.png"><img loading="lazy" alt="Lối vào {features[i].lower()}" src="views/material-{i}.png"></a>
<div class="pair"><a href="views/land-{i}.png"><img loading="lazy" alt="{features[i]}" src="views/land-{i}.png"></a>
<svg viewBox="-760 -760 1520 1520" role="img" aria-label="Sơ đồ {name}">
<circle r="736" fill="#1b3136" stroke="#477674" stroke-width="3"/>
<path d="M-736 0H736M0 -736V736" stroke="#477674" stroke-width="3"/>
<circle r="30" fill="none" stroke="white" stroke-width="5"/>{''.join(markers)}</svg></div>
{market}<div class="table"><table><thead><tr><th>Điểm</th><th>Cách tâm (block)</th><th>Lệnh</th></tr></thead><tbody>
{''.join(line for _,line in lines)}</tbody></table></div></section>""")
page=f"""<!doctype html><html lang="vi"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Cửu Thiên · Seed 42</title><style>
body{{margin:3rem auto;padding:0 4%;max-width:1080px;background:#0c1b21;color:#cde4da;font:16px/1.55 system-ui}}
h1,h2{{color:#fff4d2;line-height:1.25}}h1{{font-size:clamp(2em,6vw,4em);margin:.4em 0}}span,nav a{{display:inline-block;margin:4px 16px 4px 0}}
a,code{{color:#ffdc97}}code{{white-space:nowrap}}section{{padding-top:16px;margin-top:35px;border-top:1px solid #416365}}
.pair{{display:grid;grid-template-columns:1.65fr 1fr;align-items:center;gap:12px}}svg,img{{width:100%}}.table{{max-height:18rem;overflow:auto}}
table{{width:100%;text-align:left;border-collapse:collapse}}td,th{{padding:8px;border-bottom:1px solid #305054}}
th{{position:sticky;top:0;background:#13272c}}tr:target{{background:#245052}}tr{{scroll-margin-top:52px}}
@media(max-width:680px){{.pair{{grid-template-columns:1fr}}code{{font-size:13px}}}}</style>
<style>
.gallery{{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,290px),1fr));gap:14px;margin-top:12px}}
.gallery a{{background:#152932;border:1px solid #31515a;text-decoration:none;display:block}}
.gallery a:hover,.gallery a:focus{{border-color:#ffdc97}}
.gallery b{{display:block;padding:4px 12px 12px}}.gallery img{{aspect-ratio:16/9;display:block}}
.tabs{{display:flex;gap:8px;margin-top:24px}}button{{background:#152932;border:1px solid #31515a;color:#eee;padding:10px;font:inherit;cursor:pointer}}
button[aria-pressed="true"]{{color:#112327;background:#ffdc97}}
</style>
<p>EVERTERRA NEXT · P{revision} · NINE HEAVENS</p><h1>Những vùng đất quanh Yggdrasil</h1>
<p>Seed 42 · Tâm X −15192, Z 8712 · Bán kính 736. Sơ đồ vị trí từ bộ sinh thế giới. Vòng trắng đánh dấu trục cây, phía trên là hướng Bắc. Bấm một điểm để tìm lệnh tương ứng.</p>
<p>Dùng Creative hoặc Spectator có quyền lệnh. <code>/c9 vista</code> đưa bạn tới bên ngoài cây. Các lệnh vista theo tầng tự tính vị trí cho seed hiện tại. Tọa độ /tp chỉ áp dụng cho seed và cấu hình trên.</p>
<p>Ảnh trong Minecraft tại công trình mặt đất đầu tiên của từng vùng. Ảnh lớn cho thấy lối vào, bên dưới là toàn cảnh và bản đồ. Các điểm còn lại do mô hình tính, chưa đi hết trong game.</p>
<div class="tabs"><button aria-pressed="true" data-view="material">Lối vào</button>
<button aria-pressed="false" data-view="land">Nhìn từ trên cao</button></div>
<div class="gallery">{gallery}</div>
<script>
for(const b of document.querySelectorAll('.tabs button')) b.onclick=()=>{{
  for(const s of document.querySelectorAll('.tabs button')) s.setAttribute('aria-pressed',String(s===b));
  document.querySelectorAll('.gallery img').forEach((im,i)=>im.src='views/'+b.dataset.view+'-'+i+'.png');
}};
</script>
<nav>{nav}</nav><p>{legend}</p>{''.join(parts)}</html>"""
(folder/'Atlas-Seed42.html').write_text(page,encoding='utf8')
