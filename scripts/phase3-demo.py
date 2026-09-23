#!/usr/bin/env python3
"""Repeatable synthetic incident demo. HTTP API only; all execution stays DRY_RUN."""
import base64, datetime, http.cookiejar, json, os, pathlib, tempfile, time, urllib.request, urllib.error, uuid
BASE=os.environ.get('BASE_URL','http://127.0.0.1:8080')
auth=base64.b64encode((os.environ.get('DEV_USERNAME','devadmin')+':'+os.environ['DEV_PASSWORD']).encode()).decode()
client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
out=pathlib.Path(tempfile.mkdtemp(prefix='incident-phase3-'))
def api(method,path,body=None):
    headers={'Authorization':'Basic '+auth,'Content-Type':'application/json'}
    if method!='GET': headers['X-CSRF-TOKEN']=api('GET','/api/v1/csrf')['token']
    data=json.dumps(body).encode() if body is not None else (b'' if method!='GET' else None)
    request=urllib.request.Request(BASE+path,data=data,headers=headers,method=method)
    try:
        with client.open(request,timeout=260) as response: return json.load(response)
    except urllib.error.HTTPError as error: raise RuntimeError(f'{method} {path}: {error.code} {error.read().decode()}') from error

def wait(predicate,label,seconds=260):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        result=predicate()
        if result:return result
        time.sleep(2)
    raise RuntimeError('Timed out: '+label)

def save(name,data): (out/(name+'.json')).write_text(json.dumps(data,indent=2))
def status(id,expected):
    result=api('GET',f'/api/v1/incidents/{id}')
    if result['status']=='FAILED':raise RuntimeError('Analysis failed: '+json.dumps(api('GET',f'/api/v1/incidents/{id}/analysis')))
    return result if result['status']==expected else None
nonce=str(uuid.uuid4()); service='consumer-demo-'+nonce

def ingest(label):
    alert=api('POST','/api/v1/alerts',{
        'source':'phase3-synthetic-demo','externalId':nonce+'-'+label,'service':service,'environment':'dev','severity':'WARNING',
        'message':'Synthetic demo evidence: Kafka consumer lag rises to 120000 messages. Consumer processing capacity is 800 messages/s while incoming rate is 2000 messages/s. Deployment orders-consumer in namespace dev has 1 replica for 6 partitions; CPU utilization is 95%. No broker errors reported. Scaling to 3 replicas is proposed for human review.',
        'detectedAt':(datetime.datetime.now(datetime.timezone.utc)-datetime.timedelta(seconds=2)).isoformat(),
        'errorFamily':'consumer-capacity','correlationKey':'orders-lag','metricName':'kafka_consumer_lag','metricValue':120000,
        'rawPayload':{'synthetic':True,'namespace':'dev','deployment':'orders-consumer','replicas':1,'partitions':6,'incomingRate':2000,'processingRate':800}})
    save(label+'-alert',alert)
    def find():
        # Newest incidents are first; paginate to avoid depending on a small database.
        page=0
        while True:
            records=api('GET',f'/api/v1/incidents?size=100&page={page}')
            for incident in records['content']:
                if any(a['id']==alert['id'] for a in incident['alerts']):return incident['id']
            if page+1>=records['totalPages']:return None
            page+=1
    return wait(find,'alert correlation',45)

def analyze(id,label):
    api('POST',f'/api/v1/incidents/{id}/analysis')
    wait(lambda:status(id,'ROOT_CAUSE_IDENTIFIED'),'AI analysis')
    report=api('GET',f'/api/v1/incidents/{id}/analysis')[0]['report'];save(label+'-rca',report)
    assert report['provider']=='ollama'
    assert 0<=report['confidenceScore']<=1
    return report

def resolve(id,report,label):
    action=next((a for a in report['recommendedActions'] if a['actionType']=='SCALE_DEPLOYMENT'),None)
    assert action, 'Expected SCALE_DEPLOYMENT recommendation; inspect '+str(out)
    plan=api('POST',f'/api/v1/incidents/{id}/remediations',{'title':'Human-reviewed consumer capacity dry run','description':'Synthetic demonstration only','riskLevel':'HIGH','expectedResult':'Simulated capacity restoration; no infrastructure changes','steps':[{'actionType':action['actionType'],'target':'orders-consumer','parameters':action['parameters'],'rollback':{'actionType':'SCALE_DEPLOYMENT','parameters':{'namespace':'dev','deployment':'orders-consumer','replicas':'1'}},'timeoutSeconds':30}]})
    assert plan['requiresApproval'] is True
    api('POST','/api/v1/approvals/'+plan['approvalId']+'/approve',{'comments':'Human-authorized local demonstration: approve DRY_RUN only'})
    incident=wait(lambda:status(id,'RESOLVED'),'resolution',45);save(label+'-incident',incident)
    executions=api('GET',f'/api/v1/incidents/{id}/executions');save(label+'-executions',executions)
    assert executions[0]['logs']['simulated'] is True and executions[0]['verificationStatus']=='PASSED'
    def memory():
        try:return api('GET',f'/api/v1/incidents/{id}/knowledge')
        except RuntimeError as e:
            if ': 404 ' in str(e):return None
            raise
    knowledge=wait(memory,'knowledge capture',45);save(label+'-knowledge',knowledge);assert knowledge['simulated'] is True
    save(label+'-audit',api('GET',f'/api/v1/audit?size=100&correlationId={id}'))
    return incident

print('Artifacts:',out,flush=True)
historical=ingest('historical');print('Historical incident:',historical,flush=True)
report=analyze(historical,'historical');resolve(historical,report,'historical')
runbook=api('POST',f'/api/v1/incidents/{historical}/runbooks');assert runbook['status']=='DRAFT';save('draft-runbook',runbook)
api('POST','/api/v1/runbooks/'+runbook['id']+'/approve')
save('postmortem',api('POST',f'/api/v1/incidents/{historical}/postmortem'))
new=ingest('new');assert new!=historical
matches=wait(lambda: (r if any(m['incident_id']==historical for m in r) else None) if (r:=api('GET',f'/api/v1/incidents/{new}/similar')) else None,'historical vector retrieval',120)
save('similar-incidents',matches)
report=analyze(new,'new')
assert historical in json.dumps(report['evidenceContext']['historicalIncidentContext'])
assert report['evidenceContext']['historicalIncidentContext']['approvedRunbooks']
resolve(new,report,'new')
print('PASS: historical memory -> semantic retrieval -> grounded Ollama RCA -> SCALE_DEPLOYMENT -> approval -> dry run -> verification -> RESOLVED -> new knowledge',flush=True)
print('Historical:',historical,'New:',new,'Artifacts:',out,flush=True)
