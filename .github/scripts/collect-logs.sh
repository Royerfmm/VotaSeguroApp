#!/usr/bin/env bash
# Collects from CloudWatch Logs what the environment logged during the test run: every ECS service (microservices,
# RabbitMQ, n8n, Mailpit, Grafana), the Lambda authorizer and the API Gateway access log. It never fails the
# workflow: missing logs are reported as a warning.
# Usage: collect-logs.sh <name-prefix> <output-dir> [since-minutes, default 60] [max-events-per-group, default 20000]
set -uo pipefail

PREFIX="$1"
OUT="$2"
SINCE_MINUTES="${3:-60}"
MAX_EVENTS="${4:-20000}"
mkdir -p "$OUT"
START_MS=$(( ($(date +%s) - SINCE_MINUTES * 60) * 1000 ))

LOG_GROUPS="$(aws logs describe-log-groups --log-group-name-prefix "/ecs/${PREFIX}/" \
  --query 'logGroups[].logGroupName' --output text 2>/dev/null)"
LOG_GROUPS="$LOG_GROUPS /aws/lambda/${PREFIX}-session-authorizer /aws/apigateway/${PREFIX}-api"

for GROUP in $LOG_GROUPS; do
  FILE="$OUT/$(basename "$GROUP").log"
  # One line per event: ISO time, log stream (task) and message.
  if ! aws logs filter-log-events --log-group-name "$GROUP" --start-time "$START_MS" --max-items "$MAX_EVENTS" \
      --query 'events[].[timestamp,logStreamName,message]' --output json 2>/dev/null \
      | jq -r '.[] | "\((.[0] / 1000) | todate) \(.[1] | split("/") | last) \(.[2] | rtrimstr("\n"))"' > "$FILE"; then
    echo "::warning::Could not read the log group ${GROUP}."
    rm -f "$FILE"
  fi
done

# Quick view: only the requests made by the tests (their transaction ids start with qa-).
grep -h "txn:qa-" "$OUT"/*.log 2>/dev/null | sort > /tmp/test-requests.log || true
mv /tmp/test-requests.log "$OUT/test-requests.log"
find "$OUT" -type f | sort
exit 0
