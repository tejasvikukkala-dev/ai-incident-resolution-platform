#!/bin/sh
# Isolated containers only. Runs no AI call, remediation or excessive load.
set -eu
./mvnw -B -ntp -Pintegration '-Dit.test=FoundationIT#boundedPerformanceBaselineOnIsolatedContainers' verify
cat target/phase7-performance.json
