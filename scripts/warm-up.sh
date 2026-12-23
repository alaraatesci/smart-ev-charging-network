#!/usr/bin/env bash
# Wakes every service of a deployment that scales to zero (Azure Container Apps), before a demo or a test.
# One public request per service through the frontend; each is retried until the service itself answers
# (any status except 000/502/503/504 from the proxy). A 401 from a protected service means it is awake.
#
#   scripts/warm-up.sh https://frontend.<id>.<region>.azurecontainerapps.io
set -euo pipefail

BASE="${1:?Usage: $0 <frontend-url>}"
BASE="${BASE%/}"
TRIES="${WARM_UP_TRIES:-30}"   # x 5 s = 2.5 minutes per service at most

start="$(date -u -v+1d +%Y-%m-%dT10:00:00Z 2>/dev/null || date -u -d tomorrow +%Y-%m-%dT10:00:00Z)"
end="${start/T10:/T11:}"
targets=(
  "frontend|/healthz"
  "station-service|/api/stations"
  "reservation-service|/api/charging-points/1/availability?start=$start&end=$end"
  "charging-service|/api/charging/sessions"
  "billing-service|/api/billing/bills"
)

failed=0
for target in "${targets[@]}"; do
  name="${target%%|*}"
  path="${target#*|}"
  for ((i = 1; i <= TRIES; i++)); do
    status="$(curl -s -o /dev/null -w '%{http_code}' --max-time 60 "$BASE$path" || true)"
    case "$status" in
      000 | 502 | 503 | 504) sleep 5 ;;
      *) echo "awake  $name (HTTP $status)"; continue 2 ;;
    esac
  done
  echo "ASLEEP $name (last HTTP $status after $TRIES tries)"
  failed=1
done
exit "$failed"
