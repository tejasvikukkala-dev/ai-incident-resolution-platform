#!/usr/bin/env python3
"""Operator-only renewal of the approved, short-lived local service-account credential.
No workload mutation, RBAC mutation, external endpoint, or application execution.
"""
import base64
import datetime
import json
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
KUBECTL = '/Applications/Docker.app/Contents/Resources/bin/kubectl'
DIRECTORY = ROOT / '.local/kubernetes'
ENDPOINT = 'https://127.0.0.1:50540'

def read(*args):
    result = subprocess.run([KUBECTL, *args], capture_output=True, text=True, timeout=15)
    if result.returncode:
        raise RuntimeError('Local credential renewal failed; no token was printed')
    return result.stdout

if read('config', 'current-context').strip() != 'docker-desktop':
    raise RuntimeError('Expected current context docker-desktop')
current = json.loads(read('config', 'view', '--minify', '-o', 'json'))
restricted = json.loads((DIRECTORY / 'incident-remediator.kubeconfig.json').read_text())
if current['clusters'][0]['cluster']['server'] != ENDPOINT or restricted['clusters'][0]['cluster']['server'] != ENDPOINT:
    raise RuntimeError('Pinned local endpoint mismatch')
if restricted['users'][0]['user'] != {'tokenFile': str(DIRECTORY / 'incident-remediator.token')}:
    raise RuntimeError('Unexpected restricted authentication configuration')
# This operator setup step uses the explicitly selected local context solely to mint the SA token.
token = read('--context=docker-desktop', '--request-timeout=10s', '-n', 'incident-demo', 'create', 'token', 'incident-remediator', '--duration=1h').strip()
claims = json.loads(base64.urlsafe_b64decode(token.split('.')[1] + '==='))
if claims['sub'] != 'system:serviceaccount:incident-demo:incident-remediator':
    raise RuntimeError('Unexpected token identity')
fd, name = tempfile.mkstemp(prefix='renew-', dir=DIRECTORY)
try:
    os.fchmod(fd, 0o600)
    with os.fdopen(fd, 'w') as output:
        output.write(token + '\n')
    os.replace(name, DIRECTORY / 'incident-remediator.token')
finally:
    if os.path.exists(name):
        os.unlink(name)
print('Renewed restricted local credential; expires', datetime.datetime.fromtimestamp(claims['exp'], datetime.timezone.utc).isoformat())
