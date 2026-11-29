import { ApiError } from '../api/httpClient.js';
import { describeCode, describeError, fieldLabel, messages } from '../i18n/messages.js';

/**
 * Shows an error in Spanish. For API errors it lists the invalid fields (with their own problem when the
 * service sends one) and the transaction id, which support staff can use to find the request in the logs.
 */
export default function ErrorMessage({ error }) {
  if (!error) {
    return null;
  }
  const isApiError = error instanceof ApiError;
  const issues = isApiError ? error.issues : [];
  const plainFields = isApiError && issues.length === 0 ? error.fields : [];
  return (
    <div className="error" role="alert">
      <p>{describeError(error)}</p>
      {issues.length > 1 && (
        <ul>
          {issues.map((issue) => (
            <li key={`${issue.field}-${issue.code}`}>{fieldLabel(issue.field)}: {describeCode(issue.code)}</li>
          ))}
        </ul>
      )}
      {plainFields.length > 0 && (
        <>
          <p>{messages.errors.invalidFields}</p>
          <ul>
            {plainFields.map((field) => (
              <li key={field}>{fieldLabel(field)}</li>
            ))}
          </ul>
        </>
      )}
      {isApiError && error.missingColumns.length > 0 && (
        <p>{messages.errors.missingColumns} {error.missingColumns.join(', ')}</p>
      )}
      {isApiError && error.transactionId && (
        <p className="muted">
          {messages.errors.transactionId}: {error.transactionId}
        </p>
      )}
    </div>
  );
}
