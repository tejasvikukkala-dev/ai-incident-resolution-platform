#!/usr/bin/env python3
"""Read-only baseline verification. No approval, execution, workload or configuration writes."""
import datetime
import json
import math
import time
import urllib.parse
import urllib.request
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
BASE='http://127.0.0.1:9090'
SELECTOR='{service="demo-service",environment="local"}'
CHECKS={'http-error-rate':('incident:http_error_ratio',0.01),'latency':('incident:http_latency_p95_seconds',0.5),'cpu':('incident:cpu_utilization_ratio',0.85),'memory':('incident:memory_utilization_ratio',0.90)}

def get(path):
    with urllib.request.urlopen(BASE+path,timeout=10) as response:
        value=json.load(response)
    if value.get('status')!='success' or value.get('warnings'):
        raise RuntimeError('Prometheus did not return complete successful evidence')
    return value['data']

def query(expression):
    return get('/api/v1/query?'+urllib.parse.urlencode({'query':expression}))['result']

end=int(time.time());start=end-30
result={'capturedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'windowStart':start,'windowEnd':end,'windowSeconds':30,'checks':{}}
targets=[t for t in get('/api/v1/targets')['activeTargets'] if t['labels'].get('job')=='kubernetes-demo-service']
if len(targets)!=1 or targets[0]['health']!='up' or targets[0]['lastError']:
    raise RuntimeError('Kubernetes monitoring target is not UP')
result['target']={key:targets[0][key] for key in ['labels','scrapeUrl','health','lastError','lastScrape','lastScrapeDuration']}
for name,(metric,threshold) in CHECKS.items():
    expression=metric+SELECTOR
    data=get('/api/v1/query_range?'+urllib.parse.urlencode({'query':expression,'start':start,'end':end,'step':5,'lookback_delta':'10s'}))
    if data['resultType']!='matrix' or not data['result']:
        raise RuntimeError('Missing range evidence: '+name)
    values=[]
    for series in data['result']:
        samples=series['values'];previous=start-5
        if len(samples)<7:raise RuntimeError('Incomplete monitoring window: '+name)
        for timestamp,value in samples:
            number=float(value)
            if not math.isfinite(number) or number<0 or timestamp-previous>10 or timestamp<=previous:raise RuntimeError('Invalid monitoring samples')
            previous=timestamp;values.append(number)
        if previous<end-5:raise RuntimeError('Incomplete end of monitoring window')
    result['checks'][name]={'query':expression,'threshold':threshold,'instant':query(expression),'maximumOverWindow':max(values),'baselineWithinThreshold':max(values)<=threshold,'range':data}
result['additionalQueries']={}
for expression in ['up{job="kubernetes-demo-service"}', 'sum(rate(http_server_requests_seconds_count{job="kubernetes-demo-service"}[20s]))',
 'process_cpu_seconds_total'+SELECTOR,'process_cpu_limit_cores'+SELECTOR,'process_resident_memory_bytes'+SELECTOR,'process_memory_limit_bytes'+SELECTOR,
 'incident_demo_workload_desired_replicas'+SELECTOR,'incident_demo_workload_available_replicas'+SELECTOR,'incident_demo_ready_pods'+SELECTOR,'incident_demo_container_restarts_total'+SELECTOR]:
    result['additionalQueries'][expression]=query(expression)
result['remediationExecuted']=False
out=ROOT/'docs/phase6-monitoring';out.mkdir(exist_ok=True)
(out/'baseline.json').write_text(json.dumps(result,indent=2)+'\n')
print('Target UP; complete 30-second baseline returned for all four required checks.')
for name,data in result['checks'].items():print(name,'maximum=',data['maximumOverWindow'],'threshold=',data['threshold'])
