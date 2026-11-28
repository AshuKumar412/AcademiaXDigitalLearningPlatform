import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatCard, StatusBadge, SkeletonCards, SkeletonTable, ErrorState } from '../components/UI';
import { userAPI, courseAPI, enrollmentAPI, paymentAPI, authAPI } from '../services/api';
import {
  Users, BookOpen, ClipboardList, IndianRupee, ArrowRight,
  CheckCircle2, XCircle, ShieldAlert, Clock,
} from 'lucide-react';
import toast from 'react-hot-toast';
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
  const [pendingCourses, setPendingCourses] = useState([]);
  const [pendingInstructors, setPendingInstructors] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [rejectModal, setRejectModal] = useState({ open: false, courseId: null, reason: '' });
  const [actionLoading, setActionLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [uRes, cRes, eRes, pRes, pcRes, piRes] = await Promise.all([
        userAPI.getAll(),
        courseAPI.getAll(),
        enrollmentAPI.getAll(),
        paymentAPI.getAll(),
        courseAPI.getPendingApproval().catch(() => ({ data: [] })),
        authAPI.getPendingInstructors().catch(() => ({ data: [] })),
      ]);
      setUsers(Array.isArray(uRes.data) ? uRes.data : []);
      setCourses(Array.isArray(cRes.data) ? cRes.data : []);
      setEnrollments(Array.isArray(eRes.data) ? eRes.data : []);
      setPayments(Array.isArray(pRes.data) ? pRes.data : []);
      setPendingCourses(Array.isArray(pcRes.data) ? pcRes.data : []);
      setPendingInstructors(Array.isArray(piRes.data) ? piRes.data : []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load administrative overview.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleApproveCourse = async (id) => {
    setActionLoading(true);
    try {
      await courseAPI.approve(id);
      toast.success('Course approved and published.');
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Approval failed.');
    } finally {
      setActionLoading(false);
    }
  };

  const handleRejectCourse = async () => {
    if (!rejectModal.reason.trim()) {
      toast.error('Please provide a rejection reason.');
      return;
    }
    setActionLoading(true);
    try {
      await courseAPI.reject(rejectModal.courseId, rejectModal.reason);
      toast.success('Course rejected.');
      setRejectModal({ open: false, courseId: null, reason: '' });
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Rejection failed.');
    } finally {
      setActionLoading(false);
    }
  };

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
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-5">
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
            <StatCard
              title="Pending Approvals"
              value={pendingCourses.length + pendingInstructors.length}
              subtitle={`${pendingCourses.length} courses • ${pendingInstructors.length} instructors`}
              icon={Clock}
              accent="rose"
            />
          </div>

          {/* Pending Instructor Alert */}
          {pendingInstructors.length > 0 && (
            <div className="bg-amber-50 border border-amber-200 rounded-2xl p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="flex items-center gap-3">
                <ShieldAlert className="w-5 h-5 text-amber-600 shrink-0" />
                <div>
                  <p className="text-sm font-bold text-slate-900">
                    {pendingInstructors.length} Instructor{pendingInstructors.length > 1 ? 's' : ''} Awaiting Approval
                  </p>
                  <p className="text-xs text-slate-600">
                    Review email-verified faculty applications in User Management.
                  </p>
                </div>
              </div>
              <Link
                to="/admin/users"
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold self-start sm:self-auto"
              >
                Review Instructors <ArrowRight className="w-3.5 h-3.5" />
              </Link>
            </div>
          )}

          {/* Pending Course Approval Queue */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <Clock className="w-5 h-5 text-indigo-600" />
                <div>
                  <h2 className="text-base font-bold text-slate-900">
                    Pending Course Approvals ({pendingCourses.length})
                  </h2>
                  <p className="text-xs text-slate-500">
                    Courses submitted by instructors for publication review
                  </p>
                </div>
              </div>
              <Link
                to="/courses"
                className="text-xs font-semibold text-indigo-600 hover:text-indigo-700 inline-flex items-center gap-1"
              >
                All Courses <ArrowRight className="w-3.5 h-3.5" />
              </Link>
            </div>
            {pendingCourses.length === 0 ? (
              <div className="px-6 py-8 text-center text-sm text-slate-500">
                No courses are currently awaiting approval.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      <th className="px-6 py-3.5">Course</th>
                      <th className="px-6 py-3.5">Instructor</th>
                      <th className="px-6 py-3.5">Category</th>
                      <th className="px-6 py-3.5">Price</th>
                      <th className="px-6 py-3.5">Capacity</th>
                      <th className="px-6 py-3.5">Status</th>
                      <th className="px-6 py-3.5 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {pendingCourses.map((c) => (
                      <tr key={c.id} className="hover:bg-slate-50/70">
                        <td className="px-6 py-4">
                          <p className="font-semibold text-slate-900">{c.title}</p>
                          {c.duration && (
                            <p className="text-xs text-slate-400">{c.duration}</p>
                          )}
                        </td>
                        <td className="px-6 py-4 text-slate-600">{c.instructor || c.instructorId || '—'}</td>
                        <td className="px-6 py-4 text-slate-600">{c.category || 'General'}</td>
                        <td className="px-6 py-4 font-semibold text-slate-900">
                          {Number(c.price || 0) === 0 ? 'Free' : `₹${Number(c.price).toLocaleString('en-IN')}`}
                        </td>
                        <td className="px-6 py-4 text-slate-600">{c.capacity} seats</td>
                        <td className="px-6 py-4">
                          <StatusBadge status={c.approvalStatus || 'SUBMITTED'} />
                        </td>
                        <td className="px-6 py-4 text-right">
                          <div className="inline-flex items-center gap-2">
                            <button
                              disabled={actionLoading}
                              onClick={() => handleApproveCourse(c.id)}
                              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-xs font-semibold"
                            >
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              Approve
                            </button>
                            <button
                              disabled={actionLoading}
                              onClick={() => setRejectModal({ open: true, courseId: c.id, reason: '' })}
                              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-rose-600 hover:bg-rose-700 disabled:opacity-50 text-white text-xs font-semibold"
                            >
                              <XCircle className="w-3.5 h-3.5" />
                              Reject
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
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

      {rejectModal.open && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl">
            <h3 className="text-lg font-bold text-slate-900 mb-2">Reject Course Submission</h3>
            <p className="text-xs text-slate-500 mb-4">
              Provide constructive feedback so the instructor can revise and resubmit the course.
            </p>
            <textarea
              rows={3}
              value={rejectModal.reason}
              onChange={(e) => setRejectModal({ ...rejectModal, reason: e.target.value })}
              placeholder="e.g., Syllabus needs weekly module breakdown and clearer prerequisites."
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-rose-500/20 focus:border-rose-500"
            />
            <div className="mt-5 flex justify-end gap-2.5">
              <button
                type="button"
                onClick={() => setRejectModal({ open: false, courseId: null, reason: '' })}
                className="px-4 py-2 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={actionLoading}
                onClick={handleRejectCourse}
                className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 disabled:opacity-50 text-white text-sm font-semibold"
              >
                {actionLoading ? 'Rejecting...' : 'Confirm Rejection'}
              </button>
            </div>
          </div>
        </div>
      )}
    </Layout>
  );
}
