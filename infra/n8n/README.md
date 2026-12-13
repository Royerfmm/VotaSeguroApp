# n8n

Automation workflows, versioned as JSON in `workflows/`.

| Workflow             | Trigger                                      | Action                     |
|----------------------|----------------------------------------------|----------------------------|
| `voter-welcome.json` | RabbitMQ queue `notification.voter-welcome`  | Sends the welcome e-mail   |

In local development the `n8n-init` container of `compose.dev.yml` declares the RabbitMQ queues, creates the
credentials from `.env` and imports the workflows on every start. In QA and PROD the n8n task on Fargate does the
same, with the files Terraform uploads to the configuration bucket and the credentials from Secrets Manager.
