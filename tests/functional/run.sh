#!/usr/bin/env bash
# Runs the API functional tests (Postman collection) against an environment with Newman.
# Required: API_URL (API Gateway URL without a trailing slash) and QA_TEST_PASSWORD.
# Optional: QA_TEST_USERNAME (qa-automation), QA_TEST_EMAIL, REPORT_DIR (reports).
# Writes reports/newman-report.html (visual report) and reports/newman-junit.xml.
set -euo pipefail
cd "$(dirname "$0")"

: "${API_URL:?Set API_URL}"
: "${QA_TEST_PASSWORD:?Set QA_TEST_PASSWORD}"
USERNAME="${QA_TEST_USERNAME:-qa-automation}"
CLIENT_TYPE="MOBILE"
REPORT_DIR="${REPORT_DIR:-reports}"
mkdir -p "$REPORT_DIR"

# Waits until no earlier run keeps the session of the test account open.
bash ../wait-for-free-session.sh "$API_URL" "$CLIENT_TYPE"

# The report is public (GitHub artifact): it never shows the password nor the tokens of the login requests.
LOGIN_REQUESTS="Login with valid credentials,Login with a wrong password is rejected,Second login with the same client is rejected (single session),Token refresh"

npx newman run votaseguro.postman_collection.json \
  --environment qa.postman_environment.json \
  --env-var "baseUrl=$API_URL" \
  --env-var "username=$USERNAME" \
  --env-var "password=$QA_TEST_PASSWORD" \
  --env-var "clientType=$CLIENT_TYPE" \
  --env-var "testEmail=${QA_TEST_EMAIL:-qa-automation@example.com}" \
  --timeout-request 30000 \
  --reporters cli,htmlextra,junit \
  --reporter-htmlextra-export "$REPORT_DIR/newman-report.html" \
  --reporter-htmlextra-title "VotaSeguro - QA functional tests" \
  --reporter-htmlextra-skipEnvironmentVars "password" \
  --reporter-htmlextra-hideRequestBody "$LOGIN_REQUESTS" \
  --reporter-htmlextra-hideResponseBody "$LOGIN_REQUESTS" \
  --reporter-htmlextra-skipHeaders "Authorization" \
  --reporter-junit-export "$REPORT_DIR/newman-junit.xml"
