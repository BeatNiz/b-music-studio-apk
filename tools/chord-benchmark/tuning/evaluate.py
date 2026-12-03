from pathlib import Path
import re, statistics
root=Path(__file__).parent
for v in ['v049','v050']:
 raw=(root/(v+'.txt')).read_text(encoding='utf-8-sig')
 for p in sorted((root/'assets').glob('*.txt')):
  truth=[(int(t),s) for t,s in (line.split() for line in p.read_text().splitlines())]
  marks=[(int(t),s) for t,s in re.findall(r'(\d+)=([^,}]+)',re.search(p.stem+r'=(\{.*?\})',raw).group(1))]
  def pred(ms):return next((s for t,s in reversed(marks) if t<=ms),None)
  hits=covered=0;errors=[]
  for i,((t,s),(end,_)) in enumerate(zip(truth,truth[1:])):
   mid=(t+end)//2;hits+=pred(mid)==s
   times=[t]+[k for k,label in marks if t<k<end]+[end]
   covered+=sum(b-a for a,b in zip(times,times[1:]) if pred(a)==s)
   if i:
    candidates=[abs(n-t) for n,c in marks if (truth[i-1][0]+t)//2<n<=mid and c==s]
    if candidates:errors.append(min(candidates))
  print(v,p.stem,hits,len(truth)-1,round(100*covered/truth[-1][0],1),len(marks),sum(e<=100 for e in errors))
