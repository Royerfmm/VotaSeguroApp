#!/usr/bin/env bash
# Replaces, one at a time, the application hosts that were started from an older launch template version (a
# configuration change made by Terraform). AWS Academy does not allow instance refreshes, so each old host is
# terminated and the Auto Scaling Group starts a new one with the current launch template; the next host is only
# replaced when the load balancer sees the new one healthy.
# Usage: replace-outdated-hosts.sh <auto-scaling-group-name>
set -euo pipefail

ASG="$1"

asg() {
  aws autoscaling describe-auto-scaling-groups --auto-scaling-group-names "$ASG" \
    --query "AutoScalingGroups[0].$1" --output text
}

WANTED="$(asg LaunchTemplate.Version)"
DESIRED="$(asg DesiredCapacity)"
TARGET_GROUP="$(asg 'TargetGroupARNs[0]')"
OUTDATED="$(asg "Instances[?LaunchTemplate.Version!='${WANTED}'].InstanceId")"

if [ -z "$OUTDATED" ] || [ "$OUTDATED" = "None" ]; then
  echo "Every host runs launch template version ${WANTED}."
  exit 0
fi

for OLD in $OUTDATED; do
  echo "Replacing ${OLD} (launch template version ${WANTED} wanted)."
  aws ec2 terminate-instances --instance-ids "$OLD" >/dev/null

  for attempt in $(seq 1 60); do
    sleep 15
    HEALTHY="$(aws elbv2 describe-target-health --target-group-arn "$TARGET_GROUP" \
      --query "TargetHealthDescriptions[?TargetHealth.State=='healthy'].Target.Id" --output text)"
    COUNT="$(echo "$HEALTHY" | wc -w)"
    echo "Healthy hosts: ${COUNT} of ${DESIRED}"
    if [ "$COUNT" -ge "$DESIRED" ] && ! echo "$HEALTHY" | grep -qw "$OLD"; then
      continue 2
    fi
  done

  echo "The replacement of ${OLD} did not become healthy in 15 minutes." >&2
  exit 1
done
