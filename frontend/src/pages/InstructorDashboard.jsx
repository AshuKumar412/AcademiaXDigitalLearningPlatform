import { useEffect, useState, useCallback } from 'react';
import Layout from '../components/Layout';
import { StatCard, StatusBadge, SkeletonCards, SkeletonTable, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { courseAPI, enrollmentAPI } from '../services/api';
import { BookOpen, Users, TrendingUp, Award } from 'lucide-react';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid } from 'recharts';

export default function InstructorDashboard() {
  const { user, profile } = useAuth();
  const [courses, setCourses] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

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
            <div className="px-6 py-5 border-b border-slate-100">
              <h2 className="text-base font-bold text-slate-900">Assigned Courses</h2>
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
                      <th className="px-6 py-3.5">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {courses.map((c) => (
                      <tr key={c.id} className="hover:bg-slate-50/70">
                        <td className="px-6 py-4 font-mono text-xs text-slate-500">#{c.id}</td>
                        <td className="px-6 py-4 font-semibold text-slate-900">{c.title}</td>
                        <td className="px-6 py-4 text-slate-700">
                          {c.enrolledCount} / {c.capacity}
                        </td>
                        <td className="px-6 py-4 font-semibold text-emerald-600">
                          {c.availableSeats}
                        </td>
                        <td className="px-6 py-4">
                          <StatusBadge status={c.status} />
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
    </Layout>
  );
}
