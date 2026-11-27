import { useEffect, useState, useCallback } from 'react';
import { Link } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatusBadge, SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { courseAPI, enrollmentAPI } from '../services/api';
import toast from 'react-hot-toast';
import { RefreshCw, XCircle, CreditCard, Trash2 } from 'lucide-react';

export default function EnrollmentsPage() {
  const { role } = useAuth();
  const [enrollments, setEnrollments] = useState([]);
  const [courses, setCourses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionId, setActionId] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [enrRes, crsRes] = await Promise.all([
        enrollmentAPI.getAll(),
        courseAPI.getAll(),
      ]);
      setEnrollments(Array.isArray(enrRes.data) ? enrRes.data : []);
      setCourses(Array.isArray(crsRes.data) ? crsRes.data : []);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load enrollments.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const courseMap = new Map(courses.map((c) => [c.id, c]));

  const handleCancel = async (id) => {
    if (!window.confirm('Cancel this enrollment and release the reserved seat?')) return;
    setActionId(id);
    try {
      await enrollmentAPI.cancel(id, 'Cancelled via AcademiaX Portal');
      toast.success(`Enrollment #${id} cancelled.`);
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Failed to cancel enrollment.');
    } finally {
      setActionId(null);
    }
  };

  const handleReconcile = async (id) => {
    setActionId(id);
    try {
      const res = await enrollmentAPI.reconcile(id);
      toast.success(`Reconciled: status is now ${res.data.status}`);
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Reconciliation failed.');
    } finally {
      setActionId(null);
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Permanently delete this enrollment record?')) return;
    setActionId(id);
    try {
      await enrollmentAPI.delete(id);
      toast.success('Enrollment deleted.');
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Delete failed.');
    } finally {
      setActionId(null);
    }
  };

  return (
    <Layout
      title={role === 'ADMIN' ? 'All Enrollments' : 'My Enrollments'}
      subtitle="View registration history, seat reservation status, and Saga reconciliation"
    >
      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadData} />
        </div>
      )}

      {loading ? (
        <SkeletonTable rows={6} />
      ) : enrollments.length === 0 ? (
        <EmptyState
          title="No enrollments found"
          description="Register for a course in the Course Catalog to begin."
          action={
            <Link
              to="/courses"
              className="inline-flex px-4 py-2 rounded-xl bg-indigo-600 text-white text-sm font-semibold hover:bg-indigo-700"
            >
              Browse Course Catalog
            </Link>
          }
        />
      ) : (
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-slate-50/90 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="px-6 py-4">ID</th>
                  {role === 'ADMIN' && <th className="px-6 py-4">Student ID</th>}
                  <th className="px-6 py-4">Course</th>
                  <th className="px-6 py-4">Seat Reserved</th>
                  <th className="px-6 py-4">Status</th>
                  <th className="px-6 py-4">Notes</th>
                  <th className="px-6 py-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {enrollments.map((enr) => {
                  const course = courseMap.get(enr.courseId);
                  return (
                    <tr key={enr.id} className="hover:bg-slate-50/60 transition-colors">
                      <td className="px-6 py-4 font-mono text-xs text-slate-600">#{enr.id}</td>
                      {role === 'ADMIN' && (
                        <td className="px-6 py-4 font-medium text-slate-800">{enr.studentId}</td>
                      )}
                      <td className="px-6 py-4">
                        <p className="font-semibold text-slate-900">
                          {course ? course.title : `Course #${enr.courseId}`}
                        </p>
                        {course?.instructor && (
                          <p className="text-xs text-slate-500">{course.instructor}</p>
                        )}
                      </td>
                      <td className="px-6 py-4">
                        <span
                          className={`text-xs font-semibold ${
                            enr.seatReserved ? 'text-emerald-600' : 'text-slate-400'
                          }`}
                        >
                          {enr.seatReserved ? 'Reserved' : 'Not Reserved'}
                        </span>
                      </td>
                      <td className="px-6 py-4">
                        <StatusBadge status={enr.status} />
                      </td>
                      <td className="px-6 py-4 text-xs text-slate-500 max-w-xs truncate">
                        {enr.failureReason || '—'}
                      </td>
                      <td className="px-6 py-4 text-right">
                        <div className="inline-flex items-center gap-2">
                          {role === 'STUDENT' && enr.status === 'PENDING_PAYMENT' && (
                            <Link
                              to={`/payments?enrollmentId=${enr.id}`}
                              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-indigo-600 text-white text-xs font-semibold hover:bg-indigo-700"
                            >
                              <CreditCard className="w-3.5 h-3.5" />
                              Pay Tuition
                            </Link>
                          )}

                          {role === 'ADMIN' && enr.status === 'PENDING_PAYMENT' && (
                            <button
                              onClick={() => handleReconcile(enr.id)}
                              disabled={actionId === enr.id}
                              className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-indigo-200 text-indigo-700 hover:bg-indigo-50 text-xs font-semibold"
                              title="Reconcile Saga State"
                            >
                              <RefreshCw className="w-3.5 h-3.5" />
                              Reconcile
                            </button>
                          )}

                          {enr.status !== 'CANCELLED' && (
                            <button
                              onClick={() => handleCancel(enr.id)}
                              disabled={actionId === enr.id}
                              className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-slate-200 text-slate-600 hover:bg-rose-50 hover:text-rose-600 hover:border-rose-200 text-xs font-semibold"
                            >
                              <XCircle className="w-3.5 h-3.5" />
                              Cancel
                            </button>
                          )}

                          {role === 'ADMIN' && (
                            <button
                              onClick={() => handleDelete(enr.id)}
                              disabled={actionId === enr.id}
                              className="p-1.5 rounded-lg border border-slate-200 text-slate-500 hover:bg-rose-50 hover:text-rose-600"
                              title="Delete Enrollment"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </Layout>
  );
}
