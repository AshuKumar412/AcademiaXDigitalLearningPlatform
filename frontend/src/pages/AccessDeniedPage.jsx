import { Link, useNavigate } from 'react-router-dom';
import { ShieldAlert, ArrowLeft, LogOut } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import AcademiaXLogo from '../components/AcademiaXLogo';

export default function AccessDeniedPage({ requiredRoles }) {
  const { user, role, logout } = useAuth();
  const navigate = useNavigate();

  const homePath =
    role === 'ADMIN'
      ? '/admin'
      : role === 'INSTRUCTOR'
      ? '/instructor'
      : '/dashboard';

  const handleSignOut = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col items-center justify-center p-6">
      <div className="mb-8">
        <AcademiaXLogo size="md" />
      </div>

      <div className="w-full max-w-md bg-white rounded-3xl border border-slate-200/80 shadow-xl shadow-slate-200/50 p-8 text-center">
        <div className="w-16 h-16 rounded-2xl bg-rose-50 border border-rose-200 text-rose-600 flex items-center justify-center mx-auto mb-5">
          <ShieldAlert className="w-8 h-8" />
        </div>

        <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-bold bg-rose-100 text-rose-700 mb-3">
          403 • Access Denied
        </span>

        <h1 className="text-2xl font-bold text-slate-900">
          Unauthorized Route Access
        </h1>

        <p className="text-sm text-slate-600 mt-2 leading-relaxed">
          Signed in as <strong className="text-slate-900">{user?.username || 'User'}</strong>{' '}
          (<span className="font-semibold">{role || 'UNKNOWN'}</span>). You do not have permission to view this page
          {requiredRoles?.length ? ` (requires ${requiredRoles.join(' or ')})` : ''}.
        </p>

        <div className="mt-7 flex flex-col sm:flex-row gap-3">
          <Link
            to={homePath}
            className="flex-1 inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold transition-colors"
          >
            <ArrowLeft className="w-4 h-4" />
            Go to My Dashboard
          </Link>
          <button
            type="button"
            onClick={handleSignOut}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl border border-slate-200 text-slate-700 hover:bg-slate-50 text-sm font-semibold transition-colors"
          >
            <LogOut className="w-4 h-4" />
            Sign Out
          </button>
        </div>
      </div>
    </div>
  );
}
