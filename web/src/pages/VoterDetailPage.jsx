import { useCallback, useEffect, useState } from 'react';
import { changeRoles, endSessions, getAccount, resendWelcome } from '../api/authApi.js';
import { getParish, listFaculties } from '../api/catalogApi.js';
import {
  changeVoterStatus, getVoter, listPollingPlaces, retryAccount, updateVoter,
} from '../api/voterApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import AccountStatusBadge from '../components/AccountStatusBadge.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import VoterForm from '../components/VoterForm.jsx';
import { messages } from '../i18n/messages.js';

const text = messages.detail;

/**
 * One voter: data, residence, status and the login account. Administrators can edit the voter, activate or
 * deactivate it, create a missing account, switch the polling officer role, close sessions and resend the
 * welcome e-mail with a new temporary password.
 */
export default function VoterDetailPage({ nationalId, onBack }) {
  const { session } = useAuth();
  const token = session.accessToken;
  const isAdministrator = session.roles.includes('ADMINISTRATOR');
  const [voter, setVoter] = useState(null);
  const [location, setLocation] = useState(null);
  const [facultyName, setFacultyName] = useState(null);
  const [account, setAccount] = useState(null);
  const [officer, setOfficer] = useState(false);
  const [editing, setEditing] = useState(false);
  const [pollingPlaces, setPollingPlaces] = useState([]);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [busy, setBusy] = useState(false);

  const loadAccount = useCallback(async (current) => {
    if (!isAdministrator || current.accountStatus !== 'CREATED') {
      setAccount(null);
      return;
    }
    const found = await getAccount(token, current.nationalId);
    setAccount(found);
    setOfficer(found.roles.includes('POLLING_OFFICER'));
  }, [isAdministrator, token]);

  const showVoter = useCallback(async (current) => {
    setVoter(current);
    setLocation(current.residence?.parishCode
      ? await getParish(token, current.residence.parishCode).catch(() => null) : null);
    const faculties = current.facultyCode ? await listFaculties(token).catch(() => []) : [];
    setFacultyName(faculties.find((faculty) => faculty.code === current.facultyCode)?.name ?? current.facultyCode);
    await loadAccount(current);
  }, [token, loadAccount]);

  useEffect(() => {
    getVoter(token, nationalId).then(showVoter).catch(setError);
  }, [token, nationalId, showVoter]);

  useEffect(() => {
    if (editing) {
      listPollingPlaces(token).then(setPollingPlaces).catch(setError);
    }
  }, [editing, token]);

  async function run(action, successMessage) {
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      await action();
      if (successMessage) {
        setNotice(typeof successMessage === 'function' ? successMessage() : successMessage);
      }
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  async function handleSave(changes) {
    const updated = await updateVoter(token, nationalId, changes);
    setEditing(false);
    setNotice(text.saved);
    await showVoter(updated);
  }

  if (!voter) {
    return (
      <section className="card">
        <button type="button" className="secondary" onClick={onBack}>{text.back}</button>
        {error ? <ErrorMessage error={error} /> : <p className="muted">{text.loading}</p>}
      </section>
    );
  }

  if (editing) {
    return (
      <VoterForm token={token} pollingPlaces={pollingPlaces} voter={voter} onSubmit={handleSave}
                 onCancel={() => setEditing(false)} />
    );
  }

  return (
    <>
      <div className="actions">
        <button type="button" className="secondary" onClick={onBack}>{text.back}</button>
      </div>
      {notice && <p className="notice" role="status">{notice}</p>}
      <ErrorMessage error={error} />
      <section className="card">
        <h2>{voter.firstName} {voter.lastName}</h2>
        <dl className="details">
          <dt>{messages.fields.nationalId}</dt><dd>{voter.nationalId}</dd>
          <dt>{messages.fields.birthDate}</dt><dd>{voter.birthDate}</dd>
          <dt>{messages.fields.email}</dt><dd>{voter.email ?? '-'}</dd>
          <dt>{messages.fields.phone}</dt><dd>{voter.phone ?? '-'}</dd>
          <dt>{text.location}</dt>
          <dd>{location ? `${location.name}, ${location.canton.name}, ${location.province.name}` : '-'}</dd>
          <dt>{text.address}</dt><dd>{voter.address ?? '-'}</dd>
          <dt>{text.reference}</dt><dd>{voter.residence?.reference ?? '-'}</dd>
          <dt>{text.faculty}</dt><dd>{facultyName ?? '-'}</dd>
          <dt>{text.pollingPlace}</dt>
          <dd>{voter.pollingPlace
            ? `${voter.pollingPlace.name} (${text.table} ${voter.tableNumber})`
            : messages.voters.toAssign}</dd>
          <dt>{text.status}</dt><dd>{voter.active ? text.active : text.inactive}</dd>
        </dl>
        {isAdministrator && (
          <div className="actions">
            <button type="button" onClick={() => setEditing(true)} disabled={busy}>{text.edit}</button>
            <button type="button" className="secondary" disabled={busy}
                    onClick={() => run(async () => showVoter(await changeVoterStatus(token, nationalId,
                      !voter.active)), voter.active ? text.deactivated : text.activated)}>
              {voter.active ? text.deactivate : text.activate}
            </button>
          </div>
        )}
      </section>
      <section className="card">
        <h2>{text.account} <AccountStatusBadge status={voter.accountStatus} /></h2>
        <p className="muted">{text.accountHelp}</p>
        {isAdministrator && voter.accountStatus !== 'CREATED' && (
          <button type="button" disabled={busy} onClick={() => run(async () => {
            const updated = await retryAccount(token, nationalId);
            await showVoter(updated);
            if (updated.accountStatus !== 'CREATED') {
              throw Object.assign(new Error('account'), { userMessage: text.accountFailed });
            }
          }, text.accountCreated)}>
            {text.createAccount}
          </button>
        )}
        {account && (
          <>
            {account.mustChangePassword && <p>{text.mustChangePassword}</p>}
            <h3>{text.roles}</h3>
            <p className="muted">{text.rolesHelp}</p>
            <div className="checks">
              <label><input type="checkbox" checked disabled /> {messages.roles.VOTER}</label>
              <label>
                <input type="checkbox" checked={officer} onChange={(event) => setOfficer(event.target.checked)} />
                {' '}{messages.roles.POLLING_OFFICER}
              </label>
            </div>
            <button type="button" disabled={busy || officer === account.roles.includes('POLLING_OFFICER')}
                    onClick={() => run(async () => {
                      setAccount(await changeRoles(token, nationalId,
                        officer ? ['VOTER', 'POLLING_OFFICER'] : ['VOTER']));
                    }, text.rolesSaved)}>
              {text.saveRoles}
            </button>
            <h3>{text.sessions}</h3>
            {account.openSessions.length === 0 ? <p className="muted">{text.noSessions}</p> : (
              <ul>
                {account.openSessions.map((open) => (
                  <li key={open.id}>
                    {messages.clientType[open.clientType] ?? open.clientType}
                    {open.deviceLabel ? ` (${open.deviceLabel})` : ''}: {new Date(open.lastSeenAt).toLocaleString('es-EC')}
                  </li>
                ))}
              </ul>
            )}
            <button type="button" className="secondary" disabled={busy || account.openSessions.length === 0}
                    onClick={() => run(async () => {
                      await endSessions(token, nationalId);
                      setAccount(await getAccount(token, nationalId));
                    }, text.sessionsEnded)}>
              {text.endSessions}
            </button>
            <h3>{text.welcome}</h3>
            <p>{messages.welcomeStatus[account.welcomeStatus] ?? account.welcomeStatus}</p>
            <button type="button" className="secondary" disabled={busy}
                    onClick={() => run(async () => setAccount(await resendWelcome(token, nationalId)),
                      text.welcomeResent)}>
              {text.resendWelcome}
            </button>
          </>
        )}
      </section>
    </>
  );
}
