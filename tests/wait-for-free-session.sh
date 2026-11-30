#!/usr/bin/env bash
# The account has one session per client type. If an earlier run stopped before its logout, that session ends by
# itself after 5 minutes without heartbeat: this script waits for it (signs in and out to check) instead of letting
# the tests fail with 409 SESSION_ALREADY_ACTIVE. It also waits while the auth service is still starting.
# Usage: wait-for-free-session.sh <api_url> <client_type>; needs QA_TEST_PASSWORD (QA_TEST_USERNAME optional).
set -euo pipefail

API_URL="$1"
CLIENT_TYPE="$2"
: "${QA_TEST_PASSWORD:?Set QA_TEST_PASSWORD}"
USERNAME="${QA_TEST_USERNAME:-qa-automation}"
BODY_FILE="$(mktemp)"
trap 'rm -f "$BODY_FILE"' EXIT

login_body="$(jq -n --arg u "$USERNAME" --arg p "$QA_TEST_PASSWORD" --arg c "$CLIENT_TYPE" \
  '{username: $u, password: $p, clientType: $c, deviceLabel: "QA pipeline - session check"}')"
for attempt in $(seq 1 7); do
  status="$(curl -s -o "$BODY_FILE" -w '%{http_code}' --max-time 20 -X POST "$API_URL/v1/auth/login" \
    -H 'Content-Type: application/json' -d "$login_body" || true)"
  if [ "$status" = "200" ]; then
    token="$(jq -r .accessToken "$BODY_FILE")"
    curl -s -o /dev/null --max-time 20 -X POST "$API_URL/v1/auth/logout" -H "Authorization: Bearer $token" || true
    echo "The $CLIENT_TYPE session of $USERNAME is free."
    exit 0
  fi
  if [ "$status" = "409" ] || [ "$status" = "429" ]; then
    echo "HTTP $status: an earlier session is still open or the login limit was reached; waiting 60 s (attempt $attempt)"
    sleep 60
    continue
  fi
  if [ "$status" = "000" ] || [ "$status" = "502" ] || [ "$status" = "503" ] || [ "$status" = "504" ]; then
    # Right after a deployment the gateway can answer before the auth service is up.
    echo "HTTP $status: the auth service is still starting; waiting 30 s (attempt $attempt)"
    sleep 30
    continue
  fi
  echo "::error::Sign-in of $USERNAME failed with HTTP $status. Check the account and its secret in Secrets Manager."
  exit 1
done
echo "::error::The $CLIENT_TYPE session of $USERNAME is still in use after 7 minutes."
exit 1
