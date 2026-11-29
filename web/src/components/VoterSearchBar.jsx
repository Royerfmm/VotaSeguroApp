import { useEffect, useState } from 'react';
import { listFaculties } from '../api/catalogApi.js';
import { messages } from '../i18n/messages.js';

const text = messages.search;

export const EMPTY_FILTERS = { query: '', facultyCode: '', accountStatus: '' };

/**
 * Search by national id or name, with faculty and account status filters.
 */
export default function VoterSearchBar({ token, onSearch }) {
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const [faculties, setFaculties] = useState([]);

  useEffect(() => {
    listFaculties(token).then(setFaculties).catch(() => setFaculties([]));
  }, [token]);

  function update(field) {
    return (event) => setFilters((current) => ({ ...current, [field]: event.target.value }));
  }

  function handleSubmit(event) {
    event.preventDefault();
    onSearch(filters);
  }

  function handleClear() {
    setFilters(EMPTY_FILTERS);
    onSearch(EMPTY_FILTERS);
  }

  return (
    <form className="search" role="search" aria-label={text.label} onSubmit={handleSubmit}>
      <div className="field grow">
        <label htmlFor="query">{text.query}</label>
        <input id="query" value={filters.query} onChange={update('query')} placeholder={text.queryPlaceholder} />
      </div>
      <div className="field">
        <label htmlFor="filterFaculty">{text.faculty}</label>
        <select id="filterFaculty" value={filters.facultyCode} onChange={update('facultyCode')}>
          <option value="">{text.allFaculties}</option>
          {faculties.map((faculty) => (
            <option key={faculty.code} value={faculty.code}>{faculty.code}</option>
          ))}
        </select>
      </div>
      <div className="field">
        <label htmlFor="filterAccount">{text.accountStatus}</label>
        <select id="filterAccount" value={filters.accountStatus} onChange={update('accountStatus')}>
          <option value="">{text.allStatuses}</option>
          {Object.entries(messages.accountStatus).map(([status, label]) => (
            <option key={status} value={status}>{label}</option>
          ))}
        </select>
      </div>
      <button type="submit">{text.submit}</button>
      <button type="button" className="secondary" onClick={handleClear}>{text.clear}</button>
    </form>
  );
}
