import { Link, Route, Routes } from 'react-router-dom';
import { MappingPage } from './pages/MappingPage';
import { PrivacyPage } from './pages/PrivacyPage';
import { ResultsPage } from './pages/ResultsPage';
import { UploadPage } from './pages/UploadPage';

export default function App() {
  return (
    <div className="min-h-screen flex flex-col">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-4">
          <Link to="/" className="text-xl font-bold tracking-tight text-slate-900">
            Settlr
          </Link>
          <nav aria-label="Primary navigation" className="flex items-center gap-6 text-sm">
            <Link to="/" className="font-medium text-slate-600 hover:text-slate-900">
              Reconcile
            </Link>
            <Link to="/privacy" className="font-medium text-slate-600 hover:text-slate-900">
              Privacy
            </Link>
          </nav>
        </div>
      </header>

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8">
        <Routes>
          <Route path="/" element={<UploadPage />} />
          <Route path="/mapping" element={<MappingPage />} />
          <Route path="/results/:sessionId" element={<ResultsPage />} />
          <Route path="/privacy" element={<PrivacyPage />} />
        </Routes>
      </main>
    </div>
  );
}
