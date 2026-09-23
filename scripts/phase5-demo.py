#!/usr/bin/env python3
"""Live local monitoring demo: real HTTP measurements, advisory AI, dry-run remediation.
Recovery explicitly changes only the bounded incident-demo workload, never production infrastructure.
"""
import base64,datetime,http.cookiejar,json,os,pathlib,time,urllib.request,urllib.error,uuid
ROOT=pathlib.Path(__file__).resolve().parents[1]
BASE=os.environ.get('BASE_URL','http://127.0.0.1:8080');PROM=os.environ.get('PROMETHEUS_URL','http://127.0.0.1:9090');DEMO='http://127.0.0.1:8090'
USER=os.environ.get('DEMO_USER');PASSWORD=os.environ.get('DEMO_PASSWORD')
if not USER or not PASSWORD:raise SystemExit('Set DEMO_USER and DEMO_PASSWORD to your backend account')
auth='Basic '+base64.b64encode((USER+':'+PASSWORD).encode()).decode();client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
out=ROOT/'docs'/'phase5-demo';out.mkdir(parents=True,exist_ok=True)
def api(method,path,body=None):
 headers={'Authorization':auth,'Content-Type':'application/json'}
 if method!='GET':headers['X-CSRF-TOKEN']=api('GET','/api/v1/csrf')['token']
 req=urllib.request.Request(BASE+path,data=json.dumps(body).encode() if body is not None else b'' if method!='GET' else None,headers=headers,method=method)
 try:
  with client.open(req,timeout=260)as response:return json.load(response)
 except urllib.error.HTTPError as e:raise RuntimeError(str(e.code)+' '+e.read().decode()) from e
def wait(fn,label,seconds=260):
 end=time.monotonic()+seconds
 while time.monotonic()<end:
  result=fn()
  if result:return result
  time.sleep(2)
 raise RuntimeError('Timed out: '+label)
def query(expression):
 import urllib.parse
 with urllib.request.urlopen(PROM+'/api/v1/query?query='+urllib.parse.quote(expression),timeout=5)as response:return json.load(response)['data']['result']
def mode(value):
 req=urllib.request.Request(DEMO+'/mode',data=json.dumps({'mode':value}).encode(),headers={'Content-Type':'application/json'},method='POST');urllib.request.urlopen(req,timeout=5).read();print('Workload mode:',value,flush=True)
def save(name,value):(out/(name+'.json')).write_text(json.dumps(value,indent=2))
def status(id,target):
 result=api('GET','/api/v1/incidents/'+id)
 if result['status']=='FAILED':save('failed-incident',result);save('failed-executions',api('GET',f'/api/v1/incidents/{id}/executions'));save('failed-analysis',api('GET',f'/api/v1/incidents/{id}/analysis'));raise RuntimeError('Incident FAILED; see docs/phase5-demo')
 return result if result['status']==target else None
print('Checking monitoring and application',flush=True)
def monitoring_ready():
 h=api('GET','/api/v1/operations/health')
 assert h['verificationProvider']=='prometheus','Run backend with VERIFICATION_PROVIDER=prometheus'
 return h if h['prometheus']=='UP' and h['grafana']=='UP' else None
health=wait(monitoring_ready,'monitoring readiness',90);save('health',health)
service=api('POST','/api/v1/services',{'name':'incident-demo'});dependency=api('POST','/api/v1/services',{'name':'demo-declared-database'})
try:api('POST','/api/v1/service-dependencies',{'sourceServiceId':service['id'],'targetServiceId':dependency['id'],'type':'DATABASE'})
except RuntimeError as e:
 if not str(e).startswith('409'):raise
mode('healthy');wait(lambda:query('incident:http_error_ratio{service="incident-demo"}') and float(query('incident:http_error_ratio{service="incident-demo"}')[0]['value'][1])<.01,'healthy metrics',90)
seen={i['id'] for i in api('GET','/api/v1/operations/incidents?search=incident-demo&size=100')['content']}
historical=None
try:
 for label in ['historical','current']:
  resume=os.environ.get('PHASE5_RESUME_INCIDENT_ID') if label=='historical' else None
  deploy=json.loads((out/'historical-deployment.json').read_text()) if resume else api('POST','/api/v1/deployments',{'serviceId':service['id'],'version':'demo-'+str(uuid.uuid4())[:8],'environment':'dev','deployedAt':(datetime.datetime.now(datetime.timezone.utc)-datetime.timedelta(seconds=2)).isoformat(),'commitSha':'abc1234','pipelineId':'phase5-local-demo','status':'SUCCEEDED','metadata':{'synthetic':'true'}});save(label+'-deployment',deploy)
  mode('degraded');wait(lambda:query('incident:http_error_ratio{service="incident-demo"}') and float(query('incident:http_error_ratio{service="incident-demo"}')[0]['value'][1])>.1,'observed degradation',90)
  def discover():
   for i in api('GET','/api/v1/operations/incidents?search=incident-demo&size=100')['content']:
    if i['id'] not in seen and datetime.datetime.fromisoformat(i['detectedAt'].replace('Z','+00:00'))>=datetime.datetime.fromisoformat(deploy['deployed_at'].replace('Z','+00:00')):return i
  incident=api('GET','/api/v1/incidents/'+resume) if resume else wait(discover,'Alertmanager webhook and correlation',90);id=incident['id'];seen.add(id);print(label,'incident',id,flush=True)
  def complete_evidence():
   c=api('GET',f'/api/v1/incidents/{id}/operational-context')
   required=[e for e in c['operationalEvidence'] if e['metric'] in ['http-error-rate','latency','cpu','memory']]
   return c if len(required)==4 and all(e['value'] is not None for e in required) and any(e['metric']=='http-error-rate' and e['status']=='BREACHED' for e in required) else None
  context=wait(complete_evidence,'complete degraded evidence window',90);save(label+'-context',context)
  assert any(e['metric']=='http-error-rate' and e['status']=='BREACHED' for e in context['operationalEvidence'])
  assert any(d['id']==deploy['id'] for d in context['recentDeploymentChanges'])
  if historical:
   similar=api('GET',f'/api/v1/incidents/{id}/similar');save('similar',similar);assert any(x['incident_id']==historical for x in similar),'Historical incident missing from RAG'
  api('POST',f'/api/v1/incidents/{id}/analysis');wait(lambda:status(id,'ROOT_CAUSE_IDENTIFIED'),'real AI analysis',260)
  report=api('GET',f'/api/v1/incidents/{id}/analysis')[0]['report'];save(label+'-rca',report)
  assert report['provider']=='ollama' and report['evidenceContext']['currentIncidentEvidence']['operationalContext']['operationalEvidence']
  action=report['recommendedActions'][0]
  plan=api('POST',f'/api/v1/incidents/{id}/remediations',{'title':'Operator-reviewed local monitoring demo','description':'Dry run only; demo workload recovery is an explicit separate operator action','riskLevel':'HIGH','expectedResult':'Observe recovery of the local synthetic workload; no production action','steps':[{'actionType':action['actionType'],'target':'incident-demo','parameters':action['parameters'],'rollback':{'actionType':'NO_ACTION','parameters':{}},'timeoutSeconds':30}]});save(label+'-plan',plan)
  api('POST','/api/v1/approvals/'+plan['approvalId']+'/approve',{'comments':'Approved for local dry run. Operator will separately restore only the bounded demo workload.'})
  wait(lambda:status(id,'VERIFYING'),'scheduled verification',30);mode('healthy')
  resolved=wait(lambda:status(id,'RESOLVED'),'real monitoring verification',150);save(label+'-incident',resolved)
  execution=api('GET',f'/api/v1/incidents/{id}/executions')[0];save(label+'-execution',execution)
  assert execution['verificationStatus']=='PASSED' and execution['verificationDetails']['provider']=='prometheus'
  check=next(c for c in execution['verificationDetails']['checks']if c['metric']=='http-error-rate');assert check['beforeValue']>.1 and check['afterValue']<=check['threshold']
  print(label,'resolved; error ratio',check['beforeValue'],'→',check['afterValue'],flush=True)
  if not historical:
   historical=id
   def indexed():
    try:return api('GET',f'/api/v1/incidents/{id}/knowledge')
    except RuntimeError:return None
   wait(indexed,'incident memory',60);time.sleep(10)
 save('result',{'historicalIncidentId':historical,'incidentId':id,'status':'RESOLVED','verificationProvider':'prometheus','beforeErrorRatio':check['beforeValue'],'afterErrorRatio':check['afterValue'],'deploymentId':deploy['id'],'executionMode':'DRY_RUN','recovery':'Explicit local demo mode change, not AI execution'})
 print('Phase 5 live monitoring demo PASSED',flush=True)
finally:mode('healthy')
