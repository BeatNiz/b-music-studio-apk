"""GT-P5110 horizontal, Orinoco Flow visible in the ninth library row."""
import json, pathlib, re, time
from bench_tempo import delayed, pid, sample, shell, tap

app=pid('com.beatdocs.bmusic')
media=pid('/system/bin/mediaserver')
results=[]
for pitch in (0,-2,2):
    tap(145,697)
    time.sleep(1)
    tap(515,311)  # pause, position all trials at the same point
    for _ in range(abs(pitch)):
        tap(825 if pitch<0 else 1209,502)
    tap(474,263)
    time.sleep(.5)
    tap(515,311)
    time.sleep(2)
    before=delayed()
    pss=[]
    points=[sample(app,media)]
    for i in range(9):
        time.sleep(5)
        points.append(sample(app,media))
        if i in (0,4,8):
            pss.append(int(re.search(r"TOTAL\s+(\d+)",shell("dumpsys meminfo "+app))[1]))
    after=delayed()
    tap(515,311)
    log=shell('logcat -d -s BMusic:I')
    positions=re.findall(r'pause pitch=(-?\d+) tempo=(\d+) position=(\d+)',log)
    actual,tempo,pos=map(int,positions[-1])
    assert actual==pitch and tempo==100 and 45000<pos<52000,(positions[-1],pitch)
    dt=points[-1][0]-points[0][0]
    empty=None
    if pitch:
        matches=re.findall(r'tempo=100 outputFrames=(\d+) rate=(\d+) emptyEvents=(\d+) pitch=%d cancelled=true'%pitch,log)
        frames,rate,empty=map(int,matches[-1])
        assert 45<frames/rate<52
    row=dict(semitones=pitch,elapsed_s=round(dt,2),position_ms=pos,
        app_cpu=round((points[-1][1]-points[0][1])/dt,2),
        media_cpu=round((points[-1][2]-points[0][2])/dt,2),
        delayed_writes=after-before,empty_events=empty,pss_kib=pss)
    results.append(row)
    pathlib.Path('.build/pitch-v05-results.json').write_text(json.dumps(results,indent=2))
    print(row,flush=True)

