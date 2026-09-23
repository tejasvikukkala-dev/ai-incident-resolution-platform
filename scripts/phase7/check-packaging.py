#!/usr/bin/env python3
"""Offline integrity/packaging checks; never starts services or connects to Kubernetes."""
from pathlib import Path
import hashlib,json,re,sys
root=Path(__file__).resolve().parents[2];errors=[]
for name,digest in json.loads((root/'docs/phase7/migration-checksums.json').read_text()).items():
 if hashlib.sha256((root/name).read_bytes()).hexdigest()!=digest:errors.append('Applied migration changed: '+name)
ignore=(root/'.gitignore').read_text()
for item in ['target/','.local/','.env','**/node_modules/','frontend/dist/','*.kubeconfig']:
 if item not in ignore:errors.append('Missing ignore rule: '+item)
excluded={'.local','.git','target','node_modules','dist','.idea','.codex','.mvn'}
patterns=[r'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',r'AKIA[0-9A-Z]{16}',r'(?<![A-Za-z0-9])eyJ[A-Za-z0-9_-]{15,}\.eyJ[A-Za-z0-9_-]{15,}\.[A-Za-z0-9_-]{15,}']
for p in root.rglob('*'):
 if not p.is_file() or excluded.intersection(p.relative_to(root).parts) or p.suffix in {'.png','.jpg','.jpeg'} or p.name.startswith('.env'):continue
 try:text=p.read_text()
 except UnicodeDecodeError:continue
 if any(re.search(pattern,text) for pattern in patterns):errors.append('Possible credential material (review privately): '+str(p.relative_to(root)))
# Normal chart never grants remediation access or enables it.
chart=root/'deploy/helm/incident-platform/templates'
for p in chart.glob('*.yaml'):
 text=p.read_text()
 if 'kind: ClusterRole' in text or 'kind: RoleBinding' in text:errors.append('Unexpected application Kubernetes privilege: '+p.name)
for p in (root/'deploy/aws/iam').glob('*.json'):json.loads(p.read_text())
# Relative documentation links in the newly maintained documentation only.
docs=[root/'README.md',root/'FINAL-PROJECT-REPORT.md']
for d in ['architecture','operations','demo','portfolio','screenshots']:
 docs.extend((root/'docs'/d).glob('*.md'))
for p in docs:
 if not p.exists():continue
 for ref in re.findall(r'\]\(([^)]+)\)',p.read_text()):
  if '://' in ref or ref.startswith('#'):continue
  target=ref.split('#')[0].split(' "')[0]
  if target and not (p.parent/target).exists():errors.append(f'Broken link in {p.relative_to(root)}: {ref}')
if errors:
 print('\n'.join(errors));sys.exit(1)
print('PASS: migration integrity, ignore rules, credential-pattern scan, IAM JSON, chart identity boundary and documentation links')
