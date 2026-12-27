from pathlib import Path
import json,math,random,wave,struct,subprocess,tempfile
base=Path('src/main/resources/assets/everterra_next');folder=base/'sounds/chaos_origin';folder.mkdir(parents=True,exist_ok=True)
rate=24000;T=2*math.pi;names=['genesis','annihilation','void','space','reality','entropy','sea','absolute'];reg=json.loads((base/'sounds.json').read_text())
for index,name in enumerate(names):
 for kind in ['charge','impact']:
  dur=1.55 if kind=='charge' else 1.3;points=int(rate*dur);rng=random.Random(index*319+(0 if kind=='charge' else 9));samples=bytearray();prev=0
  for j in range(points):
   t=j/rate;u=t/dur;noise=rng.uniform(-1,1);prev=.83*prev+.17*noise
   if kind=='charge':
    env=math.sin(math.pi*u)**.85;f=43+index*9+(120+index*12)*u*u;harm=math.sin(T*(f*t*.65+36*t*t))+ .35*math.sin(T*((f*1.77)*t+17*t*t));v=env*(harm*.30+prev*.38+noise*.035)*(0.8+.2*math.sin(T*(3+index*.45)*t))
   else:
    env=math.exp(-4.8*u)*min(1,t/.013);f=35+index*6;v=env*(.34*math.sin(T*(f*t+12*(1-math.exp(-t*7))))+.17*math.sin(T*((f*2.6)*t))+prev*.6+noise*.12*(1-u))
   samples.extend(struct.pack('<h',int(26500*math.tanh(v))))
  with tempfile.NamedTemporaryFile(suffix='.wav',delete=False) as temp:src=Path(temp.name)
  with wave.open(str(src),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate);w.writeframes(samples)
  out=folder/f'{name}_{kind}.ogg';subprocess.run(['ffmpeg','-v','error','-y','-i',str(src),'-c:a','libvorbis','-q:a','5',str(out)],check=True);src.unlink()
  reg[f'chaos.origin.{index}.{kind}']={'sounds':[{'name':f'everterra_next:chaos_origin/{name}_{kind}','attenuation_distance':64}]}
(base/'sounds.json').write_text(json.dumps(reg,indent=2)+'\n')
print('Created 16 original category SFX')
