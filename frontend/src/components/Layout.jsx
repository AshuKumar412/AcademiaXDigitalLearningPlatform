import { useState } from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import {
  GraduationCap,
  LayoutDashboard,
  BookOpen,
  ClipboardList,
  CreditCard,
  Users,
  UserCircle,
  LogOut,
  Menu,
  X,
  ShieldCheck,
  ChevronRight,
} from 'lucide-react';

export default function Layout({ children, title, subtitle }) {
  const { user, profile, role, logout } = useAuth();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const navItems = [];
  if (role === 'STUDENT') {
    navItems.push(
      { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
      { to: '/courses', label: 'Course Catalog', icon: BookOpen },
      { to: '/enrollments', label: 'My Enrollments', icon: ClipboardList },
      { to: '/payments', label: 'Tuition Payments', icon: CreditCard }
    );
  } else if (role === 'INSTRUCTOR') {
    navItems.push(
      { to: '/instructor', label: 'Instructor Hub', icon: LayoutDashboard },
      { to: '/courses', label: 'Course Catalog', icon: BookOpen }
    );
  } else if (role === 'ADMIN') {
    navItems.push(
      { to: '/admin', label: 'Admin Overview', icon: LayoutDashboard },
      { to: '/courses', label: 'Manage Courses', icon: BookOpen },
      { to: '/enrollments', label: 'All Enrollments', icon: ClipboardList },
      { to: '/payments', label: 'Payment Monitoring', icon: CreditCard },
      { to: '/admin/users', label: 'Users & Profiles', icon: Users }
    );
  }

  navItems.push({ to: '/profile', label: 'My Profile', icon: UserCircle });

  const displayName = profile?.name || user?.username || 'User';

  const roleBadgeColor =
    role === 'ADMIN'
      ? 'bg-indigo-500/20 text-indigo-200 border-indigo-400/30'
      : role === 'INSTRUCTOR'
      ? 'bg-emerald-500/20 text-emerald-200 border-emerald-400/30'
      : 'bg-sky-500/20 text-sky-200 border-sky-400/30';

  const SidebarContent = () => (
    <div className="flex flex-col h-full bg-slate-900 text-white">
      {/* Brand */}
      <div className="flex items-center justify-between px-6 py-5 border-b border-slate-800">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-indigo-600 flex items-center justify-center shadow-lg shadow-indigo-900/40">
            <GraduationCap className="w-6 h-6 text-white" />
          </div>
          <div>
            <span className="text-lg font-bold tracking-tight text-white">AcademiaX</span>
            <p className="text-[11px] text-slate-400 font-medium uppercase tracking-wider">
              University Portal
            </p>
          </div>
        </div>
        <button
          onClick={() => setSidebarOpen(false)}
          className="lg:hidden p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800"
          aria-label="Close navigation"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

      {/* Navigation */}
      <nav className="flex-1 px-4 py-6 space-y-1.5 overflow-y-auto">
        <p className="px-3 mb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
          Navigation
        </p>
        {navItems.map((item) => {
          const Icon = item.icon;
          return (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === '/admin' || item.to === '/dashboard' || item.to === '/instructor'}
              onClick={() => setSidebarOpen(false)}
              className={({ isActive }) =>
                `flex items-center justify-between px-3.5 py-2.5 rounded-xl text-sm font-medium transition-all duration-150 ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-md shadow-indigo-950/40'
                    : 'text-slate-300 hover:bg-slate-800/80 hover:text-white'
                }`
              }
            >
              {({ isActive }) => (
                <>
                  <span className="flex items-center gap-3">
                    <Icon className="w-4 h-4 shrink-0" />
                    {item.label}
                  </span>
                  {isActive && <ChevronRight className="w-4 h-4 opacity-75" />}
                </>
              )}
            </NavLink>
          );
        })}
      </nav>

      {/* User Card + Logout */}
      <div className="p-4 border-t border-slate-800 bg-slate-950/40">
        <div className="flex items-center gap-3 mb-3 px-2">
          <div className="w-9 h-9 rounded-full bg-indigo-600/30 border border-indigo-400/40 flex items-center justify-center text-sm font-bold text-indigo-200 shrink-0">
            {displayName.charAt(0).toUpperCase()}
          </div>
          <div className="min-w-0 flex-1">
            <p className="text-sm font-semibold text-white truncate">{displayName}</p>
            <span
              className={`inline-flex items-center gap-1 mt-0.5 px-2 py-0.5 text-[10px] font-semibold rounded-full border ${roleBadgeColor}`}
            >
              <ShieldCheck className="w-3 h-3" />
              {role}
            </span>
          </div>
        </div>
        <button
          onClick={handleLogout}
          className="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-xl text-sm font-medium text-slate-300 hover:text-white hover:bg-rose-600/20 hover:border-rose-500/30 border border-transparent transition-colors"
        >
          <LogOut className="w-4 h-4" />
          Sign Out
        </button>
      </div>
    </div>
  );

  return (
    <div className="min-h-screen bg-slate-50 flex">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:block w-68 shrink-0 sticky top-0 h-screen">
        <SidebarContent />
      </aside>

      {/* Mobile Sidebar Overlay */}
      {sidebarOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div
            className="fixed inset-0 bg-slate-950/60 backdrop-blur-xs"
            onClick={() => setSidebarOpen(false)}
          />
          <div className="relative w-72 max-w-[85vw] h-full z-10">
            <SidebarContent />
          </div>
        </div>
      )}

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Top Bar */}
        <header className="sticky top-0 z-30 bg-white/90 backdrop-blur-md border-b border-slate-200/80 px-4 sm:px-8 py-4">
          <div className="flex items-center justify-between gap-4">
            <div className="flex items-center gap-3 min-w-0">
              <button
                onClick={() => setSidebarOpen(true)}
                className="lg:hidden p-2 rounded-xl text-slate-600 hover:bg-slate-100"
                aria-label="Open navigation"
              >
                <Menu className="w-5 h-5" />
              </button>
              <div className="min-w-0">
                <h1 className="text-xl sm:text-2xl font-bold text-slate-900 truncate">
                  {title}
                </h1>
                {subtitle && (
                  <p className="text-xs sm:text-sm text-slate-500 truncate mt-0.5">{subtitle}</p>
                )}
              </div>
            </div>

            <div className="flex items-center gap-3 shrink-0">
              <div className="hidden sm:flex flex-col items-end">
                <span className="text-sm font-semibold text-slate-800">{displayName}</span>
                <span className="text-xs text-slate-500">
                  {profile?.department || profile?.email || role}
                </span>
              </div>
              <button
                onClick={() => navigate('/profile')}
                className="w-9 h-9 rounded-full bg-indigo-50 border border-indigo-200 text-indigo-700 font-bold text-sm flex items-center justify-center hover:bg-indigo-100 transition-colors"
                title="View Profile"
              >
                {displayName.charAt(0).toUpperCase()}
              </button>
            </div>
          </div>
        </header>

        {/* Page Content */}
        <main className="flex-1 p-4 sm:p-8 max-w-7xl w-full mx-auto">{children}</main>
      </div>
    </div>
  );
}
