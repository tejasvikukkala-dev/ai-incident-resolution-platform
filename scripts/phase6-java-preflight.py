#!/usr/bin/env python3
"""Run only the Java provider's read-only diagnostic. Never starts Spring or an execution worker."""
from pathlib import Path
import subprocess
import tempfile
import zipfile
ROOT = Path(__file__).resolve().parents[1]
jar = ROOT / 'target/incident-resolution-0.1.0-SNAPSHOT.jar'
if not jar.is_file():
    raise SystemExit('Build the backend first')
with tempfile.TemporaryDirectory(prefix='phase6-java-preflight-') as directory:
    with zipfile.ZipFile(jar) as archive:
        for name in archive.namelist():
            if name.startswith('BOOT-INF/lib/') and name.endswith('.jar') and '..' not in Path(name).parts:
                archive.extract(name, directory)
    classpath = str(ROOT / 'target/classes') + ':' + directory + '/BOOT-INF/lib/*'
    completed = subprocess.run(['java', '-cp', classpath,
        'com.incidentresolution.remediationexecution.control.ReadOnlyKubernetesPreflight',
        str(ROOT / '.local/kubernetes/incident-remediator.kubeconfig.json')], cwd=ROOT, timeout=90)
    raise SystemExit(completed.returncode)
