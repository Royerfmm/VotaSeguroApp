// Declares the RabbitMQ exchanges and queues that the n8n workflows read, through the management HTTP API.
// The auth service declares the same topology when it starts (MessagingConfig); doing it here too lets the
// n8n trigger connect even when the auth service has not run yet. The arguments must match MessagingConfig
// exactly, otherwise RabbitMQ rejects the declaration with PRECONDITION_FAILED.
// Runs inside the n8n-init container (Node.js comes with the n8n image).

const baseUrl = process.env.RABBITMQ_MANAGEMENT_URL ?? 'http://rabbitmq:15672';
const vhost = encodeURIComponent(process.env.RABBITMQ_VHOST ?? '/');
const authorization = 'Basic ' + Buffer.from(
  `${process.env.RABBITMQ_USER ?? 'votaseguro'}:${process.env.RABBITMQ_PASSWORD ?? 'votaseguro_pass'}`,
).toString('base64');

const ACCOUNTS_EXCHANGE = 'votaseguro.accounts';
const DEAD_LETTER_EXCHANGE = 'votaseguro.accounts.dlx';
const WELCOME_QUEUE = 'notification.voter-welcome';
const WELCOME_DEAD_LETTER_QUEUE = 'notification.voter-welcome.dlq';
const VOTER_CREATED_ROUTING_KEY = 'account.voter.created';

async function put(path, body) {
  const response = await fetch(`${baseUrl}/api/${path}`, {
    method: 'PUT',
    headers: { authorization, 'content-type': 'application/json' },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new Error(`PUT ${path} failed with ${response.status}: ${await response.text()}`);
  }
}

async function post(path, body) {
  const response = await fetch(`${baseUrl}/api/${path}`, {
    method: 'POST',
    headers: { authorization, 'content-type': 'application/json' },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new Error(`POST ${path} failed with ${response.status}: ${await response.text()}`);
  }
}

const durable = { durable: true, auto_delete: false };

await put(`exchanges/${vhost}/${ACCOUNTS_EXCHANGE}`, { type: 'topic', ...durable, internal: false });
await put(`exchanges/${vhost}/${DEAD_LETTER_EXCHANGE}`, { type: 'direct', ...durable, internal: false });
await put(`queues/${vhost}/${WELCOME_QUEUE}`, {
  ...durable,
  arguments: {
    'x-queue-type': 'quorum',
    'x-delivery-limit': 3,
    'x-dead-letter-exchange': DEAD_LETTER_EXCHANGE,
    'x-dead-letter-routing-key': WELCOME_DEAD_LETTER_QUEUE,
  },
});
await put(`queues/${vhost}/${WELCOME_DEAD_LETTER_QUEUE}`, { ...durable, arguments: { 'x-queue-type': 'quorum' } });
// Creating a binding that already exists is a no-op in RabbitMQ.
await post(`bindings/${vhost}/e/${ACCOUNTS_EXCHANGE}/q/${WELCOME_QUEUE}`, { routing_key: VOTER_CREATED_ROUTING_KEY });
await post(`bindings/${vhost}/e/${DEAD_LETTER_EXCHANGE}/q/${WELCOME_DEAD_LETTER_QUEUE}`, {
  routing_key: WELCOME_DEAD_LETTER_QUEUE,
});

console.log(`RabbitMQ topology ready: ${ACCOUNTS_EXCHANGE} -> ${WELCOME_QUEUE} (DLQ ${WELCOME_DEAD_LETTER_QUEUE})`);
