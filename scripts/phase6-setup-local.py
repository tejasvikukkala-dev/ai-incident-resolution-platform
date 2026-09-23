#!/usr/bin/env python3
"""Authorized local setup only. Never scales, deletes pods, or performs remediation."""
import base64, json, os, pathlib, subprocess, sys

def require(condition, message):
    if not condition:
        raise RuntimeError(message)
ROOT = pathlib.Path(__file__).resolve().parents[1]
K = '/Applications/Docker.app/Contents/Resources/bin/kubectl'
D = '/Applications/Docker.app/Contents/Resources/bin/docker'
EXPECTED = 'https://127.0.0.1:50540'

def run(args, **kwargs):
    return subprocess.run(args, check=True, capture_output=True, text=True, **kwargs).stdout
require(run([K, 'config', 'current-context']).strip() == 'docker-desktop', 'Wrong current context')
config = json.loads(run([K, 'config', 'view', '--minify', '--raw', '-o', 'json']))
cluster = config['clusters'][0]['cluster']
require(cluster['server'] == EXPECTED, 'Endpoint changed: review locality before continuing')
require(not cluster.get('insecure-skip-tls-verify'), 'TLS verification must be enabled')
require(cluster.get('certificate-authority-data'), 'Expected pinned local CA')
status = run([D, 'desktop', 'kubernetes', 'status'])
require('running' in status and 'kind' in status, 'Docker Desktop cluster is not running')
base = [K, '--context=docker-desktop', '--request-timeout=20s']
if run(base + ['get', 'namespace', 'incident-demo', '--ignore-not-found', '-o', 'name']).strip():
    sys.exit('Namespace already exists; refusing to reapply or change a running workload. Inspect existing setup instead.')
print(run(base + ['create', '-f', str(ROOT / 'kubernetes/phase6/namespace.json')]), end='', flush=True)
print(run(base + ['create', '-f', str(ROOT / 'kubernetes/phase6/workload.json')]), end='', flush=True)
print('Waiting for the initial demo workload to become Ready; no scale or restart requested.', flush=True)
print(run(base + ['-n', 'incident-demo', 'rollout', 'status', 'deployment/demo-service', '--timeout=180s']), end='', flush=True)
deployment = json.loads(run(base + ['-n', 'incident-demo', 'get', 'deployment', 'demo-service', '-o', 'json']))
pods = json.loads(run(base + ['-n', 'incident-demo', 'get', 'pods', '-l', 'app=demo-service', '-o', 'json']))['items']
require(len(pods) == 1 and deployment['spec']['replicas'] == 1, 'Local setup safety check failed')
pod = pods[0]
owners = pod['metadata'].get('ownerReferences', [])
owner = next((o for o in owners if o['kind'] == 'ReplicaSet' and o.get('controller')))
rs = json.loads(run(base + ['-n', 'incident-demo', 'get', 'replicaset', owner['name'], '-o', 'json']))
require(rs['metadata']['uid'] == owner['uid'], 'Local setup safety check failed')
require(any((o['kind'] == 'Deployment' and o['uid'] == deployment['metadata']['uid'] and o.get('controller') for o in rs['metadata']['ownerReferences'])), 'Local setup safety check failed')
rbac = json.loads((ROOT / 'kubernetes/phase6/rbac.template.json').read_text())
rbac['items'][0]['rules'][1]['resourceNames'] = [pod['metadata']['name']]
for rule in rbac['items'][0]['rules']:
    require(all(('*' not in v for key in ['apiGroups', 'resources', 'verbs', 'resourceNames'] for v in rule.get(key, []))), 'Local setup safety check failed')
local = ROOT / '.local/kubernetes'
local.mkdir(parents=True, exist_ok=True)
local.chmod(448)
(local / 'rbac.applied.json').write_text(json.dumps(rbac, indent=2) + '\n')
print(run(base + ['create', '-f', '-'], input=json.dumps(rbac)), end='', flush=True)
token = run(base + ['-n', 'incident-demo', 'create', 'token', 'incident-remediator', '--duration=1h']).strip()

def private(name, text):
    p = local / name
    fd = os.open(p, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 384)
    with os.fdopen(fd, 'w') as f:
        f.write(text)
    p.chmod(384)
private('incident-remediator.token', token + '\n')
private('ca.crt', base64.b64decode(cluster['certificate-authority-data']).decode())
restricted = {'apiVersion': 'v1', 'kind': 'Config', 'current-context': 'docker-desktop', 'clusters': [{'name': 'docker-desktop', 'cluster': {'server': EXPECTED, 'certificate-authority': str(local / 'ca.crt')}}], 'contexts': [{'name': 'docker-desktop', 'context': {'cluster': 'docker-desktop', 'user': 'incident-remediator', 'namespace': 'incident-demo'}}], 'users': [{'name': 'incident-remediator', 'user': {'tokenFile': str(local / 'incident-remediator.token')}}]}
private('incident-remediator.kubeconfig.json', json.dumps(restricted, indent=2) + '\n')
private('provider-environment.example', 'KUBECONFIG=' + str(local / 'incident-remediator.kubeconfig.json') + '\nREMEDIATION_PROVIDER=simulated\nREMEDIATION_ENABLED=false\n')
print('Restricted credentials prepared in .local/kubernetes (owner-only; token is not printed).', flush=True)
print('Setup complete. No remediation performed.', flush=True)
