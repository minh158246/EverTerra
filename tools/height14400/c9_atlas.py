"""Write a local, offline tour from the actual Survival run and its inspect output."""
from html import escape
import re


def tour(client, images, shrines=None):
    log = (client / 'logs/latest.log').read_text(encoding='utf-8', errors='replace')
    arrivals = [int(n) for n in re.findall(r'C9 CLIENT REAL NODE (-?\d+) ', log)]
    entries = re.findall(r'System chat: C9 · ([^·\r\n]+) · (\d\d:\d\d) · (\w+) (\d+)% · (-?\d+)°C', log)
    if arrivals != [2, 1, 0, 3, 4, 5, 6, 7, 8, 9, -1] or len(entries) != 10:
        raise RuntimeError('Require ten actual /c9 inspect samples and safe return')
    labels = {'ash':'Tro', 'soul':'Lửa linh hồn', 'breeze':'Gió', 'rift':'Khe nứt',
              'thunder':'Giông tuyết', 'tide':'Thủy triều', 'storm':'Bão',
              'spores':'Bào tử', 'pollen':'Phấn hoa', 'stars':'Ánh sao'}
    links, sections = [], []
    def picture(name, title, folder=images):
        return f'<img src="{escape(folder)}/{name}.png" width="1280" height="720" loading="lazy" alt="{escape(title)}">'
    for i, (name, clock, weather, strength, temp) in zip(arrivals, entries):
        title = (f'Tầng {i}' if i else 'Nether Root')
        links.append(f'<a href="#r{i}">{title}</a>')
        y = (i or -1) * 1536
        extra = ''
        if shrines:
            extra = ('<details><summary>Xem điện Norn Sigil · 48 block về phía đông</summary>'
                     '<p>Góc nhìn Spectator ở lần chạy riêng trên cùng seed. Giờ và thời tiết phía trên là lúc tới Heart.</p>'
                     + picture(f'shrine-{i}', 'Điện '+name, shrines) + '</details>')
        sections.append(f'<section id="r{i}"><header><b>{title} · Y {y}</b><span>{clock} · {labels[weather]} {strength}% · {temp} °C</span></header>'
                        f'<h2>{escape(name)}</h2>{picture(f"node-{i}",name)}{extra}</section>')
        if i == 8:
            sections.append('<section><h2>Làng trên cành</h2><p>Điểm đứng ở X −15070, Y 12425, Z 9726. Cư dân được ghi nhận qua nhịp chạy của máy chủ.</p>'
                            +picture('branch-village-8-roofs','Mái làng trên cành tầng 8')+'</section>')
    return """<!doctype html><html lang="vi"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Cửu Thiên · Hành trình qua các tầng</title>
<style>
body{background:#101d20;color:#f1f4e6;margin:auto;max-width:1040px;padding:24px;font:16px/1.55 system-ui,sans-serif}
h1,h2{font:normal clamp(28px,4vw,44px)/1.15 Georgia,serif;margin:.4em 0}h2{font-size:30px}
nav{position:sticky;top:0;background:#101d20;padding:10px 0;display:flex;gap:6px;overflow:auto}
nav a{white-space:nowrap;padding:7px 12px;border:1px solid #436462;border-radius:20px;color:#d7e8bc;text-decoration:none}
nav a:hover,nav a:focus{background:#d7e8bc;color:#101d20}section{scroll-margin-top:72px;padding:20px 0;border-top:1px solid #348078}
img{border-radius:10px;width:100%;height:auto}header{display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;color:#cae5a7}
p,span{color:#bfd4d7}small{letter-spacing:.13em;color:#bce3c2}
summary{cursor:pointer;color:#d7e8bc;font-weight:600;padding:12px 0}
</style><small>EVERTERRA NEXT / NINE HEAVENS</small>
<h1>Hành trình qua các tầng</h1>
<p>Ảnh chụp Minecraft 26.3 ở seed 42 theo thứ tự mở điện. Giờ, thời tiết và nhiệt độ lấy từ lệnh /c9 inspect tại từng điểm. Các giá trị sẽ thay đổi khi chơi. Tầng 0 là Nether Root nằm bên dưới Cửu Thiên.</p>
<nav>""" + ''.join(links) + '</nav>' + ''.join(sections) + '<p>Trở về Heart ở Y 100.</p></html>'
