// Writes the n8n credentials file from the variables in .env, so no password is
// stored in the repository. The fixed ids match the ones referenced by the workflows in ../workflows.
// Usage: node write-credentials.mjs <output-file>

import { writeFileSync } from 'node:fs';

const output = process.argv[2];
if (!output) {
  throw new Error('Missing output file argument');
}

// Without SMTP variables (local environment) the e-mails go to the Mailpit sandbox.
const smtpHost = process.env.SMTP_HOST || 'mailpit';
const smtpPort = Number(process.env.SMTP_PORT || 1025);
const smtpUser = process.env.SMTP_USER ?? '';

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
      host: smtpHost,
      port: smtpPort,
      // Port 465 uses TLS from the start; other ports upgrade with STARTTLS when the server has a user.
      secure: smtpPort === 465,
      disableStartTls: !smtpUser,
      user: smtpUser,
      password: process.env.SMTP_PASSWORD ?? '',
    },
  },
];

writeFileSync(output, JSON.stringify(credentials, null, 2), { mode: 0o600 });
console.log(`Credentials written: ${credentials.map((credential) => credential.name).join(', ')}`);
