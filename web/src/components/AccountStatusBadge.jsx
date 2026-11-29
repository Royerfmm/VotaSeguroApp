import { messages } from '../i18n/messages.js';

export default function AccountStatusBadge({ status }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{messages.accountStatus[status] ?? status}</span>;
}
