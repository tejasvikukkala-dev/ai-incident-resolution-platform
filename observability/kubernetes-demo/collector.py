"""Read-only, localhost-only collector for the owned local demo pods; stdlib only.
Operational values come from pod /metrics; limits and readiness come from Kubernetes.
No commands, write requests, credential fallback, or substituted missing measurements.
"""
import base64
import json
import math
import os
from pathlib import Path
import re
import ssl
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = Path(__file__).resolve().parents[2]
DIRECTORY = ROOT / '.local/kubernetes-monitor'
ENDPOINT = 'https://127.0.0.1:50540'
NAMESPACE = 'incident-demo'
DEPLOYMENT = 'demo-service'
IDENTITY = 'system:serviceaccount:incident-demo:incident-monitor'
ALLOWED = {
    'http_server_requests_seconds_count', 'http_server_requests_seconds_bucket',
    'http_server_requests_seconds_sum', 'process_cpu_seconds_total',
    'process_resident_memory_bytes',
}
LINE = re.compile(r'([a-zA-Z_:][a-zA-Z0-9_:]*)(\{[^\n]*\})?\s+([^\s]+)$')

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        raise ValueError('Redirect denied')

class Kubernetes:
    def __init__(self):
        config = json.loads((DIRECTORY / 'config.json').read_text())
        if config != {'endpoint': ENDPOINT, 'namespace': NAMESPACE, 'identity': IDENTITY}:
            raise ValueError('Unexpected monitoring target')
        context = ssl.create_default_context(cafile=str(DIRECTORY / 'ca.crt'))
        self.http = urllib.request.build_opener(urllib.request.ProxyHandler({}),
            urllib.request.HTTPSHandler(context=context), NoRedirect())

    def get(self, path, deadline, text=False):
        if not path.startswith('/api/v1/namespaces/incident-demo/') and not path.startswith('/apis/apps/v1/namespaces/incident-demo/'):
            raise ValueError('Unexpected API path')
        token_file = DIRECTORY / 'token'
        stat = token_file.lstat()
        if token_file.is_symlink() or stat.st_uid != os.getuid() or stat.st_mode & 0o077:
            raise ValueError('Unsafe credential file')
        token = token_file.read_text().strip()
        claims = json.loads(base64.urlsafe_b64decode(token.split('.')[1] + '==='))
        if claims.get('sub') != IDENTITY or claims.get('exp', 0) <= time.time() + 5:
            raise ValueError('Restricted credential unavailable')
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError('Collection deadline')
        request = urllib.request.Request(ENDPOINT + path, headers={'Authorization': 'Bearer ' + token}, method='GET')
        with self.http.open(request, timeout=min(2, remaining)) as response:
            body = response.read(262145)
            if len(body) > 262144:
                raise ValueError('Oversized monitoring response')
        return body.decode() if text else json.loads(body)

def cpu_quantity(value):
    value = str(value)
    factor = 0.001 if value.endswith('m') else 1
    result = float(value[:-1] if factor == 0.001 else value) * factor
    if not math.isfinite(result) or result <= 0:
        raise ValueError('Missing/invalid CPU limit')
    return result

def memory_quantity(value):
    match = re.fullmatch(r'(\d+(?:\.\d+)?)(Ki|Mi|Gi|K|M|G)?', str(value))
    if not match:
        raise ValueError('Missing/invalid memory limit')
    result = float(match[1]) * {'Ki': 1024, 'Mi': 1024**2, 'Gi': 1024**3, 'K': 1000, 'M': 10**6, 'G': 10**9, None: 1}[match[2]]
    if result <= 0 or not math.isfinite(result):
        raise ValueError('Invalid memory limit')
    return result

def owner(resource, kind):
    return next((o for o in resource['metadata'].get('ownerReferences', []) if o.get('controller') is True and o.get('kind') == kind), None)

def label(value):
    return str(value).replace('\\', '\\\\').replace('"', '\\"').replace('\n', '\\n')

def measured_lines(payload, labels):
    lines = []
    seen = set()
    for raw in payload.splitlines():
        if not raw.strip() or raw.startswith('#'):
            continue
        match = LINE.fullmatch(raw.strip())
        if not match or match[1] not in ALLOWED:
            continue
        value = float(match[3])
        if not math.isfinite(value) or value < 0:
            raise ValueError('Invalid measured sample')
        existing = (match[2] or '{}')[1:-1]
        # Only dimensions emitted by the approved workload are accepted, never target labels.
        if existing and not re.fullmatch(r'(status="(?:200|500)"|le="(?:[0-9.]+|\+Inf)")', existing):
            raise ValueError('Unexpected metric labels')
        key = (match[1], existing)
        if key in seen:
            raise ValueError('Duplicate metric sample')
        seen.add(key)
        lines.append(f'{match[1]}{{{existing + "," if existing else ""}{labels}}} {match[3]}')
    required = {(n, '') for n in ['process_cpu_seconds_total', 'process_resident_memory_bytes', 'http_server_requests_seconds_sum']}
    required |= {('http_server_requests_seconds_count', 'status="200"'), ('http_server_requests_seconds_count', 'status="500"'), ('http_server_requests_seconds_bucket', 'le="+Inf"')}
    if not required.issubset(seen):
        raise ValueError('Incomplete pod metrics')
    return lines

def collect(api):
    deadline = time.monotonic() + 4
    deployment = api.get('/apis/apps/v1/namespaces/incident-demo/deployments/demo-service', deadline)
    if deployment['metadata'].get('deletionTimestamp'):
        raise ValueError('Workload deleting')
    pods = api.get('/api/v1/namespaces/incident-demo/pods?labelSelector=app%3Ddemo-service&limit=20', deadline)
    if pods.get('metadata', {}).get('continue'):
        raise ValueError('Too many pods')
    owned = []
    replica_sets = {}
    for pod in pods['items']:
        reference = owner(pod, 'ReplicaSet')
        if not reference:
            continue
        name = reference['name']
        if not re.fullmatch(r'[a-z0-9][a-z0-9.-]{0,252}', name):
            raise ValueError('Invalid ReplicaSet name')
        if name not in replica_sets:
            replica_sets[name] = api.get('/apis/apps/v1/namespaces/incident-demo/replicasets/' + name, deadline)
        rs = replica_sets[name]
        parent = owner(rs, 'Deployment')
        if rs['metadata']['uid'] != reference['uid'] or not parent or parent['uid'] != deployment['metadata']['uid'] or parent['name'] != DEPLOYMENT:
            continue
        if not pod['metadata'].get('deletionTimestamp'):
            owned.append(pod)
    result = []
    ready = 0
    for pod in owned:
        name = pod['metadata']['name']
        if not re.fullmatch(r'[a-z0-9][a-z0-9.-]{0,252}', name):
            raise ValueError('Invalid pod name')
        containers = pod['spec']['containers']
        if len(containers) != 1 or containers[0]['name'] != 'demo':
            raise ValueError('Unexpected workload layout')
        labels = f'namespace="incident-demo",deployment="demo-service",pod="{label(name)}",pod_uid="{label(pod["metadata"]["uid"])}"'
        payload = api.get('/api/v1/namespaces/incident-demo/pods/' + name + ':8090/proxy/metrics', deadline, text=True)
        result.extend(measured_lines(payload, labels))
        limits = containers[0]['resources']['limits']
        result.append(f'process_cpu_limit_cores{{{labels}}} {cpu_quantity(limits["cpu"])}')
        result.append(f'process_memory_limit_bytes{{{labels}}} {memory_quantity(limits["memory"])}')
        is_ready = any(c.get('type') == 'Ready' and c.get('status') == 'True' for c in pod.get('status', {}).get('conditions', []))
        ready += int(is_ready)
        result.append(f'incident_demo_pod_ready{{{labels}}} {int(is_ready)}')
        statuses = pod.get('status', {}).get('containerStatuses', [])
        for status in statuses:
            if status['name'] == 'demo' and 'restartCount' in status:
                result.append(f'incident_demo_container_restarts_total{{{labels}}} {int(status["restartCount"])}')
    desired = int(deployment['spec']['replicas'])
    available = int(deployment.get('status', {}).get('availableReplicas', 0))
    observed = deployment.get('status', {}).get('observedGeneration', 0) >= deployment['metadata']['generation']
    result += [f'incident_demo_workload_desired_replicas {desired}', f'incident_demo_workload_available_replicas {available}',
               f'incident_demo_owned_pods {len(owned)}', f'incident_demo_ready_pods {ready}', f'incident_demo_generation_observed {int(observed)}']
    return '\n'.join(result) + '\n'

class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_GET(self):
        if self.path != '/metrics':
            self.send_error(404)
            return
        try:
            data = collect(self.server.kubernetes).encode()
        except Exception:
            # No cached/partial samples, zero substitution, exception body or credential output.
            self.send_response(503)
            self.end_headers()
            self.wfile.write(b'Current Kubernetes monitoring evidence unavailable\n')
            return
        self.send_response(200)
        self.send_header('Content-Type', 'text/plain; version=0.0.4')
        self.end_headers()
        self.wfile.write(data)

if __name__ == '__main__':
    server = ThreadingHTTPServer(('127.0.0.1', 18091), Handler)
    server.kubernetes = Kubernetes()
    server.serve_forever()
