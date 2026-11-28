import { useState, useEffect, useCallback } from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { notificationAPI } from '../services/api';
import AcademiaXLogo from './AcademiaXLogo';
import {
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
  Bell,
  CheckCheck,
  ShoppingCart,
} from 'lucide-react';

export default function Layout({ children, title, subtitle }) {
  const { user, profile, role, logout } = useAuth();
  const { cart } = useCart();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [bellOpen, setBellOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [recentNotifications, setRecentNotifications] = useState([]);

  const loadNotificationSummary = useCallback(async () => {
    try {
      const [countRes, listRes] = await Promise.all([
        notificationAPI.getUnreadCount(),
        notificationAPI.getAll(),
      ]);
      setUnreadCount(countRes.data?.unreadCount || 0);
      setRecentNotifications(Array.isArray(listRes.data) ? listRes.data.slice(0, 5) : []);
    } catch {
      // Silently ignore if notification service is momentarily unreachable
    }
  }, []);

  useEffect(() => {
    loadNotificationSummary();
  }, [loadNotificationSummary]);

  const handleMarkRead = async (id) => {
    try {
      await notificationAPI.markAsRead(id);
      loadNotificationSummary();
    } catch {
      // ignore
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await notificationAPI.markAllAsRead();
      loadNotificationSummary();
    } catch {
      // ignore
    }
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const navItems = [];
  if (role === 'STUDENT') {
    navItems.push(
      { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
      { to: '/courses', label: 'Course Explorer', icon: BookOpen },
      { to: '/cart', label: cart.itemCount > 0 ? `Cart (${cart.itemCount})` : 'Cart', icon: ShoppingCart },
      { to: '/enrollments', label: 'My Enrollments', icon: ClipboardList },
      { to: '/payments', label: 'Payment History', icon: CreditCard }
    );
  } else if (role === 'INSTRUCTOR') {
    navItems.push(
      { to: '/instructor', label: 'Instructor Hub', icon: LayoutDashboard },
      { to: '/courses', label: 'Course Explorer', icon: BookOpen }
    );
  } else if (role === 'ADMIN') {
    navItems.push(
      { to: '/admin', label: 'Admin Overview', icon: LayoutDashboard },
      { to: '/courses', label: 'Manage Courses', icon: BookOpen },
      { to: '/enrollments', label: 'All Enrollments', icon: ClipboardList },
      { to: '/payments', label: 'Payment Monitoring', icon: CreditCard },
      { to: '/admin/users', label: 'Users & Approvals', icon: Users }
    );
  }

  navItems.push(
    { to: '/notifications', label: 'Notifications', icon: Bell, badge: unreadCount },
    { to: '/profile', label: 'My Profile', icon: UserCircle }
  );

  const displayName = profile?.name || user?.username || 'User';

  const roleBadgeColor =
    role === 'ADMIN'
      ? 'bg-indigo-500/20 text-indigo-200 border-indigo-400/30'
      : role === 'INSTRUCTOR'
      ? 'bg-emerald-500/20 text-emerald-200 border-emerald-400/30'
      : 'bg-sky-500/20 text-sky-200 border-sky-400/30';

  const SidebarContent = () => (
    <div className="flex flex-col h-full bg-slate-900 text-white">
      <div className="flex items-center justify-between px-6 py-5 border-b border-slate-800">
        <AcademiaXLogo lightText size="md" />
        <button
          onClick={() => setSidebarOpen(false)}
          className="lg:hidden p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800"
          aria-label="Close navigation"
        >
          <X className="w-5 h-5" />
        </button>
      </div>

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
                  {item.badge > 0 ? (
                    <span className="px-2 py-0.5 text-[10px] font-bold rounded-full bg-rose-500 text-white">
                      {item.badge}
                    </span>
                  ) : (
                    isActive && <ChevronRight className="w-4 h-4 opacity-75" />
                  )}
                </>
              )}
            </NavLink>
          );
        })}
      </nav>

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
      <aside className="hidden lg:block w-68 shrink-0 sticky top-0 h-screen">
        <SidebarContent />
      </aside>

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

      <div className="flex-1 flex flex-col min-w-0">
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

            <div className="flex items-center gap-3 shrink-0 relative">
              {/* Notification Bell Dropdown */}
              <button
                onClick={() => setBellOpen((prev) => !prev)}
                className="relative p-2.5 rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50 transition-colors"
                aria-label="Notifications"
              >
                <Bell className="w-4 h-4" />
                {unreadCount > 0 && (
                  <span className="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 rounded-full bg-rose-600 text-white text-[10px] font-bold flex items-center justify-center">
                    {unreadCount}
                  </span>
                )}
              </button>

              {bellOpen && (
                <div className="absolute right-0 top-12 w-80 sm:w-96 bg-white rounded-2xl border border-slate-200 shadow-xl z-50 overflow-hidden">
                  <div className="px-4 py-3 border-b border-slate-100 flex items-center justify-between">
                    <span className="text-sm font-bold text-slate-900">Notifications</span>
                    {unreadCount > 0 && (
                      <button
                        onClick={handleMarkAllRead}
                        className="text-xs font-semibold text-indigo-600 hover:text-indigo-700 inline-flex items-center gap-1"
                      >
                        <CheckCheck className="w-3.5 h-3.5" />
                        Mark all read
                      </button>
                    )}
                  </div>
                  <div className="max-h-72 overflow-y-auto divide-y divide-slate-100">
                    {recentNotifications.length === 0 ? (
                      <p className="p-6 text-center text-xs text-slate-400">
                        No notifications yet.
                      </p>
                    ) : (
                      recentNotifications.map((n) => {
                        const isRead = n.read || n.isRead;
                        return (
                          <div
                            key={n.id}
                            onClick={() => !isRead && handleMarkRead(n.id)}
                            className={`p-3.5 cursor-pointer hover:bg-slate-50 ${
                              !isRead ? 'bg-indigo-50/40' : ''
                            }`}
                          >
                            <div className="flex items-center justify-between gap-2">
                              <p className="text-xs font-bold text-slate-900">{n.title}</p>
                              {!isRead && <span className="w-2 h-2 rounded-full bg-indigo-600" />}
                            </div>
                            <p className="text-xs text-slate-600 mt-0.5 line-clamp-2">{n.message}</p>
                          </div>
                        );
                      })
                    )}
                  </div>
                  <button
                    onClick={() => {
                      setBellOpen(false);
                      navigate('/notifications');
                    }}
                    className="w-full py-2.5 bg-slate-50 border-t border-slate-100 text-xs font-semibold text-indigo-600 hover:bg-slate-100"
                  >
                    View All Notifications
                  </button>
                </div>
              )}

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

        <main className="flex-1 p-4 sm:p-8 max-w-7xl w-full mx-auto">{children}</main>
      </div>
    </div>
  );
}
