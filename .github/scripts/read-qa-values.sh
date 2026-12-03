#!/usr/bin/env bash
# Exports to the next steps of a job the values the tests need: the URLs of the environment, the log bucket, the
# application hosts and the credentials of the test account. Values come from SSM Parameter Store and Secrets
# Manager (written by Terraform); the password is masked in the logs.
# Usage: read-qa-values.sh <environment>   (qa)
set -euo pipefail

ENVIRONMENT="${1:-qa}"
PARAMETER_PATH="/votaseguro-${ENVIRONMENT}/pipeline"

get() { aws ssm get-parameter --name "${PARAMETER_PATH}/$1" --query Parameter.Value --output text; }

if PASSWORD="$(aws secretsmanager get-secret-value --secret-id "votaseguro-${ENVIRONMENT}/auth/qa-automation-password" \
  --query SecretString --output text 2>/dev/null)"; then
  echo "::add-mask::${PASSWORD}"
else
  PASSWORD=""
  echo "::warning::Secret votaseguro-${ENVIRONMENT}/auth/qa-automation-password not found: apply Terraform for ${ENVIRONMENT} to create the test account."
fi

{
  echo "API_URL=$(get api-url)"
  echo "WEB_URL=$(get web-url)"
  echo "APP_ASG=$(get app-asg)"
  echo "CONFIG_BUCKET=$(get config-bucket)"
  echo "QA_TEST_USERNAME=qa-automation"
  echo "QA_TEST_PASSWORD=${PASSWORD}"
} >> "$GITHUB_ENV"
