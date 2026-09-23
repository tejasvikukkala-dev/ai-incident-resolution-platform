#!/usr/bin/env python3
"""Renew and approve the existing immutable local operator test only. Never dispatches or enables execution.
API_USER/API_PASSWORD are required. All writes use the application's ApprovalService endpoints.
"""
import base64,datetime,http.cookiejar,json,os,time,urllib.request,urllib.error,subprocess
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1];OUT=ROOT/'docs/phase6-approval-renewal';OUT.mkdir(exist_ok=True)
original=json.loads((ROOT/'docs/phase6-operator-test/execution-review.json').read_text())['control']
PLAN=original['planId'];APPROVAL=original['approvalId']
assert PLAN=='f5dcf9ee-774c-4690-b783-bb4e55dd1792'
K='/Applications/Docker.app/Contents/Resources/bin/kubectl'
assert subprocess.check_output([K,'config','current-context'],text=True).strip()=='docker-desktop'
headers={'Authorization':'Basic '+base64.b64encode((os.environ['API_USER']+':'+os.environ['API_PASSWORD']).encode()).decode(),'Content-Type':'application/json'}
opener=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
def api(method,path,body=None):
 if method != "GET":
  csrf=api("GET","/csrf");headers[csrf["headerName"]]=csrf["token"]
 req=urllib.request.Request('http://127.0.0.1:8080/api/v1'+path,method=method,headers=headers,data=None if body is None else json.dumps(body).encode())
 try:
  with opener.open(req,timeout=90) as response:return json.load(response)
 except urllib.error.HTTPError as e:raise RuntimeError('Application rejected request: '+e.read().decode()) from None
def save(name,value):(OUT/name).write_text(json.dumps(value,indent=2)+'\n')
def disabled():
 c=api('GET','/remediation-control');assert c['configurationEnabled'] is False and c['realExecutionEnabled'] is False and c['emergencyStop'] is True;return c
def target(review):
 row=review['control'];s=review['currentSnapshot']
 assert review['source']=='OPERATOR_INITIATED_LOCAL_TEST' and row['planId']==PLAN
 assert row['command']==original['command'] and row['idempotencyKey']==original['idempotencyKey']
 assert s['context']=='docker-desktop' and s['endpoint']=='https://127.0.0.1:50540' and s['identity']=='system:serviceaccount:incident-demo:incident-remediator'
 assert s['namespace']=='incident-demo' and s['deployment']=='demo-service' and s['replicas']==1 and s['availableReplicas']==1
 assert all(s[k]==original['approvedSnapshot'][k] for k in ['uid','generation','replicas'])
 assert review['bindingMatches'] is True and row['dispatchRequestedAt'] is None and row['dueAt'] is None and row['executionId'] is None and row['operationStartedAt'] is None
 return row
save('control-before.json',disabled())
review=api('GET','/approvals/'+APPROVAL+'/execution-review');target(review);save('review-before.json',review)
csrf=api('GET','/csrf');headers[csrf['headerName']]=csrf['token']
if review.get('approvalRecorded') and not review.get('renewalRequired'):
 approved=review['approval'] # Idempotent rerun: do not create another decision for a still-valid approval.
else:
 if review.get('renewalRequired'):
  body={'confirmedBinding':review['control']['bindingHash'],'comments':'Explicit human request to renew the expired approval for the unchanged OPERATOR_INITIATED_LOCAL_TEST plan '+PLAN+'. Bound target docker-desktop incident-demo/demo-service SCALE_DEPLOYMENT 1 to 2, unchanged revision, parameters, idempotency key and rollback to 1. Approval only: REMEDIATION_ENABLED remains false; no dispatch or execution is authorized by this operation.'}
  save('renew-request.json',body);renewed=api('POST','/approvals/'+APPROVAL+'/renew',body);save('renewed.json',renewed)
  assert renewed['status']=='PENDING'
  review=api('GET','/approvals/'+APPROVAL+'/execution-review');target(review);save('review-renewed.json',review)
 assert review['approvalAllowed'] is True and review['executionReady'] is False
 disabled()
 body={'confirmedBinding':review['control']['bindingHash'],'comments':'Human approval by the authenticated operator for this exact immutable OPERATOR_INITIATED_LOCAL_TEST, plan '+PLAN+' version '+str(review['planVersion'])+'. SCALE_DEPLOYMENT incident-demo/demo-service from 1 to 2 on docker-desktop using incident-remediator, current bound deployment generation, unchanged parameters/idempotency and rollback to 1 with Prometheus verification. This records consent only. Do not dispatch or enable execution.'}
 save('approve-request.json',body);approved=api('POST','/approvals/'+APPROVAL+'/approve',body)
save('approved.json',approved);assert approved['status']=='APPROVED' and approved['approverUserId'] and approved['resolvedAt']
# Let the informational Kafka approval event be consumed; it must not schedule work.
time.sleep(6)
final=api('GET','/approvals/'+APPROVAL+'/execution-review');target(final);save('review-final.json',final)
assert final['approvalRecorded'] is True and final['approvalExpired'] is False and final['executionReady'] is False
assert final['approvalPolicy']['decision']=='ALLOW'
assert final['executionPolicy']['decision']=='DENY' and final['executionPolicy']['reasons']==['KILL_SWITCH_DISABLED']
assert final['monitoringReady'] is True
save('control-final.json',disabled())
audit=api('GET','/operations/audit?search='+original['incidentId']+'&size=100');save('audit.json',audit)
assert any(a['action']=='approval.renewed' for a in audit['content']) and any(a['action']=='remediation.approved' for a in audit['content'])
result={'checkedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'planId':PLAN,'planVersion':final['planVersion'],'approvalId':APPROVAL,'approvalStatus':approved['status'],'actor':approved['workflowSnapshot']['decidedBy'],'actorId':approved['approverUserId'],'approvedAt':approved['resolvedAt'],'bindingHash':final['control']['bindingHash'],'bindingMatches':final['bindingMatches'],'approvalExpiresAt':final['control']['approvalExpiresAt'],'idempotencyKey':final['control']['idempotencyKey'],'approvalPolicy':final['approvalPolicy'],'executionPolicy':final['executionPolicy'],'readiness':final['readiness'],'currentSnapshot':final['currentSnapshot'],'monitoringBaseline':final['monitoringBaseline'],'rollback':final['rollback'],'remediationEnabled':False,'emergencyStop':True,'dispatched':False,'executed':False}
save('result.json',result);print(json.dumps(result,indent=2))
