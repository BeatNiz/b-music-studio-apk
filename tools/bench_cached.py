"""GT-P5110 landscape. Orinoco Flow must be visible in the ninth library row."""
import json
import pathlib
import re
import time
from bench_tempo import delayed, pid, sample, shell, tap

app = pid('com.beatdocs.bmusic')
media = pid('/system/bin/mediaserver')

def memory():
    return int(re.search(r'TOTAL\s+(\d+)', shell('dumpsys meminfo ' + app))[1])

def report(start, end, ram):
    elapsed = end[0] - start[0]
    return dict(seconds=round(elapsed,2), app_cpu=round((end[1]-start[1])/elapsed,2),
                media_cpu=round((end[2]-start[2])/elapsed,2), max_pss_kib=max(ram))

tap(145,697)
time.sleep(1)
tap(515,311)
tap(620,502)
tap(499,488)
tap(886,367)
tap(862,486)
tap(474,263)
start = sample(app,media)
tap(515,311)
ram = []
for _ in range(160):
    time.sleep(2)
    ram.append(memory())
    log = shell('logcat -d -s BMusic:I')
    if re.search(r'\(\s*'+app+r'\): prepared_cache tempo=250',log):
        break
else:
    raise RuntimeError('El WAV preparado no llegó al reproductor')
prep = report(start,sample(app,media),ram)
before = delayed()
start = sample(app,media)
ram = []
for _ in range(4):
    time.sleep(5)
    ram.append(memory())
play = report(start,sample(app,media),ram)
play['delayed_writes'] = delayed()-before
tap(515,311)
log = shell('logcat -d -s BMusic:I')
positions = re.findall(r'pause pitch=0 tempo=250 position=(\d+)',log)
assert positions and int(positions[-1])>45000, positions
result = dict(preparation=prep, playback=play, position_ms=int(positions[-1]))
print(result,flush=True)
pathlib.Path('.build/cached-results.json').write_text(json.dumps(result,indent=2))

