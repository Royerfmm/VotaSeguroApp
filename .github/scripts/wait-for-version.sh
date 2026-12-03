#!/usr/bin/env bash
# Waits until every application host runs the given image tag (the hosts check SSM every minute and restart their
# containers) and the API answers again, so the tests never hit the previous version.
# Usage: wait-for-version.sh <auto-scaling-group-name> <image-tag> <api-url>
set -euo pipefail

ASG="$1"
TAG="$2"
API_URL="$3"

INSTANCES="$(aws autoscaling describe-auto-scaling-groups --auto-scaling-group-names "$ASG" \
  --query "AutoScalingGroups[0].Instances[?LifecycleState=='InService'].InstanceId" --output text)"

for attempt in $(seq 1 30); do
  pending=""
  for INSTANCE in $INSTANCES; do
    COMMAND_ID="$(aws ssm send-command --instance-ids "$INSTANCE" --document-name AWS-RunShellScript \
      --comment "VotaSeguro running image tag" --parameters 'commands=["cat /opt/votaseguro/app/.image-tag"]' \
      --query Command.CommandId --output text 2>/dev/null || true)"
    if [ -z "$COMMAND_ID" ]; then
      echo "::warning::SSM is not available on ${INSTANCE}; waiting 3 minutes instead of checking the version."
      sleep 180
      break 2
    fi
    aws ssm wait command-executed --command-id "$COMMAND_ID" --instance-id "$INSTANCE" 2>/dev/null || true
    RUNNING="$(aws ssm get-command-invocation --command-id "$COMMAND_ID" --instance-id "$INSTANCE" \
      --query StandardOutputContent --output text 2>/dev/null | tr -d '[:space:]')"
    if [ "$RUNNING" != "$TAG" ]; then
      pending="$pending $INSTANCE(${RUNNING:-starting})"
    fi
  done
  if [ -z "$pending" ]; then
    echo "Every host runs ${TAG}."
    break
  fi
  echo "Waiting for${pending} to run ${TAG} (attempt ${attempt})"
  sleep 20
done

# The containers need a moment to start after the switch: wait for the API to answer through the gateway.
for attempt in $(seq 1 40); do
  status="$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$API_URL/v1/provinces" || true)"
  if [ "$status" = "401" ]; then
    echo "API is answering."
    exit 0
  fi
  echo "API answered ${status}; waiting (attempt ${attempt})"
  sleep 15
done
echo "::error::The API did not answer after the deployment."
exit 1
