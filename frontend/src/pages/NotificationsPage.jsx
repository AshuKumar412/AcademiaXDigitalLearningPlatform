import { useEffect, useState, useCallback } from 'react';
import Layout from '../components/Layout';
import { SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { notificationAPI } from '../services/api';
import toast from 'react-hot-toast';
import { Bell, CheckCheck, CheckCircle2, XCircle, Clock, BookOpen } from 'lucide-react';

function getNotificationIcon(type) {
  switch ((type || '').toUpperCase()) {
    case 'PAYMENT_SUCCESS':
      return <CheckCircle2 className="w-5 h-5 text-emerald-600" />;
    case 'PAYMENT_FAILED':
      return <XCircle className="w-5 h-5 text-rose-600" />;
    case 'DEADLINE_REMINDER':
      return <Clock className="w-5 h-5 text-amber-600" />;
    case 'ENROLLMENT':
      return <BookOpen className="w-5 h-5 text-indigo-600" />;
    default:
      return <Bell className="w-5 h-5 text-slate-600" />;
  }
}

export default function NotificationsPage() {
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await notificationAPI.getAll();
      setNotifications(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load notifications.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications]);

  const handleMarkAsRead = async (id) => {
    try {
      await notificationAPI.markAsRead(id);
      setNotifications((prev) =>
        prev.map((n) => (n.id === id ? { ...n, read: true, isRead: true } : n))
      );
    } catch (err) {
      toast.error(err.response?.data?.message || 'Could not mark notification as read.');
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await notificationAPI.markAllAsRead();
      setNotifications((prev) => prev.map((n) => ({ ...n, read: true, isRead: true })));
      toast.success('All notifications marked as read.');
    } catch (err) {
      toast.error(err.response?.data?.message || 'Could not update notifications.');
    }
  };

  const unreadCount = notifications.filter((n) => !(n.read || n.isRead)).length;

  return (
    <Layout
      title="Notification Center"
      subtitle="Real-time alerts for course enrollments, tuition payments, and deadlines"
    >
      <div className="flex items-center justify-between mb-6">
        <p className="text-sm text-slate-600">
          {unreadCount > 0 ? (
            <span>
              You have <strong className="text-indigo-600">{unreadCount}</strong> unread notification(s)
            </span>
          ) : (
            'All caught up!'
          )}
        </p>
        {unreadCount > 0 && (
          <button
            onClick={handleMarkAllRead}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold transition-colors"
          >
            <CheckCheck className="w-4 h-4" />
            Mark All Read
          </button>
        )}
      </div>

      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadNotifications} />
        </div>
      )}

      {loading ? (
        <SkeletonTable rows={5} />
      ) : notifications.length === 0 ? (
        <EmptyState
          title="No notifications yet"
          description="Enrollment confirmations, tuition payment updates, and deadline reminders will appear here."
        />
      ) : (
        <div className="space-y-3">
          {notifications.map((n) => {
            const isRead = n.read || n.isRead;
            return (
              <div
                key={n.id}
                className={`rounded-2xl border p-5 transition-all flex items-start justify-between gap-4 ${
                  isRead
                    ? 'bg-white border-slate-200/80'
                    : 'bg-indigo-50/50 border-indigo-200 shadow-xs'
                }`}
              >
                <div className="flex items-start gap-4">
                  <div className="p-2.5 rounded-xl bg-white border border-slate-200/80 shrink-0">
                    {getNotificationIcon(n.type)}
                  </div>
                  <div>
                    <div className="flex items-center gap-2">
                      <h3 className="text-sm font-bold text-slate-900">{n.title}</h3>
                      {!isRead && (
                        <span className="w-2 h-2 rounded-full bg-indigo-600" title="Unread" />
                      )}
                    </div>
                    <p className="text-sm text-slate-600 mt-1">{n.message}</p>
                    <p className="text-xs text-slate-400 mt-2">
                      {n.createdAt ? new Date(n.createdAt).toLocaleString() : 'Just now'}
                    </p>
                  </div>
                </div>

                {!isRead && (
                  <button
                    onClick={() => handleMarkAsRead(n.id)}
                    className="px-3 py-1.5 rounded-lg border border-indigo-200 bg-white text-indigo-700 hover:bg-indigo-50 text-xs font-semibold shrink-0"
                  >
                    Mark read
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}
    </Layout>
  );
}
