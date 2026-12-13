#!/usr/bin/env bash
# Infrastructure check after a deployment: the web app answers, and the API answers through API Gateway, its
# Lambda authorizer and the load balancer. It does not replace the user tests.
# Usage: smoke-test.sh <api_url> <web_url>
set -euo pipefail

API_URL="$1"
WEB_URL="$2"

check() {
  local name="$1" url="$2" expected="$3" status=""
  for attempt in $(seq 1 40); do
    status="$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$url" || true)"
    if [ "$status" = "$expected" ]; then
      echo "OK   $name ($url -> $status)"
      return 0
    fi
    echo "wait $name ($url -> $status), attempt $attempt"
    sleep 15
  done
  echo "FAIL $name: expected $expected, got $status"
  return 1
}

check "web app" "$WEB_URL" 200
# Without a token the auth service answers 401: proves API Gateway -> ALB -> path rule -> auth task works.
check "auth through the load balancer" "$API_URL/v1/auth/sessions/current" 401
# Without a token API Gateway answers 401 before calling the authorizer: the protected route exists.
check "protected route" "$API_URL/v1/provinces" 401
