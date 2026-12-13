import { useState } from 'react';
import { useAuth } from './auth/AuthContext.jsx';
import { messages } from './i18n/messages.js';
import CandidatesPage from './pages/CandidatesPage.jsx';
import ElectionsPage from './pages/ElectionsPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import VoterDetailPage from './pages/VoterDetailPage.jsx';
import VoterImportPage from './pages/VoterImportPage.jsx';
import VotersPage from './pages/VotersPage.jsx';

/**
 * Signed-in shell: top bar with the sections and the current page. Only administrators see the bulk import
 * and can change elections, lists and candidates.
 */
export default function App() {
  const { session, logout } = useAuth();
  const [section, setSection] = useState('voters');
  const [openVoter, setOpenVoter] = useState(null);

  if (!session) {
    return <LoginPage />;
  }
  const isAdministrator = session.roles.includes('ADMINISTRATOR');
  const text = messages.topbar;

  function go(target) {
    setOpenVoter(null);
    setSection(target);
  }

  let page;
  if (openVoter) {
    page = <VoterDetailPage nationalId={openVoter} onBack={() => setOpenVoter(null)} />;
  } else if (section === 'imports' && isAdministrator) {
    page = <VoterImportPage />;
  } else if (section === 'elections') {
    page = <ElectionsPage />;
  } else if (section === 'candidates') {
    page = <CandidatesPage />;
  } else {
    page = <VotersPage onOpen={setOpenVoter} />;
  }

  return (
    <div className="layout">
      <header className="topbar">
        <strong>{messages.appTitle}</strong>
        <nav aria-label={text.navLabel} className="sections">
          <button type="button" className={section === 'voters' ? 'tab active' : 'tab'} onClick={() => go('voters')}>
            {text.voters}
          </button>
          <button type="button" className={section === 'elections' ? 'tab active' : 'tab'}
                  onClick={() => go('elections')}>
            {text.elections}
          </button>
          <button type="button" className={section === 'candidates' ? 'tab active' : 'tab'}
                  onClick={() => go('candidates')}>
            {text.candidates}
          </button>
          {isAdministrator && (
            <button type="button" className={section === 'imports' ? 'tab active' : 'tab'}
                    onClick={() => go('imports')}>
              {text.imports}
            </button>
          )}
        </nav>
        <span>
          {session.username} ({session.roles.map((role) => messages.roles[role] ?? role).join(', ')})
          <button type="button" className="link" onClick={logout}>
            {text.signOut}
          </button>
        </span>
      </header>
      <main>{page}</main>
    </div>
  );
}
