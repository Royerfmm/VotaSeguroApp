#!/usr/bin/env bash
# Replaces, one at a time, the ECS hosts of a microservice that were started from an older launch template version
# (a configuration change made by Terraform). AWS Academy does not allow instance refreshes, so each old host is
# drained (ECS moves its task to another host when there is one), terminated, and the Auto Scaling Group starts a
# new one with the current launch template. The next host is only replaced when the service is stable again.
# Usage: replace-outdated-hosts.sh <cluster> <auto-scaling-group-name> <ecs-service>
set -euo pipefail

CLUSTER="$1"
ASG="$2"
SERVICE="$3"

asg() {
  aws autoscaling describe-auto-scaling-groups --auto-scaling-group-names "$ASG" \
    --query "AutoScalingGroups[0].$1" --output text
}

WANTED="$(asg LaunchTemplate.Version)"
OUTDATED="$(asg "Instances[?LaunchTemplate.Version!='${WANTED}'].InstanceId")"

if [ -z "$OUTDATED" ] || [ "$OUTDATED" = "None" ]; then
  echo "${ASG}: every host runs launch template version ${WANTED}."
  exit 0
fi

for OLD in $OUTDATED; do
  echo "${ASG}: replacing ${OLD} (launch template version ${WANTED} wanted)."
  CONTAINER_INSTANCE="$(aws ecs list-container-instances --cluster "$CLUSTER" \
    --filter "ec2InstanceId == ${OLD}" --query 'containerInstanceArns[0]' --output text)"
  if [ -n "$CONTAINER_INSTANCE" ] && [ "$CONTAINER_INSTANCE" != "None" ]; then
    aws ecs update-container-instances-state --cluster "$CLUSTER" \
      --container-instances "$CONTAINER_INSTANCE" --status DRAINING >/dev/null
  fi
  aws autoscaling terminate-instance-in-auto-scaling-group --instance-id "$OLD" \
    --no-should-decrement-desired-capacity >/dev/null

  # The new host joins the cluster and ECS starts the task on it (up to 15 minutes).
  for _ in $(seq 1 60); do
    sleep 15
    read -r RUNNING DESIRED <<< "$(aws ecs describe-services --cluster "$CLUSTER" --services "$SERVICE" \
      --query 'services[0].[runningCount, desiredCount]' --output text)"
    STILL_THERE="$(asg "Instances[?InstanceId=='${OLD}'].InstanceId")"
    echo "${SERVICE}: ${RUNNING} of ${DESIRED} tasks running"
    if [ "$RUNNING" -ge "$DESIRED" ] && { [ -z "$STILL_THERE" ] || [ "$STILL_THERE" = "None" ]; }; then
      continue 2
    fi
  done

  echo "::error::The replacement of ${OLD} did not run ${SERVICE} in 15 minutes." >&2
  exit 1
done
