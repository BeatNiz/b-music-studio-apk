from pathlib import Path
import numpy as np,wave
out=Path(__file__).parent/'assets';out.mkdir(exist_ok=True);rate=22050
def make(name,symbols,durations,inversions,pluck,cents=0):
 data=[];labels=[];clock=0
 for index,(chord,secs,inv) in enumerate(zip(symbols.split(),durations,inversions)):
  root={'C':0,'C#':1,'D':2,'Eb':3,'E':4,'F':5,'F#':6,'G':7,'Ab':8,'A':9,'Bb':10,'B':11}[chord.rstrip('m5')]
  third=3 if chord.endswith('m') else 4
  voices=[48+root,48+root+third,48+root+7] if not chord.endswith('5') else [48+root,48+root+7,60+root]
  if inv: voices[0]+=12
  voices.sort()
  samples=round(secs*rate);ts=np.arange(samples)/rate;mix=np.zeros(samples)
  for j,note in enumerate(voices):
   t=np.maximum(0,ts-(.015*j if pluck else 0))
   freq=440*2**((note-69+cents/100)/12)
   for h,amp in enumerate(([1,.48,.34,.19,.18,.1] if pluck else [1,.32,.26,.1,.12]),1):
    mix+=(1.12 if j==0 else 1)*amp*np.sin(2*np.pi*freq*h*t)*np.minimum(1,t/.008)*np.exp(-t*(1.25 if pluck else .4))
  mix*=np.clip((secs-ts)/.018,0,1)
  labels.append(f'{round(clock*1000/rate)} {chord}');clock+=samples;data.append((mix*4200).astype('<i2'))
 with wave.open(str(out/(name+'.wav')),'wb') as w:w.setparams((1,2,rate,0,'NONE',''));w.writeframes(b''.join(x.tobytes() for x in data))
 (out/(name+'.txt')).write_text('\n'.join(labels)+f'\n{round(clock*1000/rate)} END')
make('ensayo','C Am F G Em Dm G5 C', [1.66,1.04,1.28,.70,1.32,.56,.81,1.48],[0,1,0,1,0,1,0,0],False)
make('reserva','Bb Gm Eb F D5 F#m A E5 Bm D', [.76,.63,1.14,.53,1.02,.87,.66,1.23,.59,1.04],[0,1,1,0,0,1,0,0,1,0],True)

# Negative control: one sustained guitar-like note with a harmonic series, no chord.
t=np.arange(rate)/rate
solo=sum(v*np.sin(2*np.pi*110*h*t) for h,v in enumerate([1,.55,.4,.2,.15,.1],1))
with wave.open(str(out/'nota.wav'),'wb') as w:w.setparams((1,2,rate,0,'NONE',''));w.writeframes((solo*4000).astype('<i2').tobytes())


for name,cents in [('flat',-42),('sharp',42),('standard',0)]:
 make(name,'Dm Bb C5 Gm F Am G5 C D Eb', [1.4,.86,.67,1.22,.84,1.16,.71,1.09,.93,1.01],[0,1,0,1,1,0,0,1,0,0],True,cents)
