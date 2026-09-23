#!/usr/bin/env python3
"""Configure only local read-only monitoring RBAC and a private one-hour credential.
Never applies a namespace, Deployment, Pod, ConfigMap, Service, scale or restart.
"""
import argparse
import base64
import datetime
import json
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
K = '/Applications/Docker.app/Contents/Resources/bin/kubectl'
LOCAL = ROOT / '.local/kubernetes-monitor'
ENDPOINT = 'https://127.0.0.1:50540'
parser = argparse.ArgumentParser()
parser.add_argument('--renew-only', action='store_true')
args = parser.parse_args()

def run(command, data=None):
    r = subprocess.run(command, input=data, capture_output=True, text=True, timeout=20)
    if r.returncode:
        raise RuntimeError('Local monitoring setup/authorization check failed (no credentials printed)')
    return r.stdout

def private(name, content):
    fd, temporary = tempfile.mkstemp(dir=LOCAL)
    os.fchmod(fd, 0o600)
    with os.fdopen(fd, 'w') as output:
        output.write(content)
    os.replace(temporary, LOCAL / name)

if run([K, 'config', 'current-context']).strip() != 'docker-desktop':
    raise RuntimeError('Current context must be docker-desktop')
config = json.loads(run([K, 'config', 'view', '--minify', '-o', 'json']))
if config['clusters'][0]['cluster']['server'] != ENDPOINT:
    raise RuntimeError('Pinned local endpoint mismatch')
base = [K, '--context=docker-desktop', '--request-timeout=10s']
before = json.loads(run(base + ['-n', 'incident-demo', 'get', 'deployment', 'demo-service', '-o', 'json']))
if not args.renew_only and before['spec']['replicas'] != 1:
    raise RuntimeError('Expected unchanged one-replica workload')
if not args.renew_only:
    manifest = json.loads((ROOT / 'kubernetes/phase6/monitoring-rbac.json').read_text())
    for item in manifest['items']:
        if item['kind'] not in ['ServiceAccount', 'Role', 'RoleBinding'] or item['metadata']['name'] != 'incident-monitor' or item['metadata']['namespace'] != 'incident-demo':
            raise RuntimeError('Unexpected monitoring resource')
        for rule in item.get('rules', []):
            if not set(rule['verbs']).issubset({'get', 'list'}) or any('*' in v for key in ['resources', 'verbs', 'apiGroups'] for v in rule[key]):
                raise RuntimeError('Monitoring role must be read-only without wildcards')
        existing = json.loads(run(base + ['-n', 'incident-demo', 'get', item['kind'], 'incident-monitor', '--ignore-not-found', '-o', 'json']) or '{}')
        if existing and existing['metadata'].get('labels', {}).get('app.kubernetes.io/managed-by') != 'incident-platform-local-monitor':
            raise RuntimeError('Existing unrelated monitoring resource; refusing to modify')
    run(base + ['apply', '-f', '-'], json.dumps(manifest))
LOCAL.mkdir(parents=True, exist_ok=True, mode=0o700)
os.chmod(LOCAL, 0o700)
ca = run([K, '--context=docker-desktop', 'config', 'view', '--raw', '--minify', '-o', 'jsonpath={.clusters[0].cluster.certificate-authority-data}']).strip()
private('ca.crt', base64.b64decode(ca).decode())
token = run(base + ['-n', 'incident-demo', 'create', 'token', 'incident-monitor', '--duration=1h']).strip()
identity = 'system:serviceaccount:incident-demo:incident-monitor'
claims = json.loads(base64.urlsafe_b64decode(token.split('.')[1] + '==='))
if claims['sub'] != identity:
    raise RuntimeError('Unexpected monitoring identity')
private('token', token + '\n')
private('config.json', json.dumps({'endpoint': ENDPOINT, 'namespace': 'incident-demo', 'identity': identity}))
kubeconfig = {'apiVersion': 'v1', 'kind': 'Config', 'current-context': 'docker-desktop',
 'clusters': [{'name': 'local', 'cluster': {'server': ENDPOINT, 'certificate-authority': str(LOCAL / 'ca.crt')}}],
 'contexts': [{'name': 'docker-desktop', 'context': {'cluster': 'local', 'user': 'incident-monitor', 'namespace': 'incident-demo'}}],
 'users': [{'name': 'incident-monitor', 'user': {'tokenFile': str(LOCAL / 'token')}}]}
private('kubeconfig.json', json.dumps(kubeconfig))
restricted = [K, '--kubeconfig=' + str(LOCAL / 'kubeconfig.json'), '--context=docker-desktop', '--request-timeout=10s']
who = json.loads(run(restricted + ['auth', 'whoami', '-o', 'json']))['status']['userInfo']
if who['username'] != identity:
    raise RuntimeError('Effective monitoring identity mismatch')
checks = []
for verb, resource, ns, expected in [
 ('get','pods','incident-demo',True),('list','pods','incident-demo',True),('get','pods/proxy','incident-demo',True),
 ('get','deployments.apps/demo-service','incident-demo',True),('get','replicasets.apps','incident-demo',True),
 ('get','secrets','incident-demo',False),('delete','pods','incident-demo',False),('create','pods/exec','incident-demo',False),
 ('update','deployments.apps/scale','incident-demo',False),('patch','deployments.apps','incident-demo',False),
 ('create','rolebindings.rbac.authorization.k8s.io','incident-demo',False),('create','namespaces','incident-demo',False),
 ('get','pods','default',False),('*','*','incident-demo',False)]:
    command = restricted + ['auth', 'can-i', verb]
    if resource in ['pods/proxy','pods/exec','deployments.apps/scale']:
        kind, subresource = resource.split('/')
        command += [kind + ('/demo-service' if kind == 'deployments.apps' else ''), '--subresource=' + subresource]
    else:
        command += [resource]
    answer = subprocess.run(command + ['-n', ns], capture_output=True, text=True, timeout=15)
    if answer.returncode not in [0,1] or answer.stdout.strip() not in ['yes','no'] or (answer.stdout.strip() == 'yes') != expected:
        raise RuntimeError('Monitoring permission check failed: ' + verb + ' ' + resource)
    checks.append({'verb':verb,'resource':resource,'namespace':ns,'allowed':expected})
after = json.loads(run(base + ['-n', 'incident-demo', 'get', 'deployment', 'demo-service', '-o', 'json']))
if before['spec'] != after['spec'] or before['metadata']['uid'] != after['metadata']['uid'] or before['metadata']['generation'] != after['metadata']['generation']:
    raise RuntimeError('Workload changed during setup')
report = {'context':'docker-desktop','endpoint':ENDPOINT,'monitoringIdentity':identity,'checks':checks,'credentialExpiresAt':datetime.datetime.fromtimestamp(claims['exp'],datetime.timezone.utc).isoformat(),'deploymentUid':after['metadata']['uid'],'replicas':after['spec']['replicas'],'workloadSpecUnchanged':True}
out = ROOT / 'docs/phase6-monitoring';out.mkdir(exist_ok=True)
(out / 'setup.json').write_text(json.dumps(report,indent=2)+'\n')
print('Read-only monitoring configured;',len(checks),'permission checks passed; deployment unchanged at',report['replicas'],'replicas. Token expires',report['credentialExpiresAt'])
