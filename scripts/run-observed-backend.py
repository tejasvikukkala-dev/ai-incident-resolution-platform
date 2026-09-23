#!/usr/bin/env python3
from pathlib import Path
import os,subprocess
root=Path(__file__).resolve().parents[1];env=os.environ.copy()
for key,name in [('METRICS_PASSWORD','metrics-password'),('MONITORING_WEBHOOK_PASSWORD','webhook-password')]:env[key]=(root/'.local'/'observability'/name).read_text().strip()
env.setdefault('OPERATIONAL_EVIDENCE_ENABLED','true');env.setdefault('VERIFICATION_PROVIDER','prometheus')
os.execvpe('java',['java','-jar',str(root/'target/incident-resolution-0.1.0-SNAPSHOT.jar'),'--spring.profiles.active=dev'],env)
