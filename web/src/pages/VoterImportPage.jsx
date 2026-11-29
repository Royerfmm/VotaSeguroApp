import { useEffect, useState } from 'react';
import { downloadTemplate, getImport, importVoters, retryPendingAccounts } from '../api/voterApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import { describeCode, messages } from '../i18n/messages.js';

const text = messages.imports;
const POLL_MS = 3000;

/**
 * Bulk import: download the template, validate the file without saving (dry run), import it and follow the
 * creation of the login accounts, which runs in the background.
 */
export default function VoterImportPage() {
  const { session } = useAuth();
  const token = session.accessToken;
  const [file, setFile] = useState(null);
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [working, setWorking] = useState(false);

  const pending = result && !result.dryRun ? result.accounts.pending : 0;

  useEffect(() => {
    if (!pending) {
      return undefined;
    }
    const timer = setTimeout(() => {
      getImport(token, result.id).then(setResult).catch(setError);
    }, POLL_MS);
    return () => clearTimeout(timer);
  }, [pending, result, token]);

  async function send(dryRun) {
    setError(null);
    setNotice(null);
    if (!file) {
      setError({ userMessage: text.chooseFile });
      return;
    }
    setWorking(true);
    try {
      setResult(await importVoters(token, file, dryRun));
    } catch (err) {
      setError(err);
    } finally {
      setWorking(false);
    }
  }

  async function saveTemplate(format) {
    try {
      const { blob, fileName } = await downloadTemplate(token, format);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = fileName;
      link.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err);
    }
  }

  async function retry() {
    try {
      const { queued } = await retryPendingAccounts(token);
      setNotice(text.retryQueued(queued));
      if (result?.id) {
        setResult(await getImport(token, result.id));
      }
    } catch (err) {
      setError(err);
    }
  }

  return (
    <>
      <section className="card">
        <h2>{text.title}</h2>
        <p className="muted">{text.help}</p>
        <div className="actions">
          <span>{text.template}:</span>
          <button type="button" className="secondary" onClick={() => saveTemplate('xlsx')}>{text.templateXlsx}</button>
          <button type="button" className="secondary" onClick={() => saveTemplate('csv')}>{text.templateCsv}</button>
        </div>
        <div className="field">
          <label htmlFor="importFile">{text.file}</label>
          <input id="importFile" type="file" accept=".xlsx,.csv,.txt"
                 onChange={(event) => { setFile(event.target.files?.[0] ?? null); setResult(null); }} />
        </div>
        <div className="actions">
          <button type="button" className="secondary" disabled={working} onClick={() => send(true)}>
            {working ? text.working : text.validate}
          </button>
          <button type="button" disabled={working} onClick={() => send(false)}>
            {working ? text.working : text.import}
          </button>
        </div>
        <ErrorMessage error={error} />
        {notice && <p className="notice" role="status">{notice}</p>}
      </section>
      {result && (
        <section className="card" aria-label={text.resultTitle(result.dryRun)}>
          <h2>{text.resultTitle(result.dryRun)}</h2>
          <p>{text.totals(result)}</p>
          {result.dryRun && <p className="muted">{text.dryRunHint}</p>}
          {!result.dryRun && (
            <div className="actions">
              <span>{text.accounts(result.accounts)}</span>
              <button type="button" className="secondary"
                      onClick={() => getImport(token, result.id).then(setResult).catch(setError)}>
                {text.refresh}
              </button>
              {result.accounts.failed > 0 && (
                <button type="button" onClick={retry}>{text.retryAccounts}</button>
              )}
            </div>
          )}
          {result.errors.length > 0 && (
            <>
              <h3>{text.errorsTitle}</h3>
              <table>
                <thead>
                  <tr>
                    <th scope="col">{text.columns.line}</th>
                    <th scope="col">{text.columns.field}</th>
                    <th scope="col">{text.columns.code}</th>
                  </tr>
                </thead>
                <tbody>
                  {result.errors.map((issue, index) => (
                    <tr key={`${issue.line}-${issue.field}-${index}`}>
                      <td>{issue.line}</td>
                      <td>{messages.importColumns[issue.field] ?? issue.field}</td>
                      <td>{describeCode(issue.code)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          )}
        </section>
      )}
    </>
  );
}
