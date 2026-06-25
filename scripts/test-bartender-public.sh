#!/usr/bin/env bash
set -euo pipefail

DEMAND="${1:-想要一杯清爽、低酒精、适合晚上放松喝的鸡尾酒}"
HOST="${DRINKUP_BACKEND_HOST:-http://localhost:8080}"

payload=$(printf '{"userDemand":%s,"user_id":0}' "$(python3 -c 'import json,sys; print(json.dumps(sys.argv[1], ensure_ascii=False))' "$DEMAND")")

tmp_body="$(mktemp)"
trap 'rm -f "$tmp_body"' EXIT

echo "Calling bartender public API..."
echo "Host: $HOST"
echo "Demand: $DEMAND"
echo

start_ts=$(date +%s)
http_code=$(
  curl -sS \
    -o "$tmp_body" \
    -w "%{http_code}" \
    -X POST "$HOST/api/workflow/v2/bartender/public" \
    -H "Content-Type: application/json" \
    --data "$payload"
)
end_ts=$(date +%s)
duration=$((end_ts - start_ts))

echo "HTTP status: $http_code"
echo "Duration: ${duration}s"
echo
echo "Response preview:"
python3 - "$tmp_body" <<'PY'
import json
import sys

path = sys.argv[1]
text = open(path, "r", encoding="utf-8").read()
try:
    data = json.loads(text)
    print(json.dumps(data, ensure_ascii=False, indent=2)[:4000])
except Exception:
    print(text[:4000])
PY
