import { useState, useEffect, useRef } from 'react';
import { useNavigate, Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { authAPI } from '../services/api';
import AcademiaXLogo from '../components/AcademiaXLogo';
import toast from 'react-hot-toast';
import {
  Lock,
  User,
  Mail,
  ArrowRight,
  ShieldCheck,
  BookOpen,
  CreditCard,
  Building2,
  Hash,
  RefreshCw,
  ArrowLeft,
} from 'lucide-react';

export default function LoginPage({ initialMode = 'login' }) {
  const { isAuthenticated, role, login } = useAuth();
  const navigate = useNavigate();

  // 'login' | 'register-student' | 'register-instructor' | 'verify-otp'
  const [mode, setMode] = useState(initialMode);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    setMode(initialMode);
    setError('');
  }, [initialMode]);

  // Login form (no prefilled data)
  const [loginForm, setLoginForm] = useState({ username: '', password: '' });

  // Registration form
  const [regForm, setRegForm] = useState({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
    academicId: '',
    department: '',
  });

  // OTP Verification state
  const [pendingEmail, setPendingEmail] = useState('');
  const [maskedEmail, setMaskedEmail] = useState('');
  const [pendingRole, setPendingRole] = useState('STUDENT');
  const [otpDigits, setOtpDigits] = useState(['', '', '', '', '', '']);
  const [expirySeconds, setExpirySeconds] = useState(300);
  const [cooldownSeconds, setCooldownSeconds] = useState(60);
  const otpRefs = useRef([]);

  useEffect(() => {
    if (mode !== 'verify-otp') return;
    const timer = setInterval(() => {
      setExpirySeconds((s) => (s > 0 ? s - 1 : 0));
      setCooldownSeconds((c) => (c > 0 ? c - 1 : 0));
    }, 1000);
    return () => clearInterval(timer);
  }, [mode]);

  if (isAuthenticated) {
    const dest = role === 'ADMIN' ? '/admin' : role === 'INSTRUCTOR' ? '/instructor' : '/dashboard';
    return <Navigate to={dest} replace />;
  }

  const handleLogin = async (e) => {
    e.preventDefault();
    setError('');
    if (!loginForm.username.trim() || !loginForm.password) {
      setError('Username/email and password are required.');
      return;
    }
    setSubmitting(true);
    try {
      const loggedUser = await login({
        username: loginForm.username.trim(),
        password: loginForm.password,
      });
      toast.success(`Welcome back, ${loggedUser.username}`);
      const dest =
        loggedUser.role === 'ADMIN'
          ? '/admin'
          : loggedUser.role === 'INSTRUCTOR'
          ? '/instructor'
          : '/dashboard';
      navigate(dest, { replace: true });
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

  const handleRegister = async (e) => {
    e.preventDefault();
    setError('');
    if (regForm.fullName.trim().length < 2) {
      setError('Full name is required (minimum 2 characters).');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(regForm.email.trim())) {
      setError('Please enter a valid university or personal email address.');
      return;
    }
    if (regForm.password.length < 6) {
      setError('Password must be at least 6 characters.');
      return;
    }
    if (regForm.password !== regForm.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    const isInstructor = mode === 'register-instructor';
    try {
      const payload = {
        fullName: regForm.fullName.trim(),
        email: regForm.email.trim().toLowerCase(),
        password: regForm.password,
        confirmPassword: regForm.confirmPassword,
        department: regForm.department.trim() || undefined,
        ...(isInstructor
          ? { instructorId: regForm.academicId.trim() || undefined }
          : { studentId: regForm.academicId.trim() || undefined }),
      };

      const res = isInstructor
        ? await authAPI.registerInstructor(payload)
        : await authAPI.registerStudent(payload);

      setPendingEmail(regForm.email.trim().toLowerCase());
      setMaskedEmail(res.data.maskedEmail || regForm.email.trim());
      setPendingRole(res.data.role || (isInstructor ? 'INSTRUCTOR' : 'STUDENT'));
      setExpirySeconds(res.data.expiresInSeconds || 300);
      setCooldownSeconds(res.data.resendCooldownSeconds || 60);
      setOtpDigits(['', '', '', '', '', '']);
      setMode('verify-otp');
      toast.success(res.data.message || 'Verification code sent to your email.');
    } catch (err) {
      setError(
        err.response?.data?.message ||
          err.response?.data?.error ||
          'Registration failed. Please check your details.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleOtpChange = (index, val) => {
    const clean = val.replace(/\D/g, '');
    if (!clean) {
      const next = [...otpDigits];
      next[index] = '';
      setOtpDigits(next);
      return;
    }
    // Handle paste of full 6-digit code
    if (clean.length > 1) {
      const chars = clean.slice(0, 6).split('');
      const next = ['', '', '', '', '', ''];
      chars.forEach((c, i) => (next[i] = c));
      setOtpDigits(next);
      const focusIdx = Math.min(chars.length, 5);
      otpRefs.current[focusIdx]?.focus();
      return;
    }
    const next = [...otpDigits];
    next[index] = clean;
    setOtpDigits(next);
    if (index < 5) {
      otpRefs.current[index + 1]?.focus();
    }
  };

  const handleOtpKeyDown = (index, e) => {
    if (e.key === 'Backspace' && !otpDigits[index] && index > 0) {
      otpRefs.current[index - 1]?.focus();
    }
    if (e.key === 'ArrowLeft' && index > 0) {
      otpRefs.current[index - 1]?.focus();
    }
    if (e.key === 'ArrowRight' && index < 5) {
      otpRefs.current[index + 1]?.focus();
    }
  };

  const handleVerifyOtp = async (e) => {
    e.preventDefault();
    setError('');
    const code = otpDigits.join('');
    if (code.length !== 6) {
      setError('Please enter the complete 6-digit verification code.');
      return;
    }
    if (expirySeconds === 0) {
      setError('Verification code has expired. Please request a new OTP.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await authAPI.verifyOtp({ email: pendingEmail, otp: code });
      toast.success(res.data.message || 'Email verified successfully!');
      setMode('login');
      setLoginForm({ username: pendingEmail, password: '' });
      setRegForm({
        fullName: '',
        email: '',
        password: '',
        confirmPassword: '',
        academicId: '',
        department: '',
      });
    } catch (err) {
      setError(err.response?.data?.message || 'Verification failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleResendOtp = async () => {
    if (cooldownSeconds > 0 || submitting) return;
    setError('');
    setSubmitting(true);
    try {
      const res = await authAPI.resendOtp({ email: pendingEmail });
      setExpirySeconds(res.data.expiresInSeconds || 300);
      setCooldownSeconds(res.data.resendCooldownSeconds || 60);
      setOtpDigits(['', '', '', '', '', '']);
      toast.success(res.data.message || 'New verification code sent.');
    } catch (err) {
      setError(err.response?.data?.message || 'Could not resend OTP.');
    } finally {
      setSubmitting(false);
    }
  };

  const formatTime = (secs) => {
    const m = Math.floor(secs / 60);
    const s = secs % 60;
    return `${m}:${s < 10 ? '0' : ''}${s}`;
  };

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col lg:flex-row">
      {/* Left Hero Panel */}
      <div className="lg:w-1/2 bg-slate-900 text-white p-8 sm:p-12 lg:p-16 flex flex-col justify-between">
        <div>
          <AcademiaXLogo showTagline lightText size="lg" />

          <div className="mt-14 lg:mt-24 max-w-lg">
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-indigo-500/15 border border-indigo-400/25 text-indigo-300 text-xs font-semibold mb-5">
              <ShieldCheck className="w-3.5 h-3.5" />
              Higher Education SaaS Platform
            </span>
            <h1 className="text-3xl sm:text-4xl lg:text-5xl font-bold tracking-tight leading-tight">
              Your Future. Your Courses. Your Success.
            </h1>
            <p className="mt-4 text-slate-300 text-base leading-relaxed">
              Verified academic enrollment, real-time seat allocation, email-verified onboarding, and downloadable tuition fee receipts in one unified portal.
            </p>
          </div>
        </div>

        <div className="mt-12 grid grid-cols-1 sm:grid-cols-2 gap-4 max-w-lg">
          <div className="p-4 rounded-2xl bg-slate-800/70 border border-slate-700/60">
            <BookOpen className="w-5 h-5 text-indigo-400 mb-2" />
            <p className="text-sm font-semibold">Smart Course Discovery</p>
            <p className="text-xs text-slate-400 mt-1">
              Real-time seat availability, instructor filtering, and category search.
            </p>
          </div>
          <div className="p-4 rounded-2xl bg-slate-800/70 border border-slate-700/60">
            <CreditCard className="w-5 h-5 text-indigo-400 mb-2" />
            <p className="text-sm font-semibold">Verified PDF Fee Receipts</p>
            <p className="text-xs text-slate-400 mt-1">
              Official tuition receipts generated securely for settled payments.
            </p>
          </div>
        </div>
      </div>

      {/* Right Auth Form Panel */}
      <div className="lg:w-1/2 flex items-center justify-center p-6 sm:p-12">
        <div className="w-full max-w-md bg-white rounded-3xl border border-slate-200/80 shadow-xl shadow-slate-200/50 p-8 sm:p-10">
          {mode !== 'verify-otp' && (
            <div className="grid grid-cols-3 rounded-xl bg-slate-100 p-1 mb-7 gap-1">
              <button
                type="button"
                onClick={() => {
                  setMode('login');
                  setError('');
                }}
                className={`py-2 text-xs font-semibold rounded-lg transition-all ${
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
                  setMode('register-student');
                  setError('');
                }}
                className={`py-2 text-xs font-semibold rounded-lg transition-all ${
                  mode === 'register-student'
                    ? 'bg-white text-slate-900 shadow-xs'
                    : 'text-slate-500 hover:text-slate-800'
                }`}
              >
                Student Sign Up
              </button>
              <button
                type="button"
                onClick={() => {
                  setMode('register-instructor');
                  setError('');
                }}
                className={`py-2 text-xs font-semibold rounded-lg transition-all ${
                  mode === 'register-instructor'
                    ? 'bg-white text-slate-900 shadow-xs'
                    : 'text-slate-500 hover:text-slate-800'
                }`}
              >
                Instructor Sign Up
              </button>
            </div>
          )}

          {error && (
            <div className="mb-5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">
              {error}
            </div>
          )}

          {/* LOGIN FORM */}
          {mode === 'login' && (
            <>
              <h2 className="text-2xl font-bold text-slate-900">Sign in to AcademiaX</h2>
              <p className="text-sm text-slate-500 mt-1">
                Enter your verified credentials to continue.
              </p>
              <form onSubmit={handleLogin} className="mt-6 space-y-4">
                <div>
                  <label className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                    Username or Email
                  </label>
                  <div className="relative">
                    <User className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="text"
                      value={loginForm.username}
                      onChange={(e) => setLoginForm({ ...loginForm, username: e.target.value })}
                      placeholder="Enter your username or email"
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-500"
                      required
                    />
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                    Password
                  </label>
                  <div className="relative">
                    <Lock className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="password"
                      value={loginForm.password}
                      onChange={(e) => setLoginForm({ ...loginForm, password: e.target.value })}
                      placeholder="Enter your password"
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-500"
                      required
                    />
                  </div>
                </div>
                <button
                  type="submit"
                  disabled={submitting}
                  className="w-full mt-2 py-3 px-4 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-60 text-white font-semibold text-sm flex items-center justify-center gap-2 shadow-md shadow-indigo-600/20 transition-all"
                >
                  {submitting ? 'Signing in...' : 'Sign In to Portal'}
                  {!submitting && <ArrowRight className="w-4 h-4" />}
                </button>
              </form>
            </>
          )}

          {/* STUDENT / INSTRUCTOR REGISTRATION FORM */}
          {(mode === 'register-student' || mode === 'register-instructor') && (
            <>
              <h2 className="text-2xl font-bold text-slate-900">
                {mode === 'register-instructor'
                  ? 'Instructor Registration'
                  : 'Student Registration'}
              </h2>
              <p className="text-sm text-slate-500 mt-1">
                {mode === 'register-instructor'
                  ? 'Verify your email via OTP. Instructor access requires administrator approval.'
                  : 'We will send a 6-digit verification code to your email.'}
              </p>

              <form onSubmit={handleRegister} className="mt-5 space-y-3.5">
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                    Full Name
                  </label>
                  <div className="relative">
                    <User className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="text"
                      value={regForm.fullName}
                      onChange={(e) => setRegForm({ ...regForm, fullName: e.target.value })}
                      placeholder="Enter your full name"
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm"
                      required
                    />
                  </div>
                </div>

                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                    Email Address
                  </label>
                  <div className="relative">
                    <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="email"
                      value={regForm.email}
                      onChange={(e) => setRegForm({ ...regForm, email: e.target.value })}
                      placeholder="name@university.edu"
                      className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm"
                      required
                    />
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                      {mode === 'register-instructor' ? 'Instructor ID' : 'Student ID'}
                    </label>
                    <div className="relative">
                      <Hash className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                      <input
                        type="text"
                        value={regForm.academicId}
                        onChange={(e) => setRegForm({ ...regForm, academicId: e.target.value })}
                        placeholder="Optional"
                        className="w-full pl-9 pr-3 py-2.5 rounded-xl border border-slate-200 text-sm"
                      />
                    </div>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                      Department
                    </label>
                    <div className="relative">
                      <Building2 className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                      <input
                        type="text"
                        value={regForm.department}
                        onChange={(e) => setRegForm({ ...regForm, department: e.target.value })}
                        placeholder="e.g. CSE"
                        className="w-full pl-9 pr-3 py-2.5 rounded-xl border border-slate-200 text-sm"
                      />
                    </div>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                      Password
                    </label>
                    <input
                      type="password"
                      value={regForm.password}
                      onChange={(e) => setRegForm({ ...regForm, password: e.target.value })}
                      placeholder="Min 6 chars"
                      className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                      required
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                      Confirm
                    </label>
                    <input
                      type="password"
                      value={regForm.confirmPassword}
                      onChange={(e) =>
                        setRegForm({ ...regForm, confirmPassword: e.target.value })
                      }
                      placeholder="Re-enter"
                      className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                      required
                    />
                  </div>
                </div>

                <button
                  type="submit"
                  disabled={submitting}
                  className="w-full mt-2 py-3 px-4 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-60 text-white font-semibold text-sm flex items-center justify-center gap-2 transition-all"
                >
                  {submitting ? 'Sending Verification OTP...' : 'Send Verification OTP'}
                  {!submitting && <ArrowRight className="w-4 h-4" />}
                </button>
              </form>
            </>
          )}

          {/* EMAIL OTP VERIFICATION SCREEN */}
          {mode === 'verify-otp' && (
            <div>
              <div className="mb-4">
                <AcademiaXLogo size="sm" />
              </div>
              <h2 className="text-2xl font-bold text-slate-900">Verify Your Email</h2>
              <p className="text-sm text-slate-500 mt-1">
                Enter the 6-digit code sent to{' '}
                <strong className="text-slate-800">{maskedEmail}</strong>
              </p>

              <form onSubmit={handleVerifyOtp} className="mt-6 space-y-5">
                <div className="flex items-center justify-between gap-2">
                  {otpDigits.map((digit, idx) => (
                    <input
                      key={idx}
                      ref={(el) => (otpRefs.current[idx] = el)}
                      type="text"
                      inputMode="numeric"
                      maxLength={6}
                      value={digit}
                      onChange={(e) => handleOtpChange(idx, e.target.value)}
                      onKeyDown={(e) => handleOtpKeyDown(idx, e)}
                      aria-label={`OTP digit ${idx + 1}`}
                      className="w-12 h-14 text-center text-xl font-bold font-mono rounded-xl border border-slate-300 focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-600 text-slate-900"
                    />
                  ))}
                </div>

                <div className="flex items-center justify-between text-xs">
                  <span className={expirySeconds === 0 ? 'text-rose-600 font-semibold' : 'text-slate-500'}>
                    {expirySeconds === 0
                      ? 'Code expired — please request a new OTP'
                      : `Expires in ${formatTime(expirySeconds)}`}
                  </span>
                  <button
                    type="button"
                    onClick={handleResendOtp}
                    disabled={cooldownSeconds > 0 || submitting}
                    className="inline-flex items-center gap-1 font-semibold text-indigo-600 disabled:text-slate-400 hover:text-indigo-700"
                  >
                    <RefreshCw className="w-3.5 h-3.5" />
                    {cooldownSeconds > 0 ? `Resend in ${cooldownSeconds}s` : 'Resend OTP'}
                  </button>
                </div>

                <button
                  type="submit"
                  disabled={submitting || expirySeconds === 0}
                  className="w-full py-3 px-4 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white font-semibold text-sm transition-all"
                >
                  {submitting ? 'Verifying...' : 'Verify OTP'}
                </button>

                <button
                  type="button"
                  onClick={() => {
                    setMode(pendingRole === 'INSTRUCTOR' ? 'register-instructor' : 'register-student');
                    setError('');
                  }}
                  className="w-full inline-flex items-center justify-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800"
                >
                  <ArrowLeft className="w-3.5 h-3.5" />
                  Change email address
                </button>
              </form>
            </div>
          )}

          <p className="mt-6 text-center text-xs text-slate-400">
            Protected by JWT Authentication via AcademiaX API Gateway
          </p>
        </div>
      </div>
    </div>
  );
}
