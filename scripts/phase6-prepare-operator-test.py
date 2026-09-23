#!/usr/bin/env python3
"""Prepare only: never approves, enables remediation, scales, or restarts a pod.
Requires API_USER/API_PASSWORD. Uses a persisted request UUID to avoid duplicate plans.
"""
import base64,datetime,http.cookiejar,json,os,runpy,subprocess,urllib.request,urllib.error,uuid
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/phase6-operator-test'
OUT.mkdir(exist_ok=True)
KUBECTL='/Applications/Docker.app/Contents/Resources/bin/kubectl'
assert subprocess.check_output([KUBECTL,'config','current-context'],text=True).strip()=='docker-desktop'
config=json.loads((ROOT/'.local/kubernetes/incident-remediator.kubeconfig.json').read_text())
assert config['current-context']=='docker-desktop'
assert config['clusters'][0]['cluster']['server']=='https://127.0.0.1:50540'
headers={'Authorization':'Basic '+base64.b64encode((os.environ['API_USER']+':'+os.environ['API_PASSWORD']).encode()).decode(),'Content-Type':'application/json'}
opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
def api(method,path,body=None):
 request=urllib.request.Request('http://127.0.0.1:8080/api/v1'+path,method=method,headers=headers,data=None if body is None else json.dumps(body).encode())
 try:
  with opener.open(request,timeout=90) as response:return json.load(response)
 except urllib.error.HTTPError as error:
  detail=error.read().decode();(OUT/"last-api-error.json").write_text(detail);raise RuntimeError("Application rejected preparation: "+detail) from None
def save(name,value):(OUT/name).write_text(json.dumps(value,indent=2)+'\n')
control=api('GET','/remediation-control')
assert control['provider']=='kubernetes' and control['configurationEnabled'] is False and control['realExecutionEnabled'] is False
save('control-before.json',control)
# This script performs only read-only Prometheus queries and writes a baseline report.
baseline=runpy.run_path(str(ROOT/'scripts/phase6-verify-monitoring.py'))['result']
save('baseline.json',baseline)
request_file=OUT/'request.json'
if request_file.exists():request=json.loads(request_file.read_text())
else:
 request={'requestId':str(uuid.uuid4()),'reason':'Explicit OPERATOR_INITIATED_LOCAL_TEST requested by the operator to validate the restricted local Kubernetes execution subsystem on a healthy workload. This is not an AI recommendation, does not claim a capacity fault, and does not modify the prior NO_ACTION / 0.30 / DENY RCA. Prepare SCALE_DEPLOYMENT from 1 to 2 only; retain all safeguards, disabled remediation, and pending human approval.'}
 save('request.json',request)
csrf=api('GET','/csrf');headers[csrf['headerName']]=csrf['token']
plan=api('POST','/operator-tests/scale',request);save('plan.json',plan)
assert plan['source']=='OPERATOR_INITIATED_LOCAL_TEST' and plan['approvalStatus']=='PENDING'
review=api('GET','/approvals/'+plan['approvalId']+'/execution-review');save('execution-review.json',review)
row=review['control'];snapshot=row['approvedSnapshot']
assert snapshot['context']=='docker-desktop' and snapshot['endpoint']=='https://127.0.0.1:50540'
assert snapshot['identity']=='system:serviceaccount:incident-demo:incident-remediator'
assert snapshot['namespace']=='incident-demo' and snapshot['deployment']=='demo-service' and snapshot['replicas']==1
assert row['command']['replicas']==2 and row['state']=='AWAITING_APPROVAL'
assert row['preSnapshot'] is None and row['executionId'] is None and review['enabled'] is False
save('incident.json',api('GET','/incidents/'+plan['incidentId']))
end=api('GET','/remediation-control');save('control-after.json',end)
assert end['configurationEnabled'] is False and end['realExecutionEnabled'] is False
save('gate.json',{'capturedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'source':plan['source'],'incidentId':plan['incidentId'],'planId':plan['id'],'approvalId':plan['approvalId'],'approvalStatus':plan['approvalStatus'],'policy':row['policy'],'idempotencyKey':row['idempotencyKey'],'lockKey':'remediation:workload:'+row['workloadKey'],'lockAcquired':False,'remediationExecuted':False,'configurationEnabled':False,'planningSnapshot':snapshot,'preExecutionSnapshot':'Captured only inside the guarded executor; no execution has started.','approvalExpiresAt':row['approvalExpiresAt']})
print(json.dumps({'incidentId':plan['incidentId'],'planId':plan['id'],'approvalId':plan['approvalId'],'approvalStatus':plan['approvalStatus'],'policy':row['policy'],'executed':False},indent=2))
