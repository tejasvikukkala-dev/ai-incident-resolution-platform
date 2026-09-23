#!/usr/bin/env python3
"""Read-only local resource checks and authorization reviews using the real restricted credential."""
import base64, datetime, json, pathlib, subprocess

def require(condition, message):
    if not condition:
        raise RuntimeError(message)
ROOT = pathlib.Path(__file__).resolve().parents[1]
K = '/Applications/Docker.app/Contents/Resources/bin/kubectl'
LOCAL = ROOT / '.local/kubernetes'

def call(base, args):
    return subprocess.run(base + args, capture_output=True, text=True)

def read(base, args):
    r = call(base, args + ['-o', 'json'])
    if r.returncode:
        raise RuntimeError(r.stderr.strip())
    return json.loads(r.stdout)
require(subprocess.check_output([K, 'config', 'current-context'], text=True).strip() == 'docker-desktop', 'Local setup safety check failed')
config = json.loads(subprocess.check_output([K, 'config', 'view', '--minify', '-o', 'json'], text=True))
require(config['clusters'][0]['cluster']['server'] == 'https://127.0.0.1:50540', 'Local setup safety check failed')
restricted = json.loads((LOCAL / 'incident-remediator.kubeconfig.json').read_text())
require(restricted['clusters'][0]['cluster']['server'] == config['clusters'][0]['cluster']['server'], 'Local setup safety check failed')
admin = [K, '--context=docker-desktop', '--request-timeout=10s']
sa = [K, '--kubeconfig=' + str(LOCAL / 'incident-remediator.kubeconfig.json'), '--context=docker-desktop', '--request-timeout=10s']
identity = read(sa, ['auth', 'whoami'])['status']['userInfo']
require(identity['username'] == 'system:serviceaccount:incident-demo:incident-remediator', 'Local setup safety check failed')
deployment = read(sa, ['-n', 'incident-demo', 'get', 'deployment', 'demo-service'])
pods = read(sa, ['-n', 'incident-demo', 'get', 'pods'])['items']
role = read(admin, ['-n', 'incident-demo', 'get', 'role', 'incident-remediator'])
binding = read(admin, ['-n', 'incident-demo', 'get', 'rolebinding', 'incident-remediator'])
require(binding['roleRef']['kind'] == 'Role' and binding['roleRef']['name'] == 'incident-remediator', 'Local setup safety check failed')
require(binding['subjects'] == [{'kind': 'ServiceAccount', 'name': 'incident-remediator', 'namespace': 'incident-demo'}], 'Local setup safety check failed')
for rule in role['rules']:
    require(all(('*' not in v for key in ['apiGroups', 'resources', 'verbs', 'resourceNames'] for v in rule.get(key, []))), 'Local setup safety check failed')
allowed_pod = next((r['resourceNames'][0] for r in role['rules'] if r['verbs'] == ['delete']))
checks = []

def check(verb, resource, want, namespace='incident-demo', subresource=None):
    args = ['auth', 'can-i', verb, resource, '-n', namespace]
    if subresource:
        args += ['--subresource=' + subresource]
    r = call(sa, args)
    answer = r.stdout.strip()
    if r.returncode not in [0, 1] or answer not in ['yes', 'no']:
        raise RuntimeError('Authorization check failed: ' + r.stderr.strip())
    row = {'verb': verb, 'resource': resource, 'namespace': namespace, 'subresource': subresource, 'allowed': answer == 'yes', 'expected': want}
    checks.append(row)
    print('PASS' if row['allowed'] == want else 'FAIL', verb, resource, subresource or '', namespace, answer, flush=True)
    require(row['allowed'] == want, row)
for verb in ['get', 'list', 'watch']:
    check(verb, 'pods', True)
    check(verb, 'replicasets.apps', True)
    check(verb, 'deployments.apps/demo-service', True)
check('delete', 'pods/' + allowed_pod, True)
for verb in ['get', 'update', 'patch']:
    check(verb, 'deployments.apps/demo-service', True, subresource='scale')
for verb in ['get', 'list', 'watch']:
    check(verb, 'secrets', False)
for verb in ['create', 'delete']:
    check(verb, 'namespaces', False)
for resource in ['roles.rbac.authorization.k8s.io', 'rolebindings.rbac.authorization.k8s.io', 'clusterroles.rbac.authorization.k8s.io', 'clusterrolebindings.rbac.authorization.k8s.io']:
    for verb in ['create', 'update', 'patch', 'delete']:
        check(verb, resource, False)
for namespace in ['default', 'kube-system']:
    check('list', 'pods', False, namespace)
    check('get', 'deployments.apps/demo-service', False, namespace)
    check('patch', 'deployments.apps/demo-service', False, namespace, 'scale')
check('delete', 'pods/unrelated-pod', False)
check('create', 'pods', False)
check('create', 'pods', False, subresource='exec')
check('delete', 'deployments.apps/demo-service', False)
check('patch', 'deployments.apps/demo-service', False)
check('patch', 'deployments.apps/other-workload', False, subresource='scale')
check('*', '*', False)
check('*', 'pods', False)
check('get', '*', False)
check('create', 'serviceaccounts/incident-remediator', False, subresource='token')
listed = read(sa, ['-n', 'incident-demo', 'get', 'deployments', '--field-selector=metadata.name=demo-service'])
require([d['metadata']['name'] for d in listed['items']] == ['demo-service'], 'Local setup safety check failed')
matched = []
groups = set(identity.get('groups', []))
for b in read(admin, ['get', 'clusterrolebindings'])['items']:
    subjects = b.get('subjects', [])
    applies = any((s['kind'] == 'User' and s['name'] == identity['username'] or (s['kind'] == 'Group' and s['name'] in groups) or (s['kind'] == 'ServiceAccount' and s['name'] == 'incident-remediator' and (s.get('namespace') == 'incident-demo')) for s in subjects))
    if applies:
        cr = read(admin, ['get', 'clusterrole', b['roleRef']['name']])
        require(cr['metadata']['name'] != 'cluster-admin', 'Local setup safety check failed')
        require(not any(('*' in v for rule in cr.get('rules', []) for key in ['apiGroups', 'resources', 'verbs'] for v in rule.get(key, []))), 'Local setup safety check failed')
        matched.append({'binding': b['metadata']['name'], 'role': cr['metadata']['name'], 'rules': cr.get('rules', [])})
namespace_bindings = []
for b in read(admin, ['get', 'rolebindings', '--all-namespaces'])['items']:
    applies = any((s['kind'] == 'User' and s['name'] == identity['username'] or (s['kind'] == 'Group' and s['name'] in groups) or (s['kind'] == 'ServiceAccount' and s['name'] == 'incident-remediator' and (s.get('namespace') == 'incident-demo')) for s in b.get('subjects', [])))
    if applies:
        require(b['metadata']['namespace'] == 'incident-demo' and b['metadata']['name'] == 'incident-remediator' and (b['roleRef']['kind'] == 'Role'), 'Unexpected effective RoleBinding')
        namespace_bindings.append(b['metadata']['namespace'] + '/' + b['metadata']['name'])
require(namespace_bindings == ['incident-demo/incident-remediator'], 'Local setup safety check failed')
claims = json.loads(base64.urlsafe_b64decode((LOCAL / 'incident-remediator.token').read_text().strip().split('.')[1] + '==='))
result = {'context': 'docker-desktop', 'endpoint': config['clusters'][0]['cluster']['server'], 'namespace': 'incident-demo', 'identity': identity, 'deployment': {'name': 'demo-service', 'uid': deployment['metadata']['uid'], 'replicas': deployment['spec']['replicas'], 'readyReplicas': deployment.get('status', {}).get('readyReplicas', 0), 'availableReplicas': deployment.get('status', {}).get('availableReplicas', 0)}, 'pods': [{'name': p['metadata']['name'], 'uid': p['metadata']['uid'], 'phase': p['status']['phase'], 'automountServiceAccountToken': p['spec'].get('automountServiceAccountToken'), 'images': [c.get('imageID') for c in p['status'].get('containerStatuses', [])]} for p in pods], 'role': {'name': role['metadata']['name'], 'rules': role['rules']}, 'roleBinding': {'name': binding['metadata']['name'], 'roleRef': binding['roleRef'], 'subjects': binding['subjects']}, 'inheritedClusterBindings': matched, 'checks': checks, 'tokenExpiresAt': datetime.datetime.fromtimestamp(claims['exp'], datetime.timezone.utc).isoformat(), 'verifiedAt': datetime.datetime.now(datetime.timezone.utc).isoformat(), 'remediationPerformed': False}
require(result['deployment']['replicas'] == 1 and result['deployment']['readyReplicas'] == 1, 'Local setup safety check failed')
out = ROOT / 'docs/phase6-local-setup'
out.mkdir(parents=True, exist_ok=True)
(out / 'verification.json').write_text(json.dumps(result, indent=2) + '\n')
print('VERIFIED', len(checks), 'authorization checks; one ready replica; no remediation performed.')
