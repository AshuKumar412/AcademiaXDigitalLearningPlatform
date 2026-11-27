import { useState } from 'react';
import { useNavigate, Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import toast from 'react-hot-toast';
import { GraduationCap, Lock, User, Mail, ArrowRight, ShieldCheck, BookOpen, CreditCard } from 'lucide-react';

export default function LoginPage() {
  const { isAuthenticated, role, login, register } = useAuth();
  const navigate = useNavigate();

  const [mode, setMode] = useState('login'); // 'login' | 'register'
  const [form, setForm] = useState({ username: '', email: '', password: '' });
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  if (isAuthenticated) {
    const dest = role === 'ADMIN' ? '/admin' : role === 'INSTRUCTOR' ? '/instructor' : '/dashboard';
    return <Navigate to={dest} replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!form.username.trim() || !form.password) {
      setError('Username and password are required.');
      return;
    }

    if (mode === 'register') {
      if (form.username.trim().length < 3) {
        setError('Username must be at least 3 characters.');
        return;
      }
      if (form.password.length < 6) {
        setError('Password must be at least 6 characters.');
        return;
      }
      if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
        setError('Please enter a valid email address.');
        return;
      }
    }

    setSubmitting(true);
    try {
      if (mode === 'login') {
        const loggedUser = await login({
          username: form.username.trim(),
          password: form.password,
        });
        toast.success(`Welcome back, ${loggedUser.username}`);
        const dest =
          loggedUser.role === 'ADMIN'
            ? '/admin'
            : loggedUser.role === 'INSTRUCTOR'
            ? '/instructor'
            : '/dashboard';
        navigate(dest, { replace: true });
      } else {
        const res = await register({
          username: form.username.trim(),
          email: form.email.trim() || undefined,
          password: form.password,
          role: 'STUDENT',
        });
        toast.success(res.message || 'Account created! Please sign in.');
        setMode('login');
        setForm((prev) => ({ ...prev, password: '' }));
      }
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        err.response?.data?.error ||
        (err.code === 'ECONNABORTED' ? 'Request timed out. Is the API Gateway running?' : 'Authentication failed.');
      setError(msg);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col lg:flex-row">
      {/* Left Hero Panel */}
      <div className="lg:w-1/2 bg-slate-900 text-white p-8 sm:p-12 lg:p-16 flex flex-col justify-between relative overflow-hidden">
        <div className="relative z-10">
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-xl bg-indigo-600 flex items-center justify-center shadow-lg shadow-indigo-950/50">
              <GraduationCap className="w-6 h-6 text-white" />
            </div>
            <div>
              <span className="text-xl font-bold tracking-tight">AcademiaX</span>
              <p className="text-xs text-slate-400">Higher Education Enrollment & Tuition</p>
            </div>
          </div>

          <div className="mt-14 lg:mt-24 max-w-lg">
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-indigo-500/15 border border-indigo-400/25 text-indigo-300 text-xs font-semibold mb-5">
              <ShieldCheck className="w-3.5 h-3.5" />
              Microservices University Platform
            </span>
            <h1 className="text-3xl sm:text-4xl lg:text-5xl font-bold tracking-tight leading-tight">
              Streamlined Course Registration & Tuition Processing
            </h1>
            <p className="mt-4 text-slate-300 text-base leading-relaxed">
              Manage academic enrollments, real-time seat reservations, and tuition payments in one unified portal for students, instructors, and administrators.
            </p>
          </div>
        </div>

        <div className="relative z-10 mt-12 grid grid-cols-1 sm:grid-cols-2 gap-4 max-w-lg">
          <div className="p-4 rounded-2xl bg-slate-800/70 border border-slate-700/60">
            <BookOpen className="w-5 h-5 text-indigo-400 mb-2" />
            <p className="text-sm font-semibold">Real-Time Seat Allocation</p>
            <p className="text-xs text-slate-400 mt-1">
              Atomic capacity checks and Saga-coordinated enrollment tracking.
            </p>
          </div>
          <div className="p-4 rounded-2xl bg-slate-800/70 border border-slate-700/60">
            <CreditCard className="w-5 h-5 text-indigo-400 mb-2" />
            <p className="text-sm font-semibold">Verified Tuition Ledger</p>
            <p className="text-xs text-slate-400 mt-1">
              Idempotent payment processing with full audit trails and receipts.
            </p>
          </div>
        </div>
      </div>

      {/* Right Auth Form Panel */}
      <div className="lg:w-1/2 flex items-center justify-center p-6 sm:p-12">
        <div className="w-full max-w-md bg-white rounded-3xl border border-slate-200/80 shadow-xl shadow-slate-200/50 p-8 sm:p-10">
          <div className="flex rounded-xl bg-slate-100 p-1 mb-8">
            <button
              type="button"
              onClick={() => {
                setMode('login');
                setError('');
              }}
              className={`flex-1 py-2 text-sm font-semibold rounded-lg transition-all ${
                mode === 'login'
                  ? 'bg-white text-slate-900 shadow-xs'
                  : 'text-slate-500 hover:text-slate-800'
              }`}
            >
              Sign In
            </button>
            <button
              type="button"
              onClick={() => {
                setMode('register');
                setError('');
              }}
              className={`flex-1 py-2 text-sm font-semibold rounded-lg transition-all ${
                mode === 'register'
                  ? 'bg-white text-slate-900 shadow-xs'
                  : 'text-slate-500 hover:text-slate-800'
              }`}
            >
              Student Register
            </button>
          </div>

          <h2 className="text-2xl font-bold text-slate-900">
            {mode === 'login' ? 'Welcome back' : 'Create student account'}
          </h2>
          <p className="text-sm text-slate-500 mt-1">
            {mode === 'login'
              ? 'Sign in with your AcademiaX credentials.'
              : 'Public registration creates a Student account.'}
          </p>

          {error && (
            <div className="mt-5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-6 space-y-4">
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                {mode === 'login' ? 'Username or Email' : 'Username'}
              </label>
              <div className="relative">
                <User className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  value={form.username}
                  onChange={(e) => setForm({ ...form, username: e.target.value })}
                  placeholder={mode === 'login' ? 'Enter username or email' : 'e.g. john.doe'}
                  className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-500"
                  required
                />
              </div>
            </div>

            {mode === 'register' && (
              <div>
                <label className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                  University Email (optional)
                </label>
                <div className="relative">
                  <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="email"
                    value={form.email}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                    placeholder="student@university.edu"
                    className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-500"
                  />
                </div>
              </div>
            )}

            <div>
              <label className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                Password
              </label>
              <div className="relative">
                <Lock className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type="password"
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  placeholder="••••••••"
                  className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-500"
                  required
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full mt-2 py-3 px-4 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-60 text-white font-semibold text-sm flex items-center justify-center gap-2 shadow-md shadow-indigo-600/20 transition-all"
            >
              {submitting
                ? 'Please wait...'
                : mode === 'login'
                ? 'Sign In to Portal'
                : 'Register Student Account'}
              {!submitting && <ArrowRight className="w-4 h-4" />}
            </button>
          </form>

          <p className="mt-6 text-center text-xs text-slate-400">
            Protected by JWT Authentication via AcademiaX API Gateway
          </p>
        </div>
      </div>
    </div>
  );
}
