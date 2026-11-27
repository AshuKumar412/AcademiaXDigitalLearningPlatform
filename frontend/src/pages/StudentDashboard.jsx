import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatCard, StatusBadge, SkeletonCards, SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { courseAPI, enrollmentAPI, paymentAPI } from '../services/api';
import { BookOpen, CheckCircle2, Clock, CreditCard, ArrowRight } from 'lucide-react';

export default function StudentDashboard() {
  const { user, profile } = useAuth();
  const [courses, setCourses] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [payments, setPayments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [coursesRes, enrollRes] = await Promise.all([
        courseAPI.getAll(),
        enrollmentAPI.getAll(),
      ]);
      const courseList = Array.isArray(coursesRes.data) ? coursesRes.data : [];
      const enrollList = Array.isArray(enrollRes.data) ? enrollRes.data : [];
      setCourses(courseList);
      setEnrollments(enrollList);

      // Fetch payments per enrollment (GET /payments is ADMIN-only, students use /payments/by-enrollment/{id})
      const paymentPromises = enrollList.map((enr) =>
        paymentAPI
          .getByEnrollment(enr.id)
          .then((r) => r.data)
          .catch(() => null)
      );
      const paymentResults = (await Promise.all(paymentPromises)).filter(Boolean);
      setPayments(paymentResults);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load dashboard data.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const enrolledCount = enrollments.filter(
    (e) => e.status === 'ENROLLED' || e.status === 'COMPLETED'
  ).length;
  const pendingPaymentsCount = enrollments.filter((e) => e.status === 'PENDING_PAYMENT').length;
  const completedPaymentsCount = payments.filter(
    (p) => p.paymentStatus === 'SUCCESS' || p.paymentStatus === 'PAID'
  ).length;

  const courseMap = new Map(courses.map((c) => [c.id, c]));

  return (
    <Layout
      title={`Welcome, ${profile?.name || user?.username}`}
      subtitle={
        profile?.studentId
          ? `Student ID: ${profile.studentId} • ${profile.department || 'Academic Portal'}`
          : 'Student Academic & Tuition Overview'
      }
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
          {/* Stat Cards */}
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            <StatCard
              title="Available Courses"
              value={courses.filter((c) => c.status === 'OPEN').length}
              subtitle={`${courses.length} total courses in catalog`}
              icon={BookOpen}
              accent="indigo"
            />
            <StatCard
              title="Enrolled Courses"
              value={enrolledCount}
              subtitle="Active confirmed registrations"
              icon={CheckCircle2}
              accent="emerald"
            />
            <StatCard
              title="Pending Payments"
              value={pendingPaymentsCount}
              subtitle="Awaiting tuition settlement"
              icon={Clock}
              accent="amber"
            />
            <StatCard
              title="Completed Payments"
              value={completedPaymentsCount}
              subtitle="Verified tuition receipts"
              icon={CreditCard}
              accent="sky"
            />
          </div>

          {/* Recent Enrollment Activity */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between gap-4">
              <div>
                <h2 className="text-base font-bold text-slate-900">Recent Enrollment Activity</h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Track your course registration and payment status
                </p>
              </div>
              <Link
                to="/courses"
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold transition-colors"
              >
                Browse Courses
                <ArrowRight className="w-3.5 h-3.5" />
              </Link>
            </div>

            {enrollments.length === 0 ? (
              <div className="p-6">
                <EmptyState
                  title="No enrollments yet"
                  description="Explore the Course Catalog to register for your upcoming semester courses."
                  action={
                    <Link
                      to="/courses"
                      className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-indigo-600 text-white text-sm font-semibold hover:bg-indigo-700"
                    >
                      Explore Catalog
                    </Link>
                  }
                />
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50/80 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      <th className="px-6 py-3.5">Enrollment ID</th>
                      <th className="px-6 py-3.5">Course</th>
                      <th className="px-6 py-3.5">Seat Reserved</th>
                      <th className="px-6 py-3.5">Status</th>
                      <th className="px-6 py-3.5">Date</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {enrollments.slice(0, 8).map((enr) => {
                      const course = courseMap.get(enr.courseId);
                      return (
                        <tr key={enr.id} className="hover:bg-slate-50/70 transition-colors">
                          <td className="px-6 py-4 font-mono text-xs text-slate-600">#{enr.id}</td>
                          <td className="px-6 py-4 font-semibold text-slate-900">
                            {course ? course.title : `Course #${enr.courseId}`}
                            {course?.instructor && (
                              <span className="block text-xs font-normal text-slate-500">
                                {course.instructor}
                              </span>
                            )}
                          </td>
                          <td className="px-6 py-4 text-slate-600">
                            {enr.seatReserved ? 'Yes' : 'No'}
                          </td>
                          <td className="px-6 py-4">
                            <StatusBadge status={enr.status} />
                          </td>
                          <td className="px-6 py-4 text-xs text-slate-500">
                            {enr.createdAt
                              ? new Date(enr.createdAt).toLocaleDateString()
                              : '—'}
                          </td>
                        </tr>
                      );
                    })}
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
