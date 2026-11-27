import { useNavigate } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatusBadge } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { User, Mail, Phone, Building2, Shield, LogOut, Hash } from 'lucide-react';

export default function ProfilePage() {
  const { user, profile, role, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <Layout title="My Profile" subtitle="Authenticated account details and academic identity">
      <div className="max-w-3xl bg-white rounded-3xl border border-slate-200/80 shadow-xs overflow-hidden">
        <div className="bg-slate-900 px-8 py-8 text-white flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="w-16 h-16 rounded-2xl bg-indigo-600 flex items-center justify-center text-2xl font-bold shadow-lg">
              {(profile?.name || user?.username || 'U').charAt(0).toUpperCase()}
            </div>
            <div>
              <h2 className="text-xl font-bold">{profile?.name || user?.username}</h2>
              <p className="text-sm text-slate-300">@{user?.username}</p>
            </div>
          </div>
          <StatusBadge status={role} />
        </div>

        <div className="p-8 grid grid-cols-1 sm:grid-cols-2 gap-6 text-sm">
          <div className="flex items-start gap-3">
            <User className="w-4 h-4 text-indigo-600 mt-1" />
            <div>
              <p className="text-xs font-semibold uppercase text-slate-400">Username</p>
              <p className="font-semibold text-slate-900 mt-0.5">{user?.username || '—'}</p>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Shield className="w-4 h-4 text-indigo-600 mt-1" />
            <div>
              <p className="text-xs font-semibold uppercase text-slate-400">System Role</p>
              <p className="font-semibold text-slate-900 mt-0.5">{role || '—'}</p>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Mail className="w-4 h-4 text-indigo-600 mt-1" />
            <div>
              <p className="text-xs font-semibold uppercase text-slate-400">Email</p>
              <p className="font-semibold text-slate-900 mt-0.5">{profile?.email || 'Not linked'}</p>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Phone className="w-4 h-4 text-indigo-600 mt-1" />
            <div>
              <p className="text-xs font-semibold uppercase text-slate-400">Phone</p>
              <p className="font-semibold text-slate-900 mt-0.5">{profile?.phone || '—'}</p>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Building2 className="w-4 h-4 text-indigo-600 mt-1" />
            <div>
              <p className="text-xs font-semibold uppercase text-slate-400">Department</p>
              <p className="font-semibold text-slate-900 mt-0.5">{profile?.department || '—'}</p>
            </div>
          </div>

          <div className="flex items-start gap-3">
            <Hash className="w-4 h-4 text-indigo-600 mt-1" />
            <div>
              <p className="text-xs font-semibold uppercase text-slate-400">
                {role === 'INSTRUCTOR' ? 'Instructor ID' : 'Student / User ID'}
              </p>
              <p className="font-mono font-semibold text-slate-900 mt-0.5">
                {profile?.studentId || profile?.instructorId || profile?.userId || '—'}
              </p>
            </div>
          </div>
        </div>

        <div className="px-8 py-5 bg-slate-50 border-t border-slate-100 flex justify-end">
          <button
            onClick={handleLogout}
            className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-sm font-semibold transition-colors"
          >
            <LogOut className="w-4 h-4" />
            Sign Out
          </button>
        </div>
      </div>
    </Layout>
  );
}
