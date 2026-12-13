#!/usr/bin/env bash
# Deploys an image tag to the ECS services of one environment: for each service, registers a copy of its current
# task definition with the new image and updates the service (rolling update behind the load balancer). Then
# waits until every service runs the new revision. If ECS rolls a service back (the new tasks never got
# healthy), the deployment fails.
# Usage: deploy-ecs.sh <cluster> <service,service,...> <ecr-registry> <image-tag>
set -euo pipefail

CLUSTER="$1"
IFS=',' read -r -a SERVICES <<< "$2"
REGISTRY="$3"
TAG="$4"

declare -A WANTED
for SERVICE in "${SERVICES[@]}"; do
  CURRENT="$(aws ecs describe-services --cluster "$CLUSTER" --services "$SERVICE" \
    --query 'services[0].taskDefinition' --output text)"
  # Only the fields accepted by register-task-definition are kept.
  aws ecs describe-task-definition --task-definition "$CURRENT" --query taskDefinition --output json \
    | jq --arg image "${REGISTRY}/votaseguro/${SERVICE}:${TAG}" '
        .containerDefinitions[0].image = $image
        | {family, taskRoleArn, executionRoleArn, networkMode, containerDefinitions, volumes,
           placementConstraints, requiresCompatibilities, cpu, memory}
        | with_entries(select(.value != null))' > task-definition.json
  NEW="$(aws ecs register-task-definition --cli-input-json file://task-definition.json \
    --query taskDefinition.taskDefinitionArn --output text)"
  aws ecs update-service --cluster "$CLUSTER" --service "$SERVICE" --task-definition "$NEW" >/dev/null
  WANTED[$SERVICE]="$NEW"
  echo "${SERVICE}: ${NEW}"
done
rm -f task-definition.json

# Up to 20 minutes: each check waits until the deployment of every service finished (completed or failed).
for _ in $(seq 1 80); do
  PENDING=0
  for SERVICE in "${SERVICES[@]}"; do
    read -r STATE TASK_DEF <<< "$(aws ecs describe-services --cluster "$CLUSTER" --services "$SERVICE" \
      --query 'services[0].deployments[?status==`PRIMARY`] | [0].[rolloutState, taskDefinition]' --output text)"
    if [ "$TASK_DEF" != "${WANTED[$SERVICE]}" ]; then
      echo "::error::${SERVICE} was rolled back: the new tasks did not become healthy." >&2
      exit 1
    fi
    case "$STATE" in
      COMPLETED) ;;
      FAILED) echo "::error::The deployment of ${SERVICE} failed." >&2; exit 1 ;;
      *) PENDING=$((PENDING + 1)) ;;
    esac
  done
  if [ "$PENDING" -eq 0 ]; then
    echo "Every service runs ${TAG}."
    exit 0
  fi
  echo "Waiting for ${PENDING} service(s)..."
  sleep 15
done

echo "::error::The services did not finish deploying in 20 minutes." >&2
exit 1
