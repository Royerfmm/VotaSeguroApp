import { useCallback, useEffect, useState } from 'react';
import {
  addCandidate, createCandidateList, deleteCandidateList, getBallot, listCandidateLists, removeCandidate,
} from '../api/candidateApi.js';
import { searchElections } from '../api/electionApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import { messages } from '../i18n/messages.js';

const text = messages.candidates;
const EMPTY_LIST = { name: '', acronym: '', ballotNumber: '', color: '#1F4E79' };

/**
 * Lists and candidates of one election. Each list has at most one candidate per authority. Only an administrator
 * changes them, and only while the election is a draft; afterwards the page is read only.
 */
export default function CandidatesPage({ confirm = (question) => window.confirm(question) }) {
  const { session } = useAuth();
  const isAdministrator = session.roles.includes('ADMINISTRATOR');
  const [elections, setElections] = useState(null);
  const [electionId, setElectionId] = useState('');
  const [lists, setLists] = useState(null);
  const [newList, setNewList] = useState(null);
  const [nationalIds, setNationalIds] = useState({});
  const [ballot, setBallot] = useState(null);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);

  useEffect(() => {
    searchElections(session.accessToken, {}, 0, 100)
      .then((page) => setElections(page.items.filter((election) => election.status !== 'CANCELLED')))
      .catch(setError);
  }, [session.accessToken]);

  const election = elections?.find((item) => item.id === electionId) ?? null;
  const canEdit = isAdministrator && election?.status === 'DRAFT';

  const loadLists = useCallback(async () => {
    if (!electionId) {
      setLists(null);
      return;
    }
    try {
      setError(null);
      setLists(await listCandidateLists(session.accessToken, electionId));
    } catch (err) {
      setError(err);
    }
  }, [session.accessToken, electionId]);

  useEffect(() => {
    loadLists();
  }, [loadLists]);

  async function run(action, success) {
    setNotice(null);
    try {
      setError(null);
      const result = await action();
      if (success) setNotice(success(result));
      setBallot(null);
      await loadLists();
      return true;
    } catch (err) {
      setError(err);
      return false;
    }
  }

  function chooseElection(id) {
    setElectionId(id);
    setNewList(null);
    setBallot(null);
    setNotice(null);
    setNationalIds({});
  }

  async function handleCreateList(event) {
    event.preventDefault();
    const body = { ...newList, electionId, ballotNumber: Number(newList.ballotNumber) };
    if (await run(() => createCandidateList(session.accessToken, body), text.listCreated)) {
      setNewList(null);
    }
  }

  async function handleDeleteList(list) {
    if (confirm(text.confirmDeleteList(list))) {
      await run(() => deleteCandidateList(session.accessToken, list.id));
    }
  }

  async function handleAdd(event, list, position) {
    event.preventDefault();
    const key = `${list.id}:${position.id}`;
    const body = { nationalId: (nationalIds[key] ?? '').trim(), positionId: position.id };
    if (await run(() => addCandidate(session.accessToken, list.id, body), text.candidateAdded)) {
      setNationalIds({ ...nationalIds, [key]: '' });
    }
  }

  async function toggleBallot() {
    if (ballot) {
      setBallot(null);
      return;
    }
    try {
      setError(null);
      setBallot(await getBallot(session.accessToken, electionId));
    } catch (err) {
      setError(err);
    }
  }

  return (
    <>
      <section className="card">
        <h2>{text.title}</h2>
        <label className="field">
          {text.election}
          <select value={electionId} onChange={(e) => chooseElection(e.target.value)}>
            <option value="">{text.chooseElection}</option>
            {(elections ?? []).map((item) => (
              <option key={item.id} value={item.id}>
                {item.name} ({item.code}) - {messages.electionStatus[item.status]}
              </option>
            ))}
          </select>
        </label>
        {elections && elections.length === 0 && <p className="muted">{text.noElections}</p>}
        {election && !canEdit && <p className="muted">{text.readOnly}</p>}
        {notice && <p className="notice" role="status">{notice}</p>}
        <ErrorMessage error={error} />
        {election && (
          <div className="actions">
            {canEdit && !newList && (
              <button type="button" onClick={() => setNewList(EMPTY_LIST)}>{text.newList}</button>
            )}
            <button type="button" className="secondary" onClick={toggleBallot}>
              {ballot ? text.hideBallot : text.ballot}
            </button>
          </div>
        )}
      </section>

      {newList && (
        <form className="card" onSubmit={handleCreateList} aria-label={text.newList}>
          <h3>{text.newList}</h3>
          <div className="search">
            <label className="field grow">
              {text.listName}
              <input value={newList.name} onChange={(e) => setNewList({ ...newList, name: e.target.value })} />
            </label>
            <label className="field">
              {text.acronym}
              <input value={newList.acronym}
                     onChange={(e) => setNewList({ ...newList, acronym: e.target.value })} />
            </label>
            <label className="field">
              {text.ballotNumber}
              <input type="number" min="1" max="99" value={newList.ballotNumber}
                     onChange={(e) => setNewList({ ...newList, ballotNumber: e.target.value })} />
            </label>
            <label className="field">
              {text.color}
              <input type="color" value={newList.color}
                     onChange={(e) => setNewList({ ...newList, color: e.target.value })} />
            </label>
          </div>
          <div className="actions">
            <button type="submit">{text.saveList}</button>
            <button type="button" className="secondary" onClick={() => setNewList(null)}>
              {text.cancel}
            </button>
          </div>
        </form>
      )}

      {ballot && <BallotPreview ballot={ballot} />}

      {election && lists && lists.length === 0 && <p className="muted">{text.empty}</p>}
      {election && lists && lists.map((list) => (
        <section key={list.id} className="card">
          <h3>
            <span className="swatch" style={{ background: list.color }} aria-hidden="true" />
            {text.listNumber(list)}: {list.name}{list.acronym ? ` (${list.acronym})` : ''}
          </h3>
          <table>
            <thead>
              <tr>
                <th>{messages.elections.columns.positions}</th>
                <th>{text.candidate}</th>
                {canEdit && <th>{messages.elections.columns.actions}</th>}
              </tr>
            </thead>
            <tbody>
              {election.positions.map((position) => {
                const candidate = list.candidates.find((item) => item.positionId === position.id);
                const key = `${list.id}:${position.id}`;
                return (
                  <tr key={position.id}>
                    <td>{position.name}</td>
                    <td>
                      {candidate ? `${candidate.fullName} (${candidate.nationalId})`
                        : <span className="muted">{text.noCandidate}</span>}
                    </td>
                    {canEdit && (
                      <td>
                        {candidate ? (
                          <button type="button" className="link-inline"
                                  onClick={() => run(() => removeCandidate(session.accessToken, candidate.id))}>
                            {text.removeCandidate}
                          </button>
                        ) : (
                          <form className="inline-form" onSubmit={(e) => handleAdd(e, list, position)}>
                            <input aria-label={`${text.nationalId}: ${position.name}`} inputMode="numeric"
                                   maxLength={10} value={nationalIds[key] ?? ''}
                                   onChange={(e) => setNationalIds({ ...nationalIds, [key]: e.target.value })} />
                            <button type="submit">{text.addCandidate}</button>
                          </form>
                        )}
                      </td>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
          {canEdit && (
            <div className="actions">
              <button type="button" className="secondary" onClick={() => handleDeleteList(list)}>
                {text.deleteList}
              </button>
            </div>
          )}
        </section>
      ))}
    </>
  );
}

/** Read-only ballot as voters will see it: one block per authority, one option per list, plus a blank vote. */
function BallotPreview({ ballot }) {
  return (
    <section className="card" aria-label={text.ballot}>
      <h3>{text.ballot}: {ballot.electionName}</h3>
      {ballot.sections.map((section) => (
        <fieldset key={section.positionId} className="ballot-section">
          <legend>{section.positionName}</legend>
          <ul>
            {section.options.map((option) => (
              <li key={option.candidateId}>
                <span className="swatch" style={{ background: option.color }} aria-hidden="true" />
                {option.ballotNumber}. {option.fullName} - {option.listName}
              </li>
            ))}
            <li>{text.blankVote}</li>
          </ul>
        </fieldset>
      ))}
    </section>
  );
}
