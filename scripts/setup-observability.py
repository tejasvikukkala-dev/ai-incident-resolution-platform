#!/usr/bin/env python3
"""Generate local-only credentials; never print secrets. Run before docker compose up."""
from pathlib import Path
import secrets,os
root=Path(__file__).resolve().parents[1]/'.local'/'observability';root.mkdir(parents=True,exist_ok=True);root.chmod(0o700)
for name in ['metrics-password','webhook-password','grafana-password']:
 path=root/name
 if not path.exists():path.write_text(secrets.token_urlsafe(32))
 path.chmod(0o444)
print('Local credentials are in .local/observability. Use scripts/run-observed-backend.py to load backend credentials.')
