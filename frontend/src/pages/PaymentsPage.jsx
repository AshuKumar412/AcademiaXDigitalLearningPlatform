import { useEffect, useState, useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatusBadge, SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { paymentAPI, enrollmentAPI, courseAPI } from '../services/api';
import toast from 'react-hot-toast';
import {
  CreditCard,
  Search,
  CheckCircle2,
  XCircle,
  RefreshCw,
  Printer,
  X,
} from 'lucide-react';

const DEFAULT_TUITION_FEE = 500;

export default function PaymentsPage() {
  const { role } = useAuth();
  const [searchParams] = useSearchParams();
  const preselectedEnrollmentId = searchParams.get('enrollmentId');

  const [payments, setPayments] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [courses, setCourses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [processingId, setProcessingId] = useState(null);
  const [paymentMethod, setPaymentMethod] = useState('CARD');
  const [receiptPayment, setReceiptPayment] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [enrRes, crsRes] = await Promise.all([
        enrollmentAPI.getAll(),
        courseAPI.getAll(),
      ]);
      const enrList = Array.isArray(enrRes.data) ? enrRes.data : [];
      setEnrollments(enrList);
      setCourses(Array.isArray(crsRes.data) ? crsRes.data : []);

      if (role === 'ADMIN') {
        const payRes = await paymentAPI.getAll();
        setPayments(Array.isArray(payRes.data) ? payRes.data : []);
      } else {
        // Students fetch payment records per enrollment
        const payList = (
          await Promise.all(
            enrList.map((e) =>
              paymentAPI
                .getByEnrollment(e.id)
                .then((r) => r.data)
                .catch(() => null)
            )
          )
        ).filter(Boolean);
        setPayments(payList);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load payment records.');
    } finally {
      setLoading(false);
    }
  }, [role]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const enrollmentMap = useMemo(
    () => new Map(enrollments.map((e) => [e.id, e])),
    [enrollments]
  );
  const courseMap = useMemo(
    () => new Map(courses.map((c) => [c.id, c])),
    [courses]
  );

  // Enrollments needing payment (PENDING_PAYMENT or PAYMENT_FAILED without a SUCCESS payment)
  const payableEnrollments = useMemo(() => {
    const paidEnrollmentIds = new Set(
      payments
        .filter((p) => p.paymentStatus === 'SUCCESS' || p.paymentStatus === 'PAID')
        .map((p) => p.enrollmentId)
    );
    return enrollments.filter(
      (e) =>
        (e.status === 'PENDING_PAYMENT' || e.status === 'PAYMENT_FAILED') &&
        !paidEnrollmentIds.has(e.id)
    );
  }, [enrollments, payments]);

  const filteredPayments = useMemo(() => {
    return payments.filter((p) => {
      const enr = enrollmentMap.get(p.enrollmentId);
      const crs = enr ? courseMap.get(enr.courseId) : null;
      const matchesStatus =
        statusFilter === 'ALL' ||
        (p.paymentStatus || '').toUpperCase() === statusFilter;
      const q = search.trim().toLowerCase();
      const matchesSearch =
        !q ||
        String(p.id).includes(q) ||
        String(p.enrollmentId).includes(q) ||
        (p.transactionId || '').toLowerCase().includes(q) ||
        (enr?.studentId || '').toLowerCase().includes(q) ||
        (crs?.title || '').toLowerCase().includes(q);
      return matchesStatus && matchesSearch;
    });
  }, [payments, statusFilter, search, enrollmentMap, courseMap]);

  const handlePayEnrollment = async (enrollment) => {
    setProcessingId(enrollment.id);
    try {
      const idempotencyKey = `PAY-${enrollment.id}-${enrollment.idempotencyKey || Date.now()}`;
      const res = await paymentAPI.create({
        enrollmentId: enrollment.id,
        amount: DEFAULT_TUITION_FEE,
        paymentMethod,
        idempotencyKey,
      });
      if (res.data.paymentStatus === 'SUCCESS') {
        toast.success(`Payment #${res.data.id} succeeded! Transaction: ${res.data.transactionId}`);
      } else {
        toast.error(`Payment status: ${res.data.paymentStatus}`);
      }
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Payment submission failed.');
    } finally {
      setProcessingId(null);
    }
  };

  const handleAdminStatusUpdate = async (payment, newStatus) => {
    setProcessingId(payment.id);
    try {
      await paymentAPI.update(payment.id, { paymentStatus: newStatus });
      toast.success(`Payment #${payment.id} updated to ${newStatus}`);
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Failed to update payment status.');
    } finally {
      setProcessingId(null);
    }
  };

  const handleReconcile = async (enrollmentId) => {
    setProcessingId(enrollmentId);
    try {
      const res = await paymentAPI.reconcile(enrollmentId);
      toast.success(`Payment reconciled: ${res.data.paymentStatus}`);
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Reconciliation failed.');
    } finally {
      setProcessingId(null);
    }
  };

  return (
    <Layout
      title={role === 'ADMIN' ? 'Payment Monitoring' : 'Tuition Payments'}
      subtitle="View tuition fee settlements, transaction references, and payment history"
    >
      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadData} />
        </div>
      )}

      {/* Pending Tuition Section for Students */}
      {role === 'STUDENT' && payableEnrollments.length > 0 && (
        <div className="mb-8 bg-white rounded-2xl border border-indigo-200 shadow-xs overflow-hidden">
          <div className="px-6 py-4 bg-indigo-50/70 border-b border-indigo-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-bold text-slate-900">Pending Tuition Payments</h2>
              <p className="text-xs text-slate-600">
                Complete tuition payment to finalize your course enrollment
              </p>
            </div>
            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold text-slate-600">Method:</span>
              <select
                value={paymentMethod}
                onChange={(e) => setPaymentMethod(e.target.value)}
                className="px-3 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-800"
              >
                <option value="CARD">CARD</option>
                <option value="UPI">UPI</option>
                <option value="NET_BANKING">NET BANKING</option>
              </select>
            </div>
          </div>
          <div className="divide-y divide-slate-100">
            {payableEnrollments.map((enr) => {
              const crs = courseMap.get(enr.courseId);
              const isHighlighted = String(enr.id) === preselectedEnrollmentId;
              return (
                <div
                  key={enr.id}
                  className={`p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${
                    isHighlighted ? 'bg-indigo-50/40' : ''
                  }`}
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-mono text-xs text-slate-500">Enrollment #{enr.id}</span>
                      <StatusBadge status={enr.status} />
                    </div>
                    <p className="font-bold text-slate-900 mt-1">
                      {crs ? crs.title : `Course #${enr.courseId}`}
                    </p>
                    <p className="text-xs text-slate-500 mt-0.5">
                      Tuition Fee: <strong className="text-slate-900">₹{DEFAULT_TUITION_FEE}.00</strong>
                    </p>
                  </div>
                  <button
                    onClick={() => handlePayEnrollment(enr)}
                    disabled={processingId === enr.id}
                    className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white text-sm font-semibold transition-colors shrink-0"
                  >
                    <CreditCard className="w-4 h-4" />
                    {processingId === enr.id
                      ? 'Processing...'
                      : enr.status === 'PAYMENT_FAILED'
                      ? 'Retry Payment'
                      : `Pay ₹${DEFAULT_TUITION_FEE}.00`}
                  </button>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Search & Status Filter */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 mb-6 flex flex-col sm:flex-row gap-3 shadow-xs">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by payment ID, enrollment ID, transaction ID, student, or course..."
            className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/30"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="px-4 py-2.5 rounded-xl border border-slate-200 bg-white text-sm text-slate-700"
        >
          <option value="ALL">All Statuses</option>
          <option value="SUCCESS">SUCCESS</option>
          <option value="PENDING">PENDING</option>
          <option value="FAILED">FAILED</option>
          <option value="UNKNOWN">UNKNOWN</option>
        </select>
      </div>

      {/* Payment History Table */}
      {loading ? (
        <SkeletonTable rows={5} />
      ) : filteredPayments.length === 0 ? (
        <EmptyState
          title="No payment transactions found"
          description="Tuition payment transactions will appear here once submitted."
        />
      ) : (
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-slate-50/90 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  <th className="px-6 py-4">Payment ID</th>
                  <th className="px-6 py-4">Enrollment</th>
                  <th className="px-6 py-4">Amount</th>
                  <th className="px-6 py-4">Method</th>
                  <th className="px-6 py-4">Transaction Ref</th>
                  <th className="px-6 py-4">Status</th>
                  <th className="px-6 py-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {filteredPayments.map((p) => {
                  const enr = enrollmentMap.get(p.enrollmentId);
                  const crs = enr ? courseMap.get(enr.courseId) : null;
                  return (
                    <tr key={p.id} className="hover:bg-slate-50/60 transition-colors">
                      <td className="px-6 py-4 font-mono text-xs text-slate-600">#{p.id}</td>
                      <td className="px-6 py-4">
                        <p className="font-semibold text-slate-900">
                          {crs ? crs.title : `Enrollment #${p.enrollmentId}`}
                        </p>
                        <p className="text-xs text-slate-500">
                          Enr #{p.enrollmentId}
                          {enr?.studentId ? ` • Student ${enr.studentId}` : ''}
                        </p>
                      </td>
                      <td className="px-6 py-4 font-bold text-slate-900">
                        ₹{Number(p.amount || 0).toFixed(2)}
                      </td>
                      <td className="px-6 py-4 text-xs font-medium text-slate-600">
                        {p.paymentMethod || 'CARD'}
                      </td>
                      <td className="px-6 py-4 font-mono text-xs text-slate-500">
                        {p.transactionId || '—'}
                      </td>
                      <td className="px-6 py-4">
                        <StatusBadge status={p.paymentStatus} />
                      </td>
                      <td className="px-6 py-4 text-right">
                        <div className="inline-flex items-center gap-2">
                          <button
                            onClick={() => setReceiptPayment({ ...p, courseTitle: crs?.title, studentId: enr?.studentId })}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-slate-200 text-slate-700 hover:bg-slate-50 text-xs font-semibold"
                            title="View Receipt"
                          >
                            <Printer className="w-3.5 h-3.5" />
                            Receipt
                          </button>

                          {role === 'ADMIN' && p.paymentStatus !== 'SUCCESS' && (
                            <>
                              <button
                                onClick={() => handleAdminStatusUpdate(p, 'SUCCESS')}
                                disabled={processingId === p.id}
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-emerald-600 text-white hover:bg-emerald-700 text-xs font-semibold"
                              >
                                <CheckCircle2 className="w-3.5 h-3.5" />
                                Approve
                              </button>
                              <button
                                onClick={() => handleAdminStatusUpdate(p, 'FAILED')}
                                disabled={processingId === p.id}
                                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-rose-600 text-white hover:bg-rose-700 text-xs font-semibold"
                              >
                                <XCircle className="w-3.5 h-3.5" />
                                Reject
                              </button>
                              <button
                                onClick={() => handleReconcile(p.enrollmentId)}
                                disabled={processingId === p.enrollmentId}
                                className="p-1.5 rounded-lg border border-indigo-200 text-indigo-600 hover:bg-indigo-50"
                                title="Reconcile"
                              >
                                <RefreshCw className="w-3.5 h-3.5" />
                              </button>
                            </>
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

      {/* Printable Fee Receipt Modal */}
      {receiptPayment && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-md w-full p-8 shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-4">
              <div>
                <h3 className="text-lg font-bold text-slate-900">AcademiaX Fee Receipt</h3>
                <p className="text-xs text-slate-500">Official Tuition Payment Record</p>
              </div>
              <button
                onClick={() => setReceiptPayment(null)}
                className="p-2 rounded-xl text-slate-400 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="mt-5 space-y-3 text-sm">
              <div className="flex justify-between">
                <span className="text-slate-500">Payment ID</span>
                <span className="font-mono font-semibold">#{receiptPayment.id}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Transaction Ref</span>
                <span className="font-mono text-xs">{receiptPayment.transactionId || 'N/A'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-500">Enrollment ID</span>
                <span className="font-semibold">#{receiptPayment.enrollmentId}</span>
              </div>
              {receiptPayment.studentId && (
                <div className="flex justify-between">
                  <span className="text-slate-500">Student ID</span>
                  <span className="font-semibold">{receiptPayment.studentId}</span>
                </div>
              )}
              {receiptPayment.courseTitle && (
                <div className="flex justify-between">
                  <span className="text-slate-500">Course</span>
                  <span className="font-semibold text-right">{receiptPayment.courseTitle}</span>
                </div>
              )}
              <div className="flex justify-between">
                <span className="text-slate-500">Payment Method</span>
                <span className="font-semibold">{receiptPayment.paymentMethod || 'CARD'}</span>
              </div>
              <div className="flex justify-between items-center pt-3 border-t border-slate-100">
                <span className="text-slate-500">Status</span>
                <StatusBadge status={receiptPayment.paymentStatus} />
              </div>
              <div className="flex justify-between items-center pt-2">
                <span className="font-bold text-slate-900">Total Amount</span>
                <span className="text-xl font-bold text-indigo-600">
                  ₹{Number(receiptPayment.amount || 0).toFixed(2)}
                </span>
              </div>
            </div>

            <div className="mt-6 flex justify-end gap-3 print:hidden">
              <button
                onClick={() => window.print()}
                className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold"
              >
                <Printer className="w-4 h-4" />
                Print / Save PDF
              </button>
            </div>
          </div>
        </div>
      )}
    </Layout>
  );
}
