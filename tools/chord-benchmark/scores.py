from pathlib import Path
import re,statistics
root=Path(__file__).parent
for name in ['ensayo','reserva']:
 truth=[(int(at),label) for at,label in (line.split() for line in (root/'assets'/(name+'.txt')).read_text().splitlines())]
 for version in ['baseline','after']:
  raw=(root/(version+'.txt')).read_text(encoding='utf-8-sig')
  found=[(int(t),c) for t,c in re.findall(r'(\d+)=([^,}]+)',re.search(name+r'=(\{.*?\})',raw).group(1))]
  correct=0;errors=[]
  for i,(t,c) in enumerate(truth[:-1]):
   end=truth[i+1][0];mid=(t+end)//2;state=next((v for x,v in reversed(found) if x<=mid),None)
   correct+=state==c
   if i:
    prev=(truth[i-1][0]+t)//2
    match=[x-t for x,v in found if prev<x<=mid and v==c]
    if match:errors.append(min(match,key=abs))
  print(name,version,correct,len(found),'errors',errors,'mean_abs',statistics.mean(map(abs,errors)),'within100',sum(abs(x)<=100 for x in errors))
