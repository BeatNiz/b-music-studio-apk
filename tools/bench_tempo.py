"""USB benchmark for this tablet in landscape with its current library. Requires running B-Music Studio."""
import json, os, pathlib, re, subprocess, time
adb=pathlib.Path(os.environ['LOCALAPPDATA'])/'Android/Sdk/platform-tools/adb.exe'
def shell(cmd):
    return subprocess.check_output([str(adb),'shell',cmd],timeout=15).decode(errors='replace')
def tap(x,y):
    events=[(3,47,0),(3,57,77),(3,53,x),(3,54,y),(3,48,9),(0,0,0),(3,57,-1),(0,0,0)]
    shell('; '.join('sendevent /dev/input/event0 %d %d %d'%ev for ev in events))
    time.sleep(.4)
def pid(name):
    return next(l.split()[1] for l in shell('ps').splitlines() if l.split() and l.split()[-1]==name)

def sample(app,media):
    lines=[s for s in shell('cat /proc/uptime /proc/'+app+'/stat /proc/'+media+'/stat').splitlines() if s.strip()]
    return [float(lines[0].split()[0])]+[sum(map(int,l.rsplit(')',1)[1].split()[11:13])) for l in lines[1:]]
def delayed():
    return int(re.search(r'delayed writes:\s*(\d+)',shell('dumpsys media.audio_flinger'))[1])
def stats(points,group):
    return [round((b[group]-a[group])/(b[0]-a[0]),2) for a,b in zip(points,points[1:])]
if __name__=='__main__':
    app=pid('com.beatdocs.bmusic');media=pid('/system/bin/mediaserver')
    results=[]
    for percent,y in [(75,330),(125,436)]:
        tap(145,697);tap(620,502);tap(415,y)
        time.sleep(2)
        before=delayed()
        points=[sample(app,media)]
        for _ in range(9):
            time.sleep(5);points.append(sample(app,media))
        after=delayed();tap(515,311)
        logs=shell('logcat -d -s BMusic:I')
        match=re.findall(r'tempo=%d outputFrames=(\d+) rate=(\d+) emptyEvents=(\d+)'%percent,logs)
        if not match:raise RuntimeError('Missing stream statistics')
        frames,rate,empty=map(int,match[-1]);dt=points[-1][0]-points[0][0]
        r=dict(percent=percent,seconds=round(dt,2),app_cpu=round((points[-1][1]-points[0][1])/dt,2),
               media_cpu=round((points[-1][2]-points[0][2])/dt,2),cpu_samples=stats(points,1),
               delayed_writes=after-before,empty_events=empty,frames=frames,rate=rate)
        results.append(r);print(r,flush=True)
    pathlib.Path('.build/tempo-v05-results.json').write_text(json.dumps(results,indent=2))
    
