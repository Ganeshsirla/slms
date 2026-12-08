import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';

export default function NotFound() {
  const { user } = useAuth();
  return (
    <div className="flex min-h-screen flex-col items-center justify-center px-6 text-center">
      <p className="font-display text-7xl font-semibold text-brand-200">404</p>
      <h1 className="mt-2 text-2xl font-semibold text-ink-900">That shelf is empty</h1>
      <p className="mt-2 max-w-md text-sm text-ink-500">
        The page you asked for does not exist — it may have moved, or the link has a typo.
      </p>
      <div className="mt-6 flex gap-3">
        <Link to="/" className="btn-primary">
          Browse catalogue
        </Link>
        {user && (
          <Link to={user.role === 'STUDENT' ? '/me' : '/staff'} className="btn-secondary">
            Go to dashboard
          </Link>
        )}
      </div>
    </div>
  );
}
