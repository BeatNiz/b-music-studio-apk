from pathlib import Path
import math, struct, wave
# Estudio original en La menor, ocho compases a 96 BPM.
rate=22050
chords=((57,64,69,72),(53,60,65,69),(48,55,64,67),(55,62,67,71))
Path('assets').mkdir(exist_ok=True)
with wave.open(str(Path('assets/estudio.wav')), 'wb') as wav:
    wav.setparams((1,2,rate,0,'NONE','not compressed'))
    for bar in range(8):
        notes=chords[bar%4]
        for step in range(8):
            block=bytearray()
            for i in range(round(rate*0.3125)):
                t=i/rate
                f=440*2**((notes[step%4]-69)/12)
                gain=min(1,t/.008)*min(1,(.3125-t)/.025)
                value=(math.sin(2*math.pi*f*t)+.20*math.sin(4*math.pi*f*t))*math.exp(-7*t)
                bass=math.sin(2*math.pi*(440*2**((notes[0]-81)/12))*t)*math.exp(-8*t)
                block.extend(struct.pack('<h',round(9000*gain*(value+.45*bass))))
            wav.writeframes(block)
