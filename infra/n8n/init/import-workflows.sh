#!/bin/sh
# Entry point of the n8n-init container (compose.dev.yml). It runs every time the environment starts,
# before n8n, and leaves n8n ready to send the welcome e-mail:
#   1. declares the RabbitMQ exchanges and queues read by the workflows;
#   2. imports the RabbitMQ and SMTP credentials, built from the .env variables;
#   3. imports every workflow in /workflows and publishes it, so it is active when n8n starts.
# Every step is idempotent: the same ids are overwritten, nothing is duplicated.
# Development only: QA and PROD create their credentials directly in n8n.
set -eu

INIT_DIR=$(dirname "$0")
CREDENTIALS_FILE=/tmp/votaseguro-credentials.json

node "$INIT_DIR/declare-rabbitmq-topology.mjs"

node "$INIT_DIR/write-credentials.mjs" "$CREDENTIALS_FILE"
n8n import:credentials --input="$CREDENTIALS_FILE"
rm -f "$CREDENTIALS_FILE"

imported=0
for workflow in /workflows/*.json; do
  [ -r "$workflow" ] || continue
  workflow_id=$(node -e 'console.log(JSON.parse(require("fs").readFileSync(process.argv[1], "utf8")).id)' "$workflow")
  n8n import:workflow --input="$workflow"
  n8n publish:workflow --id="$workflow_id"
  echo "Workflow $workflow_id imported and published"
  imported=$((imported + 1))
done

if [ "$imported" -eq 0 ]; then
  echo "No readable workflow found in /workflows (check the infra/n8n/workflows mount)" >&2
  exit 1
fi
