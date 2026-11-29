import { useCallback, useEffect, useState } from 'react';
import { listFaculties } from '../api/catalogApi.js';
import ErrorMessage from './ErrorMessage.jsx';
import ResidenceFields, { TextField } from './ResidenceFields.jsx';
import { messages } from '../i18n/messages.js';
import { isValidNationalId } from '../utils/nationalId.js';

const { fields } = messages;
const text = messages.voterForm;

const EMPTY_RESIDENCE = { parishCode: '', mainStreet: '', secondaryStreet: '', houseNumber: '', reference: '' };

function initialForm(voter) {
  if (!voter) {
    return {
      nationalId: '', firstName: '', lastName: '', birthDate: '', email: '', phone: '', facultyCode: '',
      pollingPlaceCode: '', tableNumber: '', residence: EMPTY_RESIDENCE,
    };
  }
  const residence = voter.residence ?? {};
  return {
    nationalId: voter.nationalId,
    firstName: voter.firstName,
    lastName: voter.lastName,
    birthDate: voter.birthDate,
    email: voter.email ?? '',
    phone: voter.phone ?? '',
    facultyCode: voter.facultyCode ?? '',
    pollingPlaceCode: voter.pollingPlace?.code ?? '',
    tableNumber: voter.tableNumber ?? '',
    residence: {
      parishCode: residence.parishCode ?? '',
      mainStreet: residence.mainStreet ?? '',
      secondaryStreet: residence.secondaryStreet ?? '',
      houseNumber: residence.houseNumber ?? '',
      reference: residence.reference ?? '',
    },
  };
}

const blankToNull = (value) => (typeof value === 'string' && value.trim() === '' ? null : value);

/**
 * Form to register a voter or, with {@code voter}, to edit one (the national id cannot change). Validates the
 * national id locally; the service checks every other rule and the catalog codes.
 */
export default function VoterForm({ token, pollingPlaces, voter, onSubmit, onCancel }) {
  const editing = Boolean(voter);
  const [form, setForm] = useState(() => initialForm(voter));
  const [faculties, setFaculties] = useState([]);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const handleCatalogError = useCallback(() => setError({ userMessage: text.catalogUnavailable }), []);

  useEffect(() => {
    listFaculties(token).then(setFaculties).catch(handleCatalogError);
  }, [token, handleCatalogError]);

  function update(field) {
    return (event) => setForm((current) => ({ ...current, [field]: event.target.value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError(null);
    if (!editing && !isValidNationalId(form.nationalId)) {
      setError({ userMessage: text.invalidNationalId });
      return;
    }
    if (Boolean(form.pollingPlaceCode) !== Boolean(String(form.tableNumber))) {
      setError({ userMessage: text.tableWithoutPlace });
      return;
    }
    setSubmitting(true);
    try {
      await onSubmit({
        nationalId: editing ? undefined : form.nationalId,
        firstName: form.firstName,
        lastName: form.lastName,
        birthDate: form.birthDate,
        email: form.email,
        phone: blankToNull(form.phone),
        facultyCode: blankToNull(form.facultyCode),
        pollingPlaceCode: blankToNull(form.pollingPlaceCode),
        tableNumber: form.tableNumber === '' ? null : Number(form.tableNumber),
        residence: {
          parishCode: form.residence.parishCode,
          mainStreet: form.residence.mainStreet,
          secondaryStreet: blankToNull(form.residence.secondaryStreet),
          houseNumber: blankToNull(form.residence.houseNumber),
          reference: blankToNull(form.residence.reference),
        },
      });
      if (!editing) {
        setForm(initialForm(null));
      }
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form className="card voter-form" onSubmit={handleSubmit} aria-label={text.formLabel}>
      <h2>{editing ? text.titleEdit : text.titleNew}</h2>
      <fieldset className="grid">
        <legend>{text.personal}</legend>
        <TextField id="nationalId" label={fields.nationalId} value={form.nationalId} onChange={update('nationalId')}
                   required inputMode="numeric" maxLength={10} disabled={editing} />
        <TextField id="firstName" label={fields.firstName} value={form.firstName} onChange={update('firstName')}
                   required maxLength={100} />
        <TextField id="lastName" label={fields.lastName} value={form.lastName} onChange={update('lastName')}
                   required maxLength={100} />
        <TextField id="birthDate" label={fields.birthDate} type="date" value={form.birthDate}
                   onChange={update('birthDate')} required />
        <TextField id="email" label={fields.email} type="email" value={form.email} onChange={update('email')}
                   required maxLength={150} />
        <TextField id="phone" label={fields.phone} value={form.phone} onChange={update('phone')} inputMode="tel"
                   maxLength={20} />
      </fieldset>
      <ResidenceFields token={token} value={form.residence} onCatalogError={handleCatalogError}
                       onChange={(residence) => setForm((current) => ({ ...current, residence }))} />
      <fieldset className="grid">
        <legend>{text.university}</legend>
        <div className="field">
          <label htmlFor="facultyCode">{fields.facultyCode}</label>
          <select id="facultyCode" value={form.facultyCode} onChange={update('facultyCode')}>
            <option value="">{text.selectFaculty}</option>
            {faculties.map((faculty) => (
              <option key={faculty.code} value={faculty.code}>{faculty.name}</option>
            ))}
          </select>
        </div>
      </fieldset>
      <fieldset className="grid">
        <legend>{text.assignment}</legend>
        <div className="field">
          <label htmlFor="pollingPlaceCode">{fields.pollingPlaceCode}</label>
          <select id="pollingPlaceCode" value={form.pollingPlaceCode} onChange={update('pollingPlaceCode')}>
            <option value="">{text.selectPollingPlace}</option>
            {pollingPlaces.map((place) => (
              <option key={place.code} value={place.code}>
                {place.code} - {place.name} ({place.canton})
              </option>
            ))}
          </select>
        </div>
        <TextField id="tableNumber" label={fields.tableNumber} type="number" min="1" value={form.tableNumber}
                   onChange={update('tableNumber')} />
        <p className="muted help">{text.assignmentHelp}</p>
      </fieldset>
      <ErrorMessage error={error} />
      <div className="actions">
        <button type="submit" disabled={submitting}>
          {submitting ? text.submitting : (editing ? text.submitEdit : text.submitNew)}
        </button>
        {onCancel && (
          <button type="button" className="secondary" onClick={onCancel}>{text.cancel}</button>
        )}
      </div>
    </form>
  );
}
