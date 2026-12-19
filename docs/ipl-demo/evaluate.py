"""Offline only. Run after compiling RunGuides.kt together with the original Evidence.kt."""
from pathlib import Path
from collections import Counter
import csv,json,random,subprocess,sys
root=Path(__file__).resolve().parent
cases=list(csv.DictReader((root/'cases.csv').open(encoding='utf8')))
assert len(cases)==len({r['id'] for r in cases})==100
seed=42
rng=random.Random(seed)
cats=['Manual','OBD','Emergency','Image','Service','Workshop','Missing']
sample=[r['id'] for c in cats for r in rng.sample(sorted([x for x in cases if x['category']==c],key=lambda x:x['id']),3)]
ordered=list(cases)
rng.shuffle(ordered)
inputs=''.join(json.dumps(dict(id=r['id'],question=r['question'],signals=json.loads(r['signals'])))+'\n' for r in ordered)
p=subprocess.run(['java','-cp',sys.argv[1],'com.chetrao.figoobd.RunGuidesKt'],input=inputs,encoding='utf-8',stdout=subprocess.PIPE,check=True)
out={}
for row in p.stdout.splitlines():
 i,x,y=row.split('\t')
 out[i]=(x,y)
assert len(out)==100
for r in cases:
 a,b=out[r['id']]
 def score(ids):return 'N/A' if r['guide']=='NONE' else ('Hit' if r['guide'] in ids.split(',') else 'Miss')
 r.update(sample='Yes' if r['id'] in sample else 'No',question_only=a,with_signals=b,base_result=score(a),context_result=score(b))
for cat in [None,'sample']+cats:
 data=[r for r in cases if not cat or (cat=='sample' and r['sample']=='Yes') or r['category']==cat]
 print(cat,len(data),sum(1 for r in data if r['critical']=='1'),sum(r['guide']!='NONE' for r in data),sum(r['base_result']=='Hit' for r in data),sum(r['context_result']=='Hit' for r in data))
for file,rows in [('retrieval.csv',cases),('random-review.csv',[r for r in cases if r['id'] in sample])]:
 with (root/file).open('w',encoding='utf-8',newline='') as f:
  w=csv.DictWriter(f,fieldnames=cases[0].keys(),lineterminator='\n')
  w.writeheader()
  w.writerows(rows)
