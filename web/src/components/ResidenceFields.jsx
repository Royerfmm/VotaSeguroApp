import { useEffect, useState } from 'react';
import { getParish, listCantons, listParishes, listProvinces } from '../api/catalogApi.js';
import { messages } from '../i18n/messages.js';

const text = messages.voterForm;
const { fields } = messages;

/**
 * Province, canton and parish selectors (INEC catalog of the voting district service) plus the street fields.
 * Choosing a province loads its cantons, and a canton its parishes. When editing, the province and canton are
 * found from the saved parish code.
 */
export default function ResidenceFields({ token, value, onChange, onCatalogError }) {
  const [provinces, setProvinces] = useState([]);
  const [cantons, setCantons] = useState([]);
  const [parishes, setParishes] = useState([]);
  const [provinceCode, setProvinceCode] = useState('');
  const [cantonCode, setCantonCode] = useState('');

  useEffect(() => {
    listProvinces(token).then(setProvinces).catch(onCatalogError);
  }, [token, onCatalogError]);

  useEffect(() => {
    if (!value.parishCode || cantonCode) {
      return;
    }
    getParish(token, value.parishCode).then((parish) => {
      setProvinceCode(parish.province.code);
      setCantonCode(parish.canton.code);
    }).catch(onCatalogError);
  }, [token, value.parishCode, cantonCode, onCatalogError]);

  useEffect(() => {
    if (!provinceCode) {
      setCantons([]);
      return;
    }
    listCantons(token, provinceCode).then(setCantons).catch(onCatalogError);
  }, [token, provinceCode, onCatalogError]);

  useEffect(() => {
    if (!cantonCode) {
      setParishes([]);
      return;
    }
    listParishes(token, cantonCode).then(setParishes).catch(onCatalogError);
  }, [token, cantonCode, onCatalogError]);

  function set(field) {
    return (event) => onChange({ ...value, [field]: event.target.value });
  }

  function chooseProvince(event) {
    setProvinceCode(event.target.value);
    setCantonCode('');
    onChange({ ...value, parishCode: '' });
  }

  function chooseCanton(event) {
    setCantonCode(event.target.value);
    onChange({ ...value, parishCode: '' });
  }

  return (
    <fieldset className="grid">
      <legend>{text.residence}</legend>
      <div className="field">
        <label htmlFor="province">{fields.province}</label>
        <select id="province" value={provinceCode} onChange={chooseProvince} required>
          <option value="">{text.selectProvince}</option>
          {provinces.map((province) => (
            <option key={province.code} value={province.code}>{province.name}</option>
          ))}
        </select>
      </div>
      <div className="field">
        <label htmlFor="canton">{fields.canton}</label>
        <select id="canton" value={cantonCode} onChange={chooseCanton} required disabled={!provinceCode}>
          <option value="">{text.selectCanton}</option>
          {cantons.map((canton) => (
            <option key={canton.code} value={canton.code}>{canton.name}</option>
          ))}
        </select>
      </div>
      <div className="field">
        <label htmlFor="parishCode">{fields.parishCode}</label>
        <select id="parishCode" value={value.parishCode} onChange={set('parishCode')} required
                disabled={!cantonCode}>
          <option value="">{text.selectParish}</option>
          {parishes.map((parish) => (
            <option key={parish.code} value={parish.code}>
              {parish.name} ({parish.type === 'URBAN' ? text.urban : text.rural})
            </option>
          ))}
        </select>
      </div>
      <TextField id="mainStreet" label={fields.mainStreet} value={value.mainStreet} onChange={set('mainStreet')}
                 required maxLength={150} />
      <TextField id="secondaryStreet" label={fields.secondaryStreet} value={value.secondaryStreet}
                 onChange={set('secondaryStreet')} maxLength={150} />
      <TextField id="houseNumber" label={fields.houseNumber} value={value.houseNumber} onChange={set('houseNumber')}
                 maxLength={20} />
      <TextField id="reference" label={fields.reference} value={value.reference} onChange={set('reference')}
                 maxLength={255} />
    </fieldset>
  );
}

export function TextField({ id, label, ...inputProps }) {
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <input id={id} {...inputProps} />
    </div>
  );
}
