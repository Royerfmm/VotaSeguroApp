#!/usr/bin/env bash
# Collects the logs of the microservice containers of every application host (Docker Compose) for the time of the
# test run. Each host uploads its logs to the config bucket through SSM; the job then downloads them as an
# artifact. It never fails the workflow: missing logs are reported as a warning.
# Usage: collect-logs.sh <auto-scaling-group-name> <bucket> <run-id> <output-dir> [since, default 60m]
set -uo pipefail

ASG="$1"
BUCKET="$2"
RUN_ID="$3"
OUT="$4"
SINCE="${5:-60m}"
PREFIX="test-logs/${RUN_ID}"
mkdir -p "$OUT"

INSTANCES="$(aws autoscaling describe-auto-scaling-groups --auto-scaling-group-names "$ASG" \
  --query "AutoScalingGroups[0].Instances[].InstanceId" --output text)"

for INSTANCE in $INSTANCES; do
  SCRIPT="set -e; cd /opt/votaseguro/app; rm -rf /tmp/qa-logs; mkdir -p /tmp/qa-logs; \
for service in \$(docker compose ps --services); do \
docker compose logs --no-color --timestamps --since ${SINCE} \$service > /tmp/qa-logs/\$service.log 2>&1 || true; done; \
docker compose ps > /tmp/qa-logs/containers.txt 2>&1 || true; \
aws s3 cp --recursive --quiet /tmp/qa-logs s3://${BUCKET}/${PREFIX}/${INSTANCE}/; rm -rf /tmp/qa-logs"
  PARAMETERS="$(jq -n --arg script "$SCRIPT" '{commands: [$script]}')"
  COMMAND_ID="$(aws ssm send-command --instance-ids "$INSTANCE" --document-name AWS-RunShellScript \
    --comment "VotaSeguro test logs" --parameters "$PARAMETERS" --query Command.CommandId --output text)" || {
    echo "::warning::Could not ask ${INSTANCE} for its logs (SSM)."
    continue
  }
  aws ssm wait command-executed --command-id "$COMMAND_ID" --instance-id "$INSTANCE" || \
    echo "::warning::${INSTANCE} did not finish uploading its logs."
done

aws s3 cp --recursive --quiet "s3://${BUCKET}/${PREFIX}/" "$OUT/" || echo "::warning::No logs were downloaded."
# Quick view: only the requests made by the tests (their transaction ids start with qa-).
grep -rh "txn:qa-" "$OUT" --include='*.log' 2>/dev/null | sort > /tmp/test-requests.log || true
mv /tmp/test-requests.log "$OUT/test-requests.log"
find "$OUT" -type f | sort
exit 0
