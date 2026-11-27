import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatCard, StatusBadge, SkeletonCards, SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { enrollmentAPI, notificationAPI } from '../services/api';
import {
  BookOpen,
  CheckCircle2,
  Clock,
  GraduationCap,
  ArrowRight,
  Bell,
  CreditCard,
  Compass,
} from 'lucide-react';
import { ResponsiveContainer, PieChart, Pie, Cell, Tooltip } from 'recharts';

const STATUS_COLORS = ['#10b981', '#f59e0b', '#4f46e5', '#ef4444'];

export default function StudentDashboard() {
  const { user, profile } = useAuth();
  const [dashboard, setDashboard] = useState(null);
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [dashRes, notifRes] = await Promise.all([
        enrollmentAPI.getDashboard(),
        notificationAPI.getAll().catch(() => ({ data: [] })),
      ]);
      setDashboard(dashRes.data);
      setNotifications(Array.isArray(notifRes.data) ? notifRes.data.slice(0, 4) : []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load student dashboard.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const todayFormatted = new Date().toLocaleDateString('en-US', {
    weekday: 'long',
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  });

  const courses = dashboard?.courses || [];
  const activity = dashboard?.recentActivity || [];

  const statusBreakdown = [
    { name: 'Active Enrolled', value: dashboard?.activeEnrollments || 0 },
    { name: 'Pending Payment', value: dashboard?.pendingPayments || 0 },
    { name: 'Completed', value: dashboard?.completedCourses || 0 },
  ].filter((d) => d.value > 0);

  return (
    <Layout
      title={`Welcome, ${profile?.name || user?.username}`}
      subtitle={`${todayFormatted}${
        profile?.studentId ? ` • Student ID: ${profile.studentId}` : ''
      }`}
    >
      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadData} />
        </div>
      )}

      {loading ? (
        <div className="space-y-6">
          <SkeletonCards count={4} />
          <SkeletonTable rows={4} />
        </div>
      ) : (
        <div className="space-y-8">
          {/* Summary Cards */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            <StatCard
              title="Total Enrolled Courses"
              value={dashboard?.totalEnrolledCourses || 0}
              subtitle="Non-cancelled registrations"
              icon={BookOpen}
              accent="indigo"
            />
            <StatCard
              title="Active Courses"
              value={dashboard?.activeEnrollments || 0}
              subtitle="Confirmed & seat reserved"
              icon={CheckCircle2}
              accent="emerald"
            />
            <StatCard
              title="Completed Courses"
              value={dashboard?.completedCourses || 0}
              subtitle="Verified COMPLETED status"
              icon={GraduationCap}
              accent="sky"
            />
            <StatCard
              title="Pending Payments"
              value={dashboard?.pendingPayments || 0}
              subtitle="Awaiting tuition settlement"
              icon={Clock}
              accent="amber"
            />
          </div>

          {/* Quick Actions */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
            <Link
              to="/courses"
              className="flex items-center gap-3 p-4 rounded-2xl bg-white border border-slate-200/80 hover:border-indigo-300 hover:shadow-sm transition-all"
            >
              <Compass className="w-5 h-5 text-indigo-600" />
              <span className="text-sm font-semibold text-slate-800">Explore Courses</span>
            </Link>
            <Link
              to="/enrollments"
              className="flex items-center gap-3 p-4 rounded-2xl bg-white border border-slate-200/80 hover:border-indigo-300 hover:shadow-sm transition-all"
            >
              <BookOpen className="w-5 h-5 text-emerald-600" />
              <span className="text-sm font-semibold text-slate-800">My Enrollments</span>
            </Link>
            <Link
              to="/payments"
              className="flex items-center gap-3 p-4 rounded-2xl bg-white border border-slate-200/80 hover:border-indigo-300 hover:shadow-sm transition-all"
            >
              <CreditCard className="w-5 h-5 text-amber-600" />
              <span className="text-sm font-semibold text-slate-800">Payments & Receipts</span>
            </Link>
            <Link
              to="/notifications"
              className="flex items-center gap-3 p-4 rounded-2xl bg-white border border-slate-200/80 hover:border-indigo-300 hover:shadow-sm transition-all"
            >
              <Bell className="w-5 h-5 text-sky-600" />
              <span className="text-sm font-semibold text-slate-800">Notifications</span>
            </Link>
          </div>

          {/* Enrollment Status Visualization & Notifications */}
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <h2 className="text-base font-bold text-slate-900 mb-4">Enrollment Breakdown</h2>
              {statusBreakdown.length === 0 ? (
                <p className="text-sm text-slate-400 py-14 text-center">
                  No enrollment activity yet.
                </p>
              ) : (
                <div className="h-52">
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie
                        data={statusBreakdown}
                        dataKey="value"
                        nameKey="name"
                        cx="50%"
                        cy="50%"
                        outerRadius={70}
                        label
                      >
                        {statusBreakdown.map((_, idx) => (
                          <Cell key={idx} fill={STATUS_COLORS[idx % STATUS_COLORS.length]} />
                        ))}
                      </Pie>
                      <Tooltip />
                    </PieChart>
                  </ResponsiveContainer>
                </div>
              )}
            </div>

            <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <div className="flex items-center justify-between mb-4">
                <h2 className="text-base font-bold text-slate-900">Recent Notifications</h2>
                <Link
                  to="/notifications"
                  className="text-xs font-semibold text-indigo-600 hover:text-indigo-700 inline-flex items-center gap-1"
                >
                  View All <ArrowRight className="w-3.5 h-3.5" />
                </Link>
              </div>
              {notifications.length === 0 ? (
                <p className="text-sm text-slate-400 py-10 text-center">
                  No notifications at this time.
                </p>
              ) : (
                <div className="space-y-3">
                  {notifications.map((n) => (
                    <div
                      key={n.id}
                      className="p-3.5 rounded-xl border border-slate-100 bg-slate-50/70 flex items-start justify-between gap-3"
                    >
                      <div>
                        <p className="text-xs font-bold text-slate-900">{n.title}</p>
                        <p className="text-xs text-slate-600 mt-0.5">{n.message}</p>
                      </div>
                      <span className="text-[11px] text-slate-400 shrink-0">
                        {n.createdAt ? new Date(n.createdAt).toLocaleDateString() : ''}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          {/* Course-wise Enrollment Status Table */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between gap-4">
              <div>
                <h2 className="text-base font-bold text-slate-900">My Enrolled Courses & Activity</h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Real-time enrollment status from Enrollment and Course Services
                </p>
              </div>
              <Link
                to="/courses"
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold transition-colors"
              >
                Explore Courses
                <ArrowRight className="w-3.5 h-3.5" />
              </Link>
            </div>

            {courses.length === 0 && activity.length === 0 ? (
              <div className="p-6">
                <EmptyState
                  title="No courses enrolled yet"
                  description="Explore the Course Explorer to register for courses."
                />
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50/80 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      <th className="px-6 py-3.5">Enrollment ID</th>
                      <th className="px-6 py-3.5">Course</th>
                      <th className="px-6 py-3.5">Instructor</th>
                      <th className="px-6 py-3.5">Seat Reserved</th>
                      <th className="px-6 py-3.5">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {courses.map((item) => (
                      <tr key={item.enrollmentId} className="hover:bg-slate-50/70">
                        <td className="px-6 py-4 font-mono text-xs text-slate-600">
                          #{item.enrollmentId}
                        </td>
                        <td className="px-6 py-4 font-semibold text-slate-900">
                          {item.courseTitle}
                        </td>
                        <td className="px-6 py-4 text-slate-600">{item.instructor || '—'}</td>
                        <td className="px-6 py-4 text-slate-600">
                          {item.seatReserved ? 'Yes' : 'No'}
                        </td>
                        <td className="px-6 py-4">
                          <StatusBadge status={item.status} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </Layout>
  );
}
