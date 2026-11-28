import { useEffect, useState, useCallback } from 'react';
import Layout from '../components/Layout';
import { StatCard, StatusBadge, SkeletonCards, SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { courseAPI, enrollmentAPI } from '../services/api';
import toast from 'react-hot-toast';
import { BookOpen, Users, TrendingUp, Award, Plus, Send, X } from 'lucide-react';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid } from 'recharts';

export default function InstructorDashboard() {
  const { user, profile } = useAuth();
  const [courses, setCourses] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    title: '',
    category: '',
    price: 0,
    capacity: 30,
    duration: '',
    description: '',
    syllabus: '',
  });

  const instructorIdentifier = profile?.instructorId || profile?.userId || user?.username;

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      let courseList = [];
      if (instructorIdentifier) {
        try {
          const res = await courseAPI.getByInstructor(instructorIdentifier);
          courseList = Array.isArray(res.data) ? res.data : [];
        } catch {
          const allRes = await courseAPI.getAll();
          const all = Array.isArray(allRes.data) ? allRes.data : [];
          courseList = all.filter(
            (c) =>
              c.instructorId === instructorIdentifier ||
              c.instructorId === profile?.userId ||
              c.instructor?.toLowerCase() === profile?.name?.toLowerCase()
          );
        }
      }
      setCourses(courseList);

      try {
        const enrRes = await enrollmentAPI.getAll();
        const allEnr = Array.isArray(enrRes.data) ? enrRes.data : [];
        const myCourseIds = new Set(courseList.map((c) => c.id));
        setEnrollments(allEnr.filter((e) => myCourseIds.has(e.courseId)));
      } catch {
        setEnrollments([]);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load instructor dashboard.');
    } finally {
      setLoading(false);
    }
  }, [instructorIdentifier, profile?.userId, profile?.name]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreateCourse = async (approvalStatus) => {
    if (!form.title.trim()) {
      toast.error('Course title is required');
      return;
    }
    setSaving(true);
    try {
      await courseAPI.create({
        title: form.title.trim(),
        category: form.category.trim() || undefined,
        price: Number(form.price || 0),
        capacity: Number(form.capacity || 30),
        duration: form.duration.trim() || undefined,
        description: form.description.trim() || undefined,
        syllabus: form.syllabus.trim() || undefined,
        instructorId: instructorIdentifier,
        approvalStatus,
      });
      toast.success(approvalStatus === 'SUBMITTED' ? 'Course submitted for admin review!' : 'Course saved as draft!');
      setCreateOpen(false);
      setForm({ title: '', category: '', price: 0, capacity: 30, duration: '', description: '', syllabus: '' });
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Failed to create course.');
    } finally {
      setSaving(false);
    }
  };

  const handleSubmitForReview = async (id) => {
    try {
      await courseAPI.submit(id);
      toast.success('Course submitted for admin review!');
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Failed to submit course.');
    }
  };

  const totalEnrolled = courses.reduce((sum, c) => sum + (c.enrolledCount || 0), 0);
  const totalCapacity = courses.reduce((sum, c) => sum + (c.capacity || 0), 0);
  const fillRate = totalCapacity > 0 ? Math.round((totalEnrolled / totalCapacity) * 100) : 0;

  const chartData = courses.map((c) => ({
    name: c.title?.length > 18 ? c.title.slice(0, 18) + '…' : c.title,
    Enrolled: c.enrolledCount,
    Available: c.availableSeats,
  }));

  return (
    <Layout
      title={`Instructor Hub — ${profile?.name || user?.username}`}
      subtitle={`Instructor ID: ${instructorIdentifier || 'N/A'} • Assigned Courses & Enrollment Metrics`}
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
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5">
            <StatCard
              title="Assigned Courses"
              value={courses.length}
              subtitle="Active teaching load"
              icon={BookOpen}
              accent="indigo"
            />
            <StatCard
              title="Enrolled Students"
              value={totalEnrolled}
              subtitle="Across assigned courses"
              icon={Users}
              accent="emerald"
            />
            <StatCard
              title="Total Capacity"
              value={totalCapacity}
              subtitle="Combined seat allocation"
              icon={Award}
              accent="sky"
            />
            <StatCard
              title="Seat Fill Rate"
              value={`${fillRate}%`}
              subtitle="Overall course utilization"
              icon={TrendingUp}
              accent="amber"
            />
          </div>

          {courses.length > 0 && (
            <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <h2 className="text-base font-bold text-slate-900 mb-4">
                Enrollment vs Available Capacity
              </h2>
              <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={chartData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="Enrolled" fill="#4f46e5" radius={[6, 6, 0, 0]} />
                    <Bar dataKey="Available" fill="#cbd5e1" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>
          )}

          {/* Assigned Courses Table */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">My Courses</h2>
              <button
                onClick={() => setCreateOpen(true)}
                className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold transition-colors"
              >
                <Plus className="w-4 h-4" /> Create Course
              </button>
            </div>
            {courses.length === 0 ? (
              <div className="p-6">
                <EmptyState
                  title="No courses assigned"
                  description="Courses created with your Instructor ID will appear here."
                />
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      <th className="px-6 py-3.5">Course ID</th>
                      <th className="px-6 py-3.5">Title</th>
                      <th className="px-6 py-3.5">Enrolled</th>
                      <th className="px-6 py-3.5">Available</th>
                      <th className="px-6 py-3.5">Approval</th>
                      <th className="px-6 py-3.5">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {courses.map((c) => (
                      <tr key={c.id} className="hover:bg-slate-50/70">
                        <td className="px-6 py-4 font-mono text-xs text-slate-500">#{c.id}</td>
                        <td className="px-6 py-4">
                          <div className="font-semibold text-slate-900">{c.title}</div>
                          {c.approvalStatus === 'REJECTED' && c.rejectionReason && (
                            <p className="text-xs text-red-600 mt-0.5">Reason: {c.rejectionReason}</p>
                          )}
                        </td>
                        <td className="px-6 py-4 text-slate-700">
                          {c.enrolledCount} / {c.capacity}
                        </td>
                        <td className="px-6 py-4 font-semibold text-emerald-600">
                          {c.availableSeats}
                        </td>
                        <td className="px-6 py-4">
                          <StatusBadge status={c.approvalStatus || c.status} />
                        </td>
                        <td className="px-6 py-4">
                          {['DRAFT', 'REJECTED'].includes(c.approvalStatus) && (
                            <button
                              onClick={() => handleSubmitForReview(c.id)}
                              className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-indigo-50 hover:bg-indigo-100 text-indigo-700 text-xs font-semibold"
                            >
                              <Send className="w-3 h-3" /> Submit
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* Enrolled Students List */}
          {enrollments.length > 0 && (
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
              <div className="px-6 py-5 border-b border-slate-100">
                <h2 className="text-base font-bold text-slate-900">Enrolled Students</h2>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-100 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      <th className="px-6 py-3.5">Enrollment ID</th>
                      <th className="px-6 py-3.5">Student ID</th>
                      <th className="px-6 py-3.5">Course ID</th>
                      <th className="px-6 py-3.5">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {enrollments.map((e) => (
                      <tr key={e.id}>
                        <td className="px-6 py-4 font-mono text-xs text-slate-500">#{e.id}</td>
                        <td className="px-6 py-4 font-semibold text-slate-900">{e.studentId}</td>
                        <td className="px-6 py-4 text-slate-600">Course #{e.courseId}</td>
                        <td className="px-6 py-4">
                          <StatusBadge status={e.status} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Create Course Modal */}
      {createOpen && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-xl max-h-[90vh] overflow-y-auto">
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-lg font-bold text-slate-900">Create New Course</h3>
              <button onClick={() => setCreateOpen(false)} className="p-2 rounded-xl text-slate-400 hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="space-y-4">
              <div>
                <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Title</label>
                <input
                  type="text"
                  value={form.title}
                  onChange={(e) => setForm({ ...form, title: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  placeholder="e.g. Cloud Native Architecture"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Category</label>
                  <input
                    type="text"
                    value={form.category}
                    onChange={(e) => setForm({ ...form, category: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                    placeholder="Computer Science"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Duration</label>
                  <input
                    type="text"
                    value={form.duration}
                    onChange={(e) => setForm({ ...form, duration: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                    placeholder="12 weeks"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Tuition Fee (₹)</label>
                  <input
                    type="number"
                    min="0"
                    value={form.price}
                    onChange={(e) => setForm({ ...form, price: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Seat Capacity</label>
                  <input
                    type="number"
                    min="1"
                    value={form.capacity}
                    onChange={(e) => setForm({ ...form, capacity: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Description</label>
                <textarea
                  rows={2}
                  value={form.description}
                  onChange={(e) => setForm({ ...form, description: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  placeholder="Course overview and learning outcomes"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">Syllabus</label>
                <textarea
                  rows={3}
                  value={form.syllabus}
                  onChange={(e) => setForm({ ...form, syllabus: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  placeholder="Week 1: Foundations..."
                />
              </div>
              <div className="pt-2 flex justify-end gap-2">
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => handleCreateCourse('DRAFT')}
                  className="px-4 py-2.5 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Save Draft
                </button>
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => handleCreateCourse('SUBMITTED')}
                  className="px-5 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white text-sm font-semibold"
                >
                  {saving ? 'Saving...' : 'Submit for Review'}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </Layout>
  );
}
