import { useEffect, useState } from 'react';
import { listFaculties } from '../api/catalogApi.js';
import { messages } from '../i18n/messages.js';
import ErrorMessage from './ErrorMessage.jsx';

const text = messages.elections.form;

function emptyElection() {
  return { code: '', name: '', description: '', scope: 'UNIVERSITY', facultyCode: '', votingDate: '',
    positions: [{ id: null, name: '' }] };
}

/**
 * Creates or edits an election: its data, the voting day (the hours are fixed) and the authorities to elect in
 * ballot order. The code cannot change after creation.
 */
export default function ElectionForm({ token, election, onSubmit, onCancel }) {
  const editing = Boolean(election);
  const [values, setValues] = useState(() => (editing ? {
    code: election.code, name: election.name, description: election.description ?? '', scope: election.scope,
    facultyCode: election.facultyCode ?? '', votingDate: election.votingDate,
    positions: election.positions.map((position) => ({ id: position.id, name: position.name })),
  } : emptyElection()));
  const [faculties, setFaculties] = useState([]);
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    listFaculties(token).then(setFaculties).catch(setError);
  }, [token]);

  function set(field, value) {
    setValues((current) => ({ ...current, [field]: value }));
  }

  function setPosition(index, name) {
    set('positions', values.positions.map((position, i) => (i === index ? { ...position, name } : position)));
  }

  function moveUp(index) {
    const positions = [...values.positions];
    [positions[index - 1], positions[index]] = [positions[index], positions[index - 1]];
    set('positions', positions);
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await onSubmit({
        code: values.code.trim(),
        name: values.name,
        description: values.description,
        scope: values.scope,
        facultyCode: values.scope === 'FACULTY' ? values.facultyCode : null,
        votingDate: values.votingDate,
        positions: values.positions.filter((position) => position.name.trim()),
        version: editing ? election.version : undefined,
      });
    } catch (err) {
      setError(err);
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="card" onSubmit={handleSubmit}>
      <h2>{editing ? text.titleEdit : text.titleNew}</h2>
      <p className="help">{messages.elections.votingHours}</p>
      <div className="grid">
        <label className="field">
          {text.code}
          <input value={values.code} onChange={(e) => set('code', e.target.value)} disabled={editing} required />
        </label>
        <label className="field">
          {text.name}
          <input value={values.name} onChange={(e) => set('name', e.target.value)} required />
        </label>
        <label className="field">
          {text.votingDate}
          <input type="date" value={values.votingDate} onChange={(e) => set('votingDate', e.target.value)}
                 required />
        </label>
        <label className="field">
          {text.scope}
          <select value={values.scope} onChange={(e) => set('scope', e.target.value)}>
            {Object.entries(messages.electionScope).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
        </label>
        {values.scope === 'FACULTY' && (
          <label className="field">
            {text.faculty}
            <select value={values.facultyCode} onChange={(e) => set('facultyCode', e.target.value)} required>
              <option value="">{text.chooseFaculty}</option>
              {faculties.map((faculty) => (
                <option key={faculty.code} value={faculty.code}>{faculty.name}</option>
              ))}
            </select>
          </label>
        )}
      </div>
      <label className="field">
        {text.description}
        <input value={values.description} onChange={(e) => set('description', e.target.value)} />
      </label>
      <fieldset>
        <legend>{text.positions}</legend>
        {values.positions.map((position, index) => (
          <div className="actions" key={index}>
            <label className="field grow">
              {text.positionName(index + 1)}
              <input value={position.name} onChange={(e) => setPosition(index, e.target.value)}
                     required={index === 0} />
            </label>
            {index > 0 && (
              <button type="button" className="secondary" onClick={() => moveUp(index)}>{text.moveUp}</button>
            )}
            {values.positions.length > 1 && (
              <button type="button" className="secondary"
                      onClick={() => set('positions', values.positions.filter((_, i) => i !== index))}>
                {text.removePosition}
              </button>
            )}
          </div>
        ))}
        {values.positions.length < 10 && (
          <button type="button" className="secondary"
                  onClick={() => set('positions', [...values.positions, { id: null, name: '' }])}>
            {text.addPosition}
          </button>
        )}
      </fieldset>
      <ErrorMessage error={error} />
      <div className="actions">
        <button type="submit" disabled={saving}>{saving ? text.saving : text.save}</button>
        <button type="button" className="secondary" onClick={onCancel}>{text.cancel}</button>
      </div>
    </form>
  );
}
