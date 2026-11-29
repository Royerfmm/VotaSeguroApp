import AccountStatusBadge from './AccountStatusBadge.jsx';
import { messages } from '../i18n/messages.js';

/**
 * Voter list. Each row opens the voter detail.
 */
export default function VoterTable({ voters, onOpen }) {
  const { columns } = messages.voters;
  if (voters.length === 0) {
    return <p className="muted">{messages.voters.empty}</p>;
  }
  return (
    <table>
      <thead>
        <tr>
          <th scope="col">{columns.nationalId}</th>
          <th scope="col">{columns.lastName}</th>
          <th scope="col">{columns.firstName}</th>
          <th scope="col">{columns.faculty}</th>
          <th scope="col">{columns.pollingPlace}</th>
          <th scope="col">{columns.account}</th>
        </tr>
      </thead>
      <tbody>
        {voters.map((voter) => (
          <tr key={voter.id}>
            <td>
              <button type="button" className="link-inline" onClick={() => onOpen(voter.nationalId)}>
                {voter.nationalId}
              </button>
              {!voter.active && <span className="badge badge-failed">{messages.voters.inactive}</span>}
            </td>
            <td>{voter.lastName}</td>
            <td>{voter.firstName}</td>
            <td>{voter.facultyCode ?? '-'}</td>
            <td>
              {voter.pollingPlace
                ? `${voter.pollingPlace.name}, ${messages.voters.columns.tableNumber.toLowerCase()} ${voter.tableNumber}`
                : <span className="muted">{messages.voters.toAssign}</span>}
            </td>
            <td><AccountStatusBadge status={voter.accountStatus} /></td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
