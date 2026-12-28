"""Assemble real Minecraft framebuffer clips; no synthetic frames or added music."""
from pathlib import Path
import json,subprocess,sys
BASE=Path(sys.argv[1]); OUT=Path(sys.argv[2]); OUT.mkdir(parents=True,exist_ok=True)
ff='ffmpeg'; probe='ffprobe'
BOSSES={'zeus':('ZEUS - LORD OF THE STORM',['Sky Verdict','Thunderstep','Storm Crown','Heavenfall','Olympian Judgment']),
 'poseidon':('POSEIDON - EARTH-SHAKER',['Tidal Spear','Whirlpool Command','Earth-Shaker','Abyssal Wall','World Flood']),
 'hades':('HADES - KING OF THE UNDERWORLD',['Stygian Cleave','Soul Chain','Underworld Gate','Styx Eruption',"King's Sentence"])}
colors={'zeus':'0xffd56b','poseidon':'0x55e5eb','hades':'0xb9a1ff'}
def info(p):
 return json.loads(subprocess.check_output([probe,'-v','error','-show_streams','-show_format','-of','json',str(p)]))
def make(boss):
 title,skills=BOSSES[boss];inputs=[]
 clips=[('00-awakening.mp4','Awakening')]
 if (BASE/boss/'00-portrait.mp4').exists(): clips.append(('00-portrait.mp4','Deity model - close view'))
 clips += [('01-motion.mp4','Movement & locomotion')]+[(f'{idx+2:02d}-skill{idx}.mp4',label) for idx,label in enumerate(skills)]
 for filename,label in clips:
    p=BASE/boss/filename
    if not p.exists():raise FileNotFoundError(p)
    data=info(p); v=data['streams'][0];assert float(data['format']['duration'])>1 and v['codec_type']=='video',(p,data)
    inputs.append((p,label,float(data['format']['duration'])))
 # each clip re-encoded with a small lower-third identifier, no scene cropping or invented effects.
 cmd=[ff,'-hide_banner','-v','error','-y']; filters=[]
 for i,(p,label,dur) in enumerate(inputs):
    cmd+=['-i',str(p)]
    label_file=OUT/f'{boss}-{i:02d}-label.txt';label_file.write_text(label,encoding='utf-8')
    # using filter script with textfile avoids apostrophe escaping in skill names
    tf=str(label_file.resolve()).replace('\\','/').replace(':',r'\:')
    font='C\\:/Windows/Fonts/arialbd.ttf'
    filter0=(f"[{i}:v]fps=20,scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2,setsar=1,setpts=PTS-STARTPTS,"
      f"drawbox=x=22:y=602:w=630:h=92:color=black@0.62:t=fill,"
      f"drawbox=x=22:y=602:w=5:h=92:color={colors[boss]}:t=fill,"
      f"drawtext=fontfile='{font}':text='{title}':x=42:y=614:fontsize=22:fontcolor={colors[boss]},"
      f"drawtext=fontfile='{font}':textfile='{tf}':x=42:y=647:fontsize=25:fontcolor=white,"
      f"drawtext=fontfile='{font}':text='EVER TERRA  /  PREVIEW 118':x=w-tw-28:y=25:fontsize=17:fontcolor=white:box=1:boxcolor=black@0.4:boxborderw=7[v{i}]")
    filters.append(filter0)
 filters.append(''.join(f'[v{i}]' for i in range(len(inputs)))+f'concat=n={len(inputs)}:v=1:a=0[out]')
 filterfile=OUT/f'{boss}-filter.txt';filterfile.write_text(';\n'.join(filters),encoding='utf-8')
 output=OUT/f'Preview118-{boss.title()}-Review.mp4'
 cmd+=['-filter_complex',';'.join(filters),'-map','[out]','-c:v','libx264','-preset','fast','-crf','24','-threads','3','-pix_fmt','yuv420p','-movflags','+faststart',str(output)]
 subprocess.run(cmd,check=True)
 data=info(output);expected=sum(x[2] for x in inputs);actual=float(data['format']['duration']);assert abs(expected-actual)<1,(expected,actual)
 print(f'{boss}: {actual:.2f}s {output.stat().st_size} bytes')
 return output
selected=sys.argv[3:] or list(BOSSES)
files=[make(b) for b in selected]
if len(files)>1:
 listfile=OUT/'concat-review.txt';listfile.write_text('\n'.join("file '"+str(x.resolve()).replace('\\','/')+"'" for x in files)+'\n',encoding='utf-8')
 final=OUT/'Preview118-Three-Mini-Bosses-Review.mp4'
 subprocess.run([ff,'-hide_banner','-v','error','-y','-f','concat','-safe','0','-i',str(listfile),'-c','copy','-movflags','+faststart',str(final)],check=True)
 d=info(final);print(f'FINAL {final} {float(d["format"]["duration"]):.2f}s {final.stat().st_size} bytes')
