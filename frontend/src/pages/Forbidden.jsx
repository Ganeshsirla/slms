import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';

export default function Forbidden() {
  const { user } = useAuth();
  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center px-6 text-center">
      <p className="font-display text-6xl font-semibold text-amber-200">403</p>
      <h1 className="mt-2 text-2xl font-semibold text-ink-900">This area needs a different role</h1>
      <p className="mt-2 max-w-md text-sm text-ink-500">
        Authorisation is enforced by the server on every endpoint, not only by this screen. Sign in with a librarian or
        administrator account to use the staff console.
      </p>
      <div className="mt-6 flex gap-3">
        <Link to={user?.role === 'STUDENT' ? '/me' : '/'} className="btn-primary">
          Back to safety
        </Link>
        <Link to="/login" className="btn-secondary">
          Sign in as someone else
        </Link>
      </div>
    </div>
  );
}
