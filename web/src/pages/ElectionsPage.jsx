import { useCallback, useEffect, useState } from 'react';
import { changeElectionStatus, createElection, searchElections, updateElection } from '../api/electionApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import ElectionForm from '../components/ElectionForm.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Pagination from '../components/Pagination.jsx';
import { messages } from '../i18n/messages.js';

const PAGE_SIZE = 20;
const text = messages.elections;

/** Actions an administrator can take in each status, in the order they are shown. */
const ACTIONS = {
  DRAFT: ['schedule', 'cancel'],
  SCHEDULED: ['draft', 'cancel'],
  OPEN: ['close'],
  CLOSED: [],
  CANCELLED: [],
};

/**
 * Elections: search by status and text, create and edit drafts with their authorities, and move them through
 * their life cycle (schedule, back to draft, cancel, close early). Opening happens by itself at 07:00.
 */
export default function ElectionsPage({ confirm = (question) => window.confirm(question) }) {
  const { session } = useAuth();
  const isAdministrator = session.roles.includes('ADMINISTRATOR');
  const [filters, setFilters] = useState({ status: '', query: '' });
  const [draftFilters, setDraftFilters] = useState({ status: '', query: '' });
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [editing, setEditing] = useState(null);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);

  const load = useCallback(async () => {
    try {
      setError(null);
      setResult(await searchElections(session.accessToken, filters, page, PAGE_SIZE));
    } catch (err) {
      setError(err);
    }
  }, [session.accessToken, filters, page]);

  useEffect(() => {
    load();
  }, [load]);

  async function handleSave(values) {
    setNotice(null);
    const saved = editing === 'new'
      ? await createElection(session.accessToken, values)
      : await updateElection(session.accessToken, editing.id, values);
    setNotice(editing === 'new' ? text.created(saved) : text.saved(saved));
    setEditing(null);
    await load();
  }

  async function handleAction(election, action) {
    const question = text.confirm[action];
    if (question && !confirm(question)) {
      return;
    }
    setNotice(null);
    try {
      setError(null);
      const updated = await changeElectionStatus(session.accessToken, election.id, action);
      setNotice(text.statusChanged(updated, messages.electionStatus[updated.status]));
      await load();
    } catch (err) {
      setError(err);
    }
  }

  function handleSearch(event) {
    event.preventDefault();
    setPage(0);
    setFilters(draftFilters);
  }

  return (
    <>
      {isAdministrator && !editing && (
        <div className="actions">
          <button type="button" onClick={() => setEditing('new')}>{text.newElection}</button>
        </div>
      )}
      {editing && (
        <ElectionForm token={session.accessToken} election={editing === 'new' ? null : editing}
                      onSubmit={handleSave} onCancel={() => setEditing(null)} />
      )}
      {notice && <p className="notice" role="status">{notice}</p>}
      <section className="card">
        <h2>{text.title}</h2>
        <form className="search" onSubmit={handleSearch}>
          <label className="field">
            {text.statusFilter}
            <select value={draftFilters.status}
                    onChange={(e) => setDraftFilters({ ...draftFilters, status: e.target.value })}>
              <option value="">{text.allStatuses}</option>
              {Object.entries(messages.electionStatus).map(([value, label]) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
          </label>
          <label className="field grow">
            {text.queryFilter}
            <input value={draftFilters.query}
                   onChange={(e) => setDraftFilters({ ...draftFilters, query: e.target.value })} />
          </label>
          <button type="submit">{text.search}</button>
        </form>
        <ErrorMessage error={error} />
        {!result && !error && <p className="muted">{text.loading}</p>}
        {result && result.items.length === 0 && <p className="muted">{text.empty}</p>}
        {result && result.items.length > 0 && (
          <>
            <table>
              <thead>
                <tr>
                  {Object.values(text.columns).map((column) => <th key={column}>{column}</th>)}
                </tr>
              </thead>
              <tbody>
                {result.items.map((election) => (
                  <tr key={election.id}>
                    <td>{election.code}</td>
                    <td>{election.name}</td>
                    <td>{election.votingDate}</td>
                    <td>
                      {messages.electionScope[election.scope]}
                      {election.facultyCode ? ` (${election.facultyCode})` : ''}
                    </td>
                    <td>{election.positions.map((position) => position.name).join(', ')}</td>
                    <td>
                      <span className={`badge badge-${election.status.toLowerCase()}`}>
                        {messages.electionStatus[election.status]}
                      </span>
                    </td>
                    <td>
                      {isAdministrator && election.editable && (
                        <button type="button" className="link-inline" onClick={() => setEditing(election)}>
                          {text.actions.edit}
                        </button>
                      )}
                      {isAdministrator && ACTIONS[election.status].map((action) => (
                        <button key={action} type="button" className="link-inline"
                                onClick={() => handleAction(election, action)}>
                          {text.actions[action]}
                        </button>
                      ))}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <Pagination page={result.page} totalPages={result.totalPages} totalItems={result.totalItems}
                        onChange={setPage} noun={text.noun} />
          </>
        )}
      </section>
    </>
  );
}
