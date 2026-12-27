from pathlib import Path
import json,math,wave,struct,random,subprocess,tempfile
# Original ambient score in four synchronized additive 16s stems. No borrowed melodies or samples.
base=Path('src/main/resources/assets/everterra_next');folder=base/'sounds/chaos_origin';folder.mkdir(parents=True,exist_ok=True)
rate=22050;dur=16;N=rate*dur;T=2*math.pi;reg=json.loads((base/'sounds.json').read_text());chords=[[38,45,50,53,57,64],[41,48,53,57,60,67],[34,41,46,50,53,60],[43,50,55,58,62,69]]
def hz(m):return 440*2**((m-69)/12)
for stem in range(4):
 rng=random.Random(13614+stem);raw=bytearray();noise=0
 for n in range(N):
  t=n/rate;bar=int(t/4)%4;u=t%4;notes=chords[bar];edge=min(1,u/.8,(4-u)/.9);beat=t%0.5;slow=t%2
  if stem==0:
   value=0
   for j,m in enumerate(notes):
    f=hz(m);value+=(math.sin(T*f*t+.12*math.sin(T*.13*t+j))+.32*math.sin(T*f*2*t+j))*(.028 if j<2 else .017)
   value*=math.sin(math.pi*min(1,u/4))**.25;value+=.045*math.sin(T*hz(notes[0]-12)*t)*edge
  elif stem==1:
   noise=.88*noise+.12*rng.uniform(-1,1);k=math.sin(T*(52*beat+4*(1-math.exp(-beat*25))))*math.exp(-beat*9)*min(1,beat/.008)
   value=.12*k*(1 if int(t*2)%4 in (0,3) else .42)+.08*noise*math.exp(-(t%0.25)*22)+.035*math.sin(T*hz(notes[1])*t)*math.exp(-beat*4)*min(1,beat/.02)
  elif stem==2:
   value=0
   for j,m in enumerate(notes[2:]):
    f=hz(m);mod=.15*math.sin(T*.19*t+j);value+=(math.sin(T*f*t+mod)+.31*math.sin(T*f*2*t+.25*math.sin(T*2.8*t))+ .20*math.sin(T*f*3*t))* .022
   value*=edge*(.67+.33*math.sin(T*.25*t)**2)
  else:
   noise=.82*noise+.18*rng.uniform(-1,1);value=.13*math.sin(T*(38*slow+13*(1-math.exp(-slow*5))))*math.exp(-slow*2.7)*min(1,slow/.015)+.08*noise*math.exp(-beat*12)
   value+=.045*math.sin(T*hz(notes[0]-12)*t)*edge+.035*math.sin(T*hz(notes[3])*t+.6*math.sin(T*.75*t))*edge
  env=min(1,t/.18,(dur-t)/.18);raw.extend(struct.pack('<h',round(30000*math.tanh(value*env))))
 with tempfile.NamedTemporaryFile(suffix='.wav',delete=False) as f:src=Path(f.name)
 with wave.open(str(src),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate);w.writeframes(raw)
 out=folder/f'stem_{stem+1}.ogg';subprocess.run(['ffmpeg','-v','error','-y','-i',str(src),'-c:a','libvorbis','-q:a','5',str(out)],check=True);src.unlink();reg[f'chaos.origin.music.{stem}']={'sounds':[{'name':f'everterra_next:chaos_origin/stem_{stem+1}','stream':True}]}
(base/'sounds.json').write_text(json.dumps(reg,indent=2)+'\n');print('Original four synchronized phase music stems')
