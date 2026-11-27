import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatCard, StatusBadge, SkeletonCards, SkeletonTable, ErrorState } from '../components/UI';
import { userAPI, courseAPI, enrollmentAPI, paymentAPI } from '../services/api';
import { Users, BookOpen, ClipboardList, IndianRupee, ArrowRight } from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
  PieChart,
  Pie,
  Cell,
} from 'recharts';

const PIE_COLORS = ['#10b981', '#f59e0b', '#ef4444', '#64748b'];

export default function AdminDashboard() {
  const [users, setUsers] = useState([]);
  const [courses, setCourses] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [payments, setPayments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [uRes, cRes, eRes, pRes] = await Promise.all([
        userAPI.getAll(),
        courseAPI.getAll(),
        enrollmentAPI.getAll(),
        paymentAPI.getAll(),
      ]);
      setUsers(Array.isArray(uRes.data) ? uRes.data : []);
      setCourses(Array.isArray(cRes.data) ? cRes.data : []);
      setEnrollments(Array.isArray(eRes.data) ? eRes.data : []);
      setPayments(Array.isArray(pRes.data) ? pRes.data : []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load administrative overview.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const studentCount = users.filter((u) => u.role === 'STUDENT').length;
  const totalRevenue = payments
    .filter((p) => p.paymentStatus === 'SUCCESS' || p.paymentStatus === 'PAID')
    .reduce((sum, p) => sum + Number(p.amount || 0), 0);

  const courseChartData = courses.slice(0, 6).map((c) => ({
    name: c.title?.length > 14 ? c.title.slice(0, 14) + '…' : c.title,
    Enrolled: c.enrolledCount,
    Capacity: c.capacity,
  }));

  const statusCounts = enrollments.reduce((acc, e) => {
    const key = e.status || 'UNKNOWN';
    acc[key] = (acc[key] || 0) + 1;
    return acc;
  }, {});
  const pieData = Object.entries(statusCounts).map(([name, value]) => ({ name, value }));

  return (
    <Layout
      title="Administrator Overview"
      subtitle="University-wide enrollment, course capacity, and tuition revenue analytics"
    >
      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadData} />
        </div>
      )}

      {loading ? (
        <div className="space-y-6">
          <SkeletonCards count={4} />
          <SkeletonTable rows={5} />
        </div>
      ) : (
        <div className="space-y-8">
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            <StatCard
              title="Total Students"
              value={studentCount}
              subtitle={`${users.length} total profiles`}
              icon={Users}
              accent="indigo"
            />
            <StatCard
              title="Total Courses"
              value={courses.length}
              subtitle={`${courses.filter((c) => c.status === 'OPEN').length} open for enrollment`}
              icon={BookOpen}
              accent="sky"
            />
            <StatCard
              title="Total Enrollments"
              value={enrollments.length}
              subtitle={`${enrollments.filter((e) => e.status === 'ENROLLED').length} active seats`}
              icon={ClipboardList}
              accent="amber"
            />
            <StatCard
              title="Tuition Revenue"
              value={`₹${totalRevenue.toLocaleString('en-IN')}`}
              subtitle={`${payments.filter((p) => p.paymentStatus === 'SUCCESS').length} verified payments`}
              icon={IndianRupee}
              accent="emerald"
            />
          </div>

          {/* Analytics Charts */}
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <div className="flex items-center justify-between mb-4">
                <h2 className="text-base font-bold text-slate-900">Course Capacity Utilization</h2>
                <Link
                  to="/courses"
                  className="text-xs font-semibold text-indigo-600 hover:text-indigo-700 inline-flex items-center gap-1"
                >
                  Manage Courses <ArrowRight className="w-3.5 h-3.5" />
                </Link>
              </div>
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={courseChartData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="Enrolled" fill="#4f46e5" radius={[6, 6, 0, 0]} />
                    <Bar dataKey="Capacity" fill="#e2e8f0" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <h2 className="text-base font-bold text-slate-900 mb-4">Enrollment Status Split</h2>
              <div className="h-64 flex items-center justify-center">
                {pieData.length === 0 ? (
                  <p className="text-sm text-slate-400">No enrollment data</p>
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie
                        data={pieData}
                        dataKey="value"
                        nameKey="name"
                        cx="50%"
                        cy="50%"
                        outerRadius={80}
                        label
                      >
                        {pieData.map((_, idx) => (
                          <Cell key={idx} fill={PIE_COLORS[idx % PIE_COLORS.length]} />
                        ))}
                      </Pie>
                      <Tooltip />
                    </PieChart>
                  </ResponsiveContainer>
                )}
              </div>
            </div>
          </div>

          {/* Recent Payments Monitor */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Recent Tuition Payments</h2>
              <Link
                to="/payments"
                className="text-xs font-semibold text-indigo-600 hover:text-indigo-700 inline-flex items-center gap-1"
              >
                View All <ArrowRight className="w-3.5 h-3.5" />
              </Link>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                    <th className="px-6 py-3.5">Payment ID</th>
                    <th className="px-6 py-3.5">Enrollment ID</th>
                    <th className="px-6 py-3.5">Amount</th>
                    <th className="px-6 py-3.5">Transaction Ref</th>
                    <th className="px-6 py-3.5">Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 text-sm">
                  {payments.slice(0, 6).map((p) => (
                    <tr key={p.id} className="hover:bg-slate-50/70">
                      <td className="px-6 py-4 font-mono text-xs text-slate-600">#{p.id}</td>
                      <td className="px-6 py-4 font-semibold text-slate-900">#{p.enrollmentId}</td>
                      <td className="px-6 py-4 font-bold text-slate-900">
                        ₹{Number(p.amount || 0).toFixed(2)}
                      </td>
                      <td className="px-6 py-4 font-mono text-xs text-slate-500">
                        {p.transactionId || '—'}
                      </td>
                      <td className="px-6 py-4">
                        <StatusBadge status={p.paymentStatus} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </Layout>
  );
}
