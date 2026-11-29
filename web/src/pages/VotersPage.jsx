import { useCallback, useEffect, useState } from 'react';
import { listPollingPlaces, registerVoter, searchVoters } from '../api/voterApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Pagination from '../components/Pagination.jsx';
import VoterForm from '../components/VoterForm.jsx';
import VoterSearchBar, { EMPTY_FILTERS } from '../components/VoterSearchBar.jsx';
import VoterTable from '../components/VoterTable.jsx';
import { messages } from '../i18n/messages.js';

const PAGE_SIZE = 20;

export default function VotersPage({ onOpen }) {
  const { session } = useAuth();
  const isAdministrator = session.roles.includes('ADMINISTRATOR');
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [pollingPlaces, setPollingPlaces] = useState([]);
  const [showForm, setShowForm] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);

  const load = useCallback(async () => {
    try {
      setError(null);
      setResult(await searchVoters(session.accessToken, filters, page, PAGE_SIZE));
    } catch (err) {
      setError(err);
    }
  }, [session.accessToken, filters, page]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    if (isAdministrator && showForm) {
      listPollingPlaces(session.accessToken).then(setPollingPlaces).catch(setError);
    }
  }, [isAdministrator, showForm, session.accessToken]);

  function handleSearch(newFilters) {
    setPage(0);
    setFilters(newFilters);
  }

  async function handleRegister(voter) {
    setNotice(null);
    const created = await registerVoter(session.accessToken, voter);
    setNotice(created.accountStatus === 'CREATED'
      ? messages.voters.registered(created)
      : messages.voters.registeredAccountFailed(created));
    await load();
  }

  return (
    <>
      {isAdministrator && (
        <div className="actions">
          <button type="button" onClick={() => setShowForm((value) => !value)}>
            {showForm ? messages.voters.hideForm : messages.voters.newVoter}
          </button>
        </div>
      )}
      {isAdministrator && showForm && (
        <VoterForm token={session.accessToken} pollingPlaces={pollingPlaces} onSubmit={handleRegister} />
      )}
      {notice && <p className="notice" role="status">{notice}</p>}
      <section className="card">
        <h2>{messages.voters.title}</h2>
        <VoterSearchBar token={session.accessToken} onSearch={handleSearch} />
        <ErrorMessage error={error} />
        {result ? (
          <>
            <VoterTable voters={result.items} onOpen={onOpen} />
            <Pagination page={result.page} totalPages={result.totalPages} totalItems={result.totalItems}
                        onChange={setPage} />
          </>
        ) : (
          !error && <p className="muted">{messages.voters.loading}</p>
        )}
      </section>
    </>
  );
}
