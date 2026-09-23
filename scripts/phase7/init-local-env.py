#!/usr/bin/env python3
"""Create a fresh local .env with random credentials. Never overwrites an existing environment."""
from pathlib import Path
import secrets,os
root=Path(__file__).resolve().parents[2]
text=(root/'.env.example').read_text().replace('DB_PASSWORD=\n','DB_PASSWORD='+secrets.token_urlsafe(32)+'\n').replace('DEV_PASSWORD=\n','DEV_PASSWORD='+secrets.token_urlsafe(32)+'\n')
fd=os.open(root/'.env',os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
with os.fdopen(fd,'w') as f:f.write(text)
print('Created ignored .env with mode 0600. Do not use new DB credentials with an existing volume without an approved rotation.')
