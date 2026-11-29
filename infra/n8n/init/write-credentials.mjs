// Writes the n8n credentials file for the local environment from the variables in .env, so no password is
// stored in the repository. The fixed ids match the ones referenced by the workflows in ../workflows.
// Usage: node write-credentials.mjs <output-file>

import { writeFileSync } from 'node:fs';

const output = process.argv[2];
if (!output) {
  throw new Error('Missing output file argument');
}

const credentials = [
  {
    id: 'VotaSeguroRabbit01',
    name: 'VotaSeguro RabbitMQ',
    type: 'rabbitmq',
    data: {
      hostname: process.env.RABBITMQ_HOST ?? 'rabbitmq',
      port: Number(process.env.RABBITMQ_AMQP_PORT ?? 5672),
      username: process.env.RABBITMQ_USER ?? 'votaseguro',
      password: process.env.RABBITMQ_PASSWORD ?? 'votaseguro_pass',
      vhost: process.env.RABBITMQ_VHOST ?? '/',
    },
  },
  {
    id: 'VotaSeguroSmtp001',
    name: 'VotaSeguro SMTP',
    type: 'smtp',
    data: {
      host: process.env.SMTP_HOST ?? 'mailpit',
      port: Number(process.env.SMTP_PORT ?? 1025),
      secure: false,
      disableStartTls: true,
      user: '',
      password: '',
    },
  },
];

writeFileSync(output, JSON.stringify(credentials, null, 2), { mode: 0o600 });
console.log(`Credentials written: ${credentials.map((credential) => credential.name).join(', ')}`);
