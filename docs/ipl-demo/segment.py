"""Run next to CarPulse_synthetic_200.csv with Python, NumPy, pandas and scikit-learn."""
import json
from pathlib import Path
import pandas as pd
import numpy as np
import sklearn
from sklearn.cluster import KMeans
from sklearn.metrics import silhouette_score, adjusted_rand_score
from sklearn.preprocessing import StandardScaler
from threadpoolctl import threadpool_limits

here = Path(__file__).resolve().parent
d = pd.read_csv(here / "CarPulse_synthetic_200.csv")
assert len(d) == 200 and set(d.id) == {f'S{i:03d}' for i in range(1,201)}
assert not d.isna().any().any()
for col, allowed in [('seed','ABCDEFGH'),('priority','DRQTHN'),('format','FPMN')]:
    assert d[col].isin(list(allowed)).all()
for col, limits in zip(d.columns[2:12],[(1,4),(0,4000),(0,480),(1,5),(1,5),(1,5),(0,6),(0,5),(1,5),(1,5)]):
    assert d[col].between(*limits).all() and d[col].mod(1).eq(0).all()
fields = ['research','confidence','reliance','acceptance','late','returns','records']
raw = d[fields].copy()
raw['research'] = np.log1p(raw.research)
x = StandardScaler().fit_transform(raw)
unlogged = StandardScaler().fit_transform(d[fields])
print('scikit-learn',sklearn.__version__,'Repeated Q1-Q12 records', d.duplicated(subset=list(d.columns[2:])).sum())
print(d.seed.value_counts().sort_index())
result = {}
with threadpool_limits(limits=1):
    for k in range(2,6):
        km = KMeans(n_clusters=k, n_init=50, random_state=42).fit(x)
        # Number clusters by increasing average research time, separately for each k.
        order = d.groupby(km.labels_).research.mean().sort_values().index.tolist()
        labels = [order.index(v)+1 for v in km.labels_]
        d['k'+str(k)] = labels
        rawlabels = KMeans(n_clusters=k, n_init=50, random_state=42).fit_predict(unlogged)
        entry = dict(silhouette=round(silhouette_score(x, labels),4), inertia=round(km.inertia_,1),
                     ari=round(adjusted_rand_score(labels,rawlabels),3), groups=[])
        print(k,entry)
        for idx, group in d.groupby('k'+str(k)):
            stats = group[fields+['hassle','km_month','cars']].mean().round(2).to_dict()
            stats.update(n=len(group),seed=group.seed.value_counts().to_dict(),
                        priority=group.priority.value_counts().to_dict(),
                        payment=group['format'].value_counts().to_dict())
            entry['groups'].append(stats)
            print(idx,stats)
        result[k] = entry
with open(here / 'profiles.json','w') as f:
    json.dump(result, f)
d.to_csv(here / 'CarPulse_synthetic_segments.csv',index=False)
