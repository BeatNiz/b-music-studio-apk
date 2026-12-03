from pathlib import Path
import wave,subprocess
import numpy as np
from imageio_ffmpeg import get_ffmpeg_exe
p=Path(__file__).parent
notes={}
for midi,name in zip(range(48,70,3),'C3 Ds3 Fs3 A3 C4 Ds4 Fs4 A4'.split()):
 buf=subprocess.check_output([get_ffmpeg_exe(),'-v','error','-i',str(p/(name+'.mp3')),'-f','f32le','-ac','1','-ar','22050','-'])
 notes[midi]=np.frombuffer(buf,dtype='<f4')
sequence=[('F#m',[54,57,61]),('D',[54,57,62]),('A',[52,57,61]),('E5',[52,59,64]),('Gm',[55,58,62]),('Bb',[53,58,62]),('C',[52,55,60]),('Am',[52,57,60]),('F',[53,57,60]),('G',[55,59,62]),('Dm',[53,57,62]),('E',[52,56,59])]
for name,cents in [('piano',0),('piano_low',-43),('piano_high',43)]:
 audio=[];marks=[];clock=0
 for i,(chord,triad) in enumerate(sequence):
  n=int(22050*[.82,1.22,.96,.71][i%4]);y=np.zeros(n)
  for j,m in enumerate(triad):
   k=min(notes,key=lambda k:abs(k-m));s=notes[k];x=np.arange(n)*2**((m-k+cents/100)/12);y+=np.interp(x,np.arange(len(s)),s)
  y*=np.minimum(1,(n-np.arange(n))/300)
  marks.append(f'{round(clock*1000/22050)} {chord}');clock+=n;audio.append(y)
 y=np.concatenate(audio);d=p/'assets'
 with wave.open(str(d/(name+'.wav')),'wb') as w:w.setparams((1,2,22050,0,'NONE',''));w.writeframes((y*28000/max(abs(y))).astype('<i2').tobytes())
 (d/(name+'.txt')).write_text('\n'.join(marks)+f'\n{round(clock*1000/22050)} END')
