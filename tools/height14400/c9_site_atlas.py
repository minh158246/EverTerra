"""Self-contained map of audited deterministic C9 landmark coordinates."""
from pathlib import Path
from collections import Counter
import csv,html,sys
src,out=map(Path,sys.argv[1:3]);seed,ax,az,radius=map(int,sys.argv[3:7])
rows=[{k:(v if k=='scale' else int(v)) for k,v in r.items()} for r in csv.DictReader(src.open(encoding='utf-8-sig'))]
realms=['Nether Root','Root Underworld','Mortal Midgard','End Taixu','Kunlun Jotun','Penglai Alfheim','Olympus Heavenly Court','Shanhai Beast Frontier','Immortal Spirit Forest','Yggdrasil Crown']
names=['Forge / lava station','Crypt / underworld hall','Longhouse / farm','Void spire','Mountain monastery','Harbor / water pavilion','Columned court','Beast camp','Spirit grove','Orrery / crown observatory']
scales={'SMALL':('#95d6bd',9),'MEDIUM':('#79b9fa',17),'LARGE':('#ffe1a2',31),'GREAT':('#f29dcd',55)}
sections=[]
for i,realm in enumerate(realms):
    rr=[r for r in rows if r['realm']==i]
    counts=Counter(x['scale'] for x in rr)
    summary=' | '.join(f'{key.title()}: {counts[key]}' for key in scales)
    svg=[f'<svg viewBox="{-radius-35} {-radius-35} {2*radius+70} {2*radius+70}" aria-label="{realm}">',f'<circle r="{radius}" fill="#15252f" stroke="#638393" stroke-width="2" stroke-dasharray="10 12"/>',f'<path d="M{-radius} 0H{radius} M0 {-radius}V{radius}" fill="none" stroke="#34505c" stroke-width="2"/>','<circle r="13" fill="#f8f2d6"/><text x="20" y="-8" fill="#f8f2d6" font-size="24">Heart</text>',f'<text x="0" y="{-radius-10}" fill="#bdd1d8" font-size="21" text-anchor="middle">North (-Z)</text>']
    data=[]
    for n,r in enumerate(rr):
        color,_=scales[r['scale']]
        x,z=r['relative_x'],r['relative_z']
        side=max(r['diameter'],13)
        xyz=f'{r["world_x"]} {r["world_y"]} {r["world_z"]}'
        idx=f's{i}-{n}'
        desc=f'{realm} / {r["scale"]} / {xyz}'
        svg.append(f'<a href="#{idx}" onclick="document.getElementById(\'d{i}\').open=true"><rect x="{x-side/2}" y="{z-side/2}" width="{side}" height="{side}" rx="2" fill="{color}" stroke="#10171f" stroke-width="1"><title>{html.escape(desc)}</title></rect></a>')
        data.append(f'<tr id="{idx}"><td><span style="color:{color}">&#9679;</span> {r["scale"].title()}</td><td>{r["diameter"]} x {r["diameter"]}</td><td>{xyz}</td><td><code>/tp @s {xyz}</code></td></tr>')
    svg.append('</svg>')
    sections.append(f'<section id="realm{i}"><h2>{i} / {realm}</h2><p>{names[i]} &bull; {len(rr)} sites &bull; {summary}</p><div class="grid">{"".join(svg)}<details id="d{i}"><summary>Coordinates ({len(rr)})</summary><div class="scroll"><table><thead><tr><th>Scale</th><th>Blocks</th><th>X Y Z</th><th>OP test command</th></tr></thead><tbody>{"".join(data)}</tbody></table></div></details></div></section>')
nav=''.join(f'<a href="#realm{i}">{i}</a>' for i in range(10))
legend=' '.join(f'<span style="color:{color}">&#9679; {key.title()}</span>' for key,(color,_) in scales.items())
doc='''<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>EverTerra | Atlas of Nine Heavens</title><style>
body{background:#0b1720;color:#e9f0f2;margin:0 auto;max-width:1400px;padding:24px;font:16px/1.55 system-ui,sans-serif}h1{font-size:clamp(30px,5vw,56px);line-height:1.1;letter-spacing:-.04em}h2{font-size:25px;line-height:1.2;margin:0}section{border-top:1px solid #385362;padding:28px 0;scroll-margin-top:76px}p{color:#b9cbd2}nav{position:sticky;top:0;padding:12px 0;background:#0b1720;display:flex;gap:8px;flex-wrap:wrap;z-index:2}nav a{display:inline-block;border:1px solid #3a5865;padding:4px 13px;color:#c7e4e8;border-radius:5px;text-decoration:none}.grid{display:grid;grid-template-columns:minmax(240px,1fr) minmax(300px,1.25fr);gap:22px}svg{width:100%;background:#101f2a;border-radius:8px}details{background:#142733;padding:14px;border-radius:8px}summary{cursor:pointer;color:#fff}.scroll{overflow:auto;max-height:450px}table{border-collapse:collapse;width:100%;font-size:13px}th,td{text-align:left;padding:8px;border-bottom:1px solid #35505f}tr:target{background:#435b45}code{white-space:nowrap}.legend span{margin-right:20px}small{color:#91b7c9;letter-spacing:.13em}@media(max-width:850px){.grid{grid-template-columns:1fr}}
</style></head><body><small>EVERTERRA NEXT / C9</small><h1>Atlas of Nine Heavens</h1>'''
doc+=f'<p>Seed {seed} | Yggdrasil X {ax}, Z {az} | Nominal radius {radius} | {len(rows)} procedural landmark positions.</p><p>Map from actual generator, not a rendered terrain map. Click markers for coordinates. The map applies only to this seed/layout. Other seeds: <code>/c9 locate site &lt;realm&gt; &lt;small|medium|large|great&gt;</code>. Use OP travel commands only in a test world.</p><p class="legend">{legend}</p><nav>{nav}</nav>{"".join(sections)}<p>Y is the platform floor +1. Not every exported location has been visited in-game. Great sites in Midgard, Kunlun and Olympus may use an adapted 85x85 blueprint by BuildSchem (CC BY 4.0); other Great sites are 55x55. The current file is P144.12.</p></body></html>'
out.write_text(doc,encoding='utf8')
print(f'ATLAS {len(rows)} sites; {out}')
