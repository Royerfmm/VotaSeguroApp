#!/usr/bin/env bash
# Resumes the health checks of an Auto Scaling Group that uses the load balancer health (PROD) once every host
# is healthy. Terraform creates that group with them suspended, so the hosts are not replaced before the first
# deployment starts their containers. Does nothing for groups that use the EC2 health (QA).
# Usage: resume-health-checks.sh <auto-scaling-group-name>
set -euo pipefail

ASG="$1"

asg() {
  aws autoscaling describe-auto-scaling-groups --auto-scaling-group-names "$ASG" \
    --query "AutoScalingGroups[0].$1" --output text
}

if [ "$(asg HealthCheckType)" != "ELB" ]; then
  echo "${ASG} uses EC2 health checks; nothing to resume."
  exit 0
fi

DESIRED="$(asg DesiredCapacity)"
TARGET_GROUP="$(asg 'TargetGroupARNs[0]')"

for attempt in $(seq 1 60); do
  COUNT="$(aws elbv2 describe-target-health --target-group-arn "$TARGET_GROUP" \
    --query "length(TargetHealthDescriptions[?TargetHealth.State=='healthy'])" --output text)"
  echo "Healthy hosts: ${COUNT} of ${DESIRED}"
  if [ "$COUNT" -ge "$DESIRED" ]; then
    aws autoscaling resume-processes --auto-scaling-group-name "$ASG" --scaling-processes HealthCheck ReplaceUnhealthy
    echo "Health checks of ${ASG} resumed."
    exit 0
  fi
  sleep 15
done

echo "The hosts did not become healthy in 15 minutes; the health checks stay suspended." >&2
exit 1
