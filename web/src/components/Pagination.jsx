import { messages } from '../i18n/messages.js';

export default function Pagination({ page, totalPages, totalItems, onChange, noun }) {
  const text = messages.pagination;
  if (totalPages <= 1) {
    return <p className="muted">{text.total(totalItems, noun)}</p>;
  }
  return (
    <nav className="pagination" aria-label={text.label}>
      <button type="button" onClick={() => onChange(page - 1)} disabled={page === 0}>
        {text.previous}
      </button>
      <span>{text.status(page + 1, totalPages, totalItems, noun)}</span>
      <button type="button" onClick={() => onChange(page + 1)} disabled={page + 1 >= totalPages}>
        {text.next}
      </button>
    </nav>
  );
}
