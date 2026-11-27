import { useEffect, useState, useCallback, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import Layout from '../components/Layout';
import { StatusBadge, SkeletonCards, EmptyState, ErrorState } from '../components/UI';
import { useAuth } from '../context/AuthContext';
import { courseAPI, enrollmentAPI } from '../services/api';
import toast from 'react-hot-toast';
import {
  Search,
  Users,
  Calendar,
  BookOpen,
  Plus,
  Edit3,
  Trash2,
  X,
  IndianRupee,
  CheckCircle,
} from 'lucide-react';

const DEFAULT_TUITION_FEE = 500;

export default function CourseCatalogPage() {
  const { role, user, profile } = useAuth();
  const navigate = useNavigate();

  const [courses, setCourses] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [search, setSearch] = useState('');
  const [instructorFilter, setInstructorFilter] = useState('ALL');
  const [selectedCourse, setSelectedCourse] = useState(null);
  const [enrollingId, setEnrollingId] = useState(null);

  // Admin Create/Edit Modal
  const [modalOpen, setModalOpen] = useState(false);
  const [editingCourse, setEditingCourse] = useState(null);
  const [courseForm, setCourseForm] = useState({
    title: '',
    instructorId: '',
    capacity: 30,
    status: 'OPEN',
    enrollmentDeadline: '',
  });
  const [savingCourse, setSavingCourse] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const requests = [courseAPI.getAll()];
      if (role === 'STUDENT') {
        requests.push(enrollmentAPI.getAll());
      }
      const [cRes, eRes] = await Promise.all(requests);
      setCourses(Array.isArray(cRes.data) ? cRes.data : []);
      if (eRes) {
        setEnrollments(Array.isArray(eRes.data) ? eRes.data : []);
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load course catalog.');
    } finally {
      setLoading(false);
    }
  }, [role]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const instructors = useMemo(() => {
    const set = new Set(courses.map((c) => c.instructor).filter(Boolean));
    return Array.from(set).sort();
  }, [courses]);

  const filteredCourses = useMemo(() => {
    return courses.filter((c) => {
      const matchesSearch =
        !search.trim() ||
        c.title?.toLowerCase().includes(search.toLowerCase()) ||
        c.instructor?.toLowerCase().includes(search.toLowerCase());
      const matchesInstructor =
        instructorFilter === 'ALL' || c.instructor === instructorFilter;
      return matchesSearch && matchesInstructor;
    });
  }, [courses, search, instructorFilter]);

  const getExistingEnrollment = (courseId) =>
    enrollments.find(
      (e) =>
        e.courseId === courseId &&
        ['ENROLLED', 'COMPLETED', 'PENDING_PAYMENT'].includes(e.status?.toUpperCase())
    );

  const handleEnroll = async (course) => {
    const existing = getExistingEnrollment(course.id);
    if (existing) {
      toast.error(`You already have a ${existing.status.replace(/_/g, ' ')} record for this course.`);
      return;
    }

    if (course.status === 'CLOSED') {
      toast.error('Enrollment for this course is currently closed.');
      return;
    }

    if (course.availableSeats <= 0) {
      toast.error('This course has reached full capacity.');
      return;
    }

    if (course.enrollmentDeadline && new Date(course.enrollmentDeadline) < new Date()) {
      toast.error('The enrollment deadline for this course has passed.');
      return;
    }

    setEnrollingId(course.id);
    try {
      const studentId = profile?.studentId || profile?.userId || user?.username;
      const res = await enrollmentAPI.create({
        studentId,
        courseId: course.id,
        autoPay: false,
      });
      toast.success(
        `Enrollment #${res.data.id} created (PENDING PAYMENT). Proceed to complete tuition.`
      );
      setSelectedCourse(null);
      await loadData();
      navigate('/payments');
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        err.response?.data?.error ||
        'Could not complete enrollment.';
      toast.error(msg);
    } finally {
      setEnrollingId(null);
    }
  };

  const openCreateModal = () => {
    setEditingCourse(null);
    setCourseForm({
      title: '',
      instructorId: '',
      capacity: 30,
      status: 'OPEN',
      enrollmentDeadline: '',
    });
    setModalOpen(true);
  };

  const openEditModal = (course) => {
    setEditingCourse(course);
    setCourseForm({
      title: course.title || '',
      instructorId: course.instructorId || '',
      capacity: course.capacity || 30,
      status: course.status || 'OPEN',
      enrollmentDeadline: course.enrollmentDeadline
        ? course.enrollmentDeadline.slice(0, 16)
        : '',
    });
    setModalOpen(true);
  };

  const handleSaveCourse = async (e) => {
    e.preventDefault();
    if (!courseForm.title.trim() || !courseForm.instructorId.trim()) {
      toast.error('Course title and Instructor ID are required.');
      return;
    }
    setSavingCourse(true);
    try {
      const payload = {
        title: courseForm.title.trim(),
        instructorId: courseForm.instructorId.trim(),
        capacity: Number(courseForm.capacity),
        status: courseForm.status,
        enrollmentDeadline: courseForm.enrollmentDeadline || null,
      };
      if (editingCourse) {
        await courseAPI.update(editingCourse.id, payload);
        toast.success('Course updated successfully.');
      } else {
        await courseAPI.create(payload);
        toast.success('Course created successfully.');
      }
      setModalOpen(false);
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Failed to save course.');
    } finally {
      setSavingCourse(false);
    }
  };

  const handleDeleteCourse = async (id) => {
    if (!window.confirm('Delete this course permanently?')) return;
    try {
      await courseAPI.delete(id);
      toast.success('Course deleted.');
      loadData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Could not delete course.');
    }
  };

  return (
    <Layout
      title="Course Catalog"
      subtitle="Browse available courses, seat availability, tuition fees, and deadlines"
    >
      {/* Filters Bar */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 mb-6 flex flex-col md:flex-row gap-3 items-stretch md:items-center justify-between shadow-xs">
        <div className="flex flex-col sm:flex-row gap-3 flex-1">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by course title or instructor..."
              className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/30 focus:border-indigo-500"
            />
          </div>
          <select
            value={instructorFilter}
            onChange={(e) => setInstructorFilter(e.target.value)}
            className="px-4 py-2.5 rounded-xl border border-slate-200 text-sm bg-white text-slate-700 focus:outline-none focus:ring-2 focus:ring-indigo-500/30"
          >
            <option value="ALL">All Instructors</option>
            {instructors.map((inst) => (
              <option key={inst} value={inst}>
                {inst}
              </option>
            ))}
          </select>
        </div>

        {role === 'ADMIN' && (
          <button
            onClick={openCreateModal}
            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold transition-colors"
          >
            <Plus className="w-4 h-4" />
            Add Course
          </button>
        )}
      </div>

      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadData} />
        </div>
      )}

      {loading ? (
        <SkeletonCards count={6} />
      ) : filteredCourses.length === 0 ? (
        <EmptyState
          title="No courses match your filters"
          description="Try clearing your search query or selecting a different instructor."
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {filteredCourses.map((course) => {
            const existing = role === 'STUDENT' ? getExistingEnrollment(course.id) : null;
            const deadlinePassed =
              course.enrollmentDeadline && new Date(course.enrollmentDeadline) < new Date();
            const isFull = course.availableSeats <= 0;
            const seatsPct =
              course.capacity > 0
                ? Math.min(100, Math.round((course.enrolledCount / course.capacity) * 100))
                : 0;

            return (
              <div
                key={course.id}
                className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs hover:shadow-md transition-all flex flex-col justify-between"
              >
                <div>
                  <div className="flex items-start justify-between gap-2 mb-3">
                    <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-indigo-600 bg-indigo-50 px-2.5 py-1 rounded-lg">
                      <BookOpen className="w-3.5 h-3.5" />
                      Course #{course.id}
                    </span>
                    <StatusBadge status={course.status} />
                  </div>

                  <h3 className="text-lg font-bold text-slate-900 leading-snug">
                    {course.title}
                  </h3>
                  <p className="text-sm text-slate-500 mt-1">
                    Instructor: <span className="font-medium text-slate-700">{course.instructor || 'TBA'}</span>
                  </p>

                  {/* Seat Capacity Bar */}
                  <div className="mt-5">
                    <div className="flex items-center justify-between text-xs mb-1.5">
                      <span className="text-slate-500 flex items-center gap-1">
                        <Users className="w-3.5 h-3.5" />
                        Seats: {course.enrolledCount} / {course.capacity}
                      </span>
                      <span
                        className={`font-semibold ${
                          isFull ? 'text-rose-600' : 'text-emerald-600'
                        }`}
                      >
                        {course.availableSeats} available
                      </span>
                    </div>
                    <div className="w-full h-2 bg-slate-100 rounded-full overflow-hidden">
                      <div
                        className={`h-full rounded-full transition-all ${
                          isFull ? 'bg-rose-500' : 'bg-indigo-600'
                        }`}
                        style={{ width: `${seatsPct}%` }}
                      />
                    </div>
                  </div>

                  {/* Fee & Deadline */}
                  <div className="mt-4 pt-4 border-t border-slate-100 space-y-2 text-xs text-slate-600">
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-1.5 text-slate-500">
                        <IndianRupee className="w-3.5 h-3.5" />
                        Tuition Fee
                      </span>
                      <span className="font-bold text-slate-900 text-sm">
                        ₹{DEFAULT_TUITION_FEE}.00
                      </span>
                    </div>
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-1.5 text-slate-500">
                        <Calendar className="w-3.5 h-3.5" />
                        Deadline
                      </span>
                      <span className={deadlinePassed ? 'text-rose-600 font-semibold' : 'font-medium'}>
                        {course.enrollmentDeadline
                          ? new Date(course.enrollmentDeadline).toLocaleDateString()
                          : 'No deadline'}
                      </span>
                    </div>
                  </div>
                </div>

                {/* Actions */}
                <div className="mt-5 pt-4 border-t border-slate-100 flex items-center gap-2">
                  <button
                    onClick={() => setSelectedCourse(course)}
                    className="flex-1 py-2 px-3 rounded-xl border border-slate-200 text-slate-700 hover:bg-slate-50 text-xs font-semibold transition-colors"
                  >
                    Details
                  </button>

                  {role === 'STUDENT' && (
                    existing ? (
                      <span className="flex-1 py-2 px-3 rounded-xl bg-emerald-50 text-emerald-700 text-xs font-semibold text-center flex items-center justify-center gap-1">
                        <CheckCircle className="w-3.5 h-3.5" />
                        {existing.status === 'PENDING_PAYMENT' ? 'Pending Pay' : 'Enrolled'}
                      </span>
                    ) : (
                      <button
                        onClick={() => handleEnroll(course)}
                        disabled={
                          enrollingId === course.id ||
                          course.status === 'CLOSED' ||
                          isFull ||
                          deadlinePassed
                        }
                        className="flex-1 py-2 px-3 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:bg-slate-200 disabled:text-slate-500 text-white text-xs font-semibold transition-colors"
                      >
                        {enrollingId === course.id
                          ? 'Enrolling...'
                          : isFull
                          ? 'Full'
                          : deadlinePassed
                          ? 'Expired'
                          : course.status === 'CLOSED'
                          ? 'Closed'
                          : 'Enroll'}
                      </button>
                    )
                  )}

                  {role === 'ADMIN' && (
                    <>
                      <button
                        onClick={() => openEditModal(course)}
                        className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-indigo-50 hover:text-indigo-600"
                        title="Edit Course"
                      >
                        <Edit3 className="w-4 h-4" />
                      </button>
                      <button
                        onClick={() => handleDeleteCourse(course.id)}
                        className="p-2 rounded-xl border border-slate-200 text-slate-600 hover:bg-rose-50 hover:text-rose-600"
                        title="Delete Course"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Course Details Modal */}
      {selectedCourse && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-6 sm:p-8 shadow-2xl">
            <div className="flex items-start justify-between gap-4">
              <div>
                <StatusBadge status={selectedCourse.status} />
                <h3 className="text-xl font-bold text-slate-900 mt-2">
                  {selectedCourse.title}
                </h3>
                <p className="text-sm text-slate-500 mt-1">
                  Taught by {selectedCourse.instructor} ({selectedCourse.instructorId})
                </p>
              </div>
              <button
                onClick={() => setSelectedCourse(null)}
                className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="mt-6 grid grid-cols-2 gap-4 bg-slate-50 rounded-2xl p-4 text-sm">
              <div>
                <p className="text-xs text-slate-500">Total Capacity</p>
                <p className="font-bold text-slate-900">{selectedCourse.capacity} seats</p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Available Seats</p>
                <p className="font-bold text-emerald-600">
                  {selectedCourse.availableSeats} seats
                </p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Standard Tuition Fee</p>
                <p className="font-bold text-slate-900">₹{DEFAULT_TUITION_FEE}.00</p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Enrollment Deadline</p>
                <p className="font-bold text-slate-900">
                  {selectedCourse.enrollmentDeadline
                    ? new Date(selectedCourse.enrollmentDeadline).toLocaleString()
                    : 'Open'}
                </p>
              </div>
            </div>

            <div className="mt-6 flex justify-end gap-3">
              <button
                onClick={() => setSelectedCourse(null)}
                className="px-4 py-2.5 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                Close
              </button>
              {role === 'STUDENT' && !getExistingEnrollment(selectedCourse.id) && (
                <button
                  onClick={() => handleEnroll(selectedCourse)}
                  disabled={
                    enrollingId === selectedCourse.id ||
                    selectedCourse.status === 'CLOSED' ||
                    selectedCourse.availableSeats <= 0
                  }
                  className="px-5 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white text-sm font-semibold"
                >
                  {enrollingId === selectedCourse.id ? 'Processing...' : 'Register for Course'}
                </button>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Admin Create/Edit Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-6 sm:p-8 shadow-2xl">
            <div className="flex items-center justify-between mb-6">
              <h3 className="text-xl font-bold text-slate-900">
                {editingCourse ? 'Edit Course' : 'Create New Course'}
              </h3>
              <button
                onClick={() => setModalOpen(false)}
                className="p-2 rounded-xl text-slate-400 hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleSaveCourse} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                  Course Title
                </label>
                <input
                  type="text"
                  value={courseForm.title}
                  onChange={(e) => setCourseForm({ ...courseForm, title: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  placeholder="e.g. Distributed Systems"
                  required
                />
              </div>

              <div>
                <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                  Instructor ID (verified via User Service)
                </label>
                <input
                  type="text"
                  value={courseForm.instructorId}
                  onChange={(e) =>
                    setCourseForm({ ...courseForm, instructorId: e.target.value })
                  }
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  placeholder="e.g. INS001 or userId"
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                    Capacity
                  </label>
                  <input
                    type="number"
                    min="1"
                    value={courseForm.capacity}
                    onChange={(e) =>
                      setCourseForm({ ...courseForm, capacity: e.target.value })
                    }
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                    required
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                    Status
                  </label>
                  <select
                    value={courseForm.status}
                    onChange={(e) => setCourseForm({ ...courseForm, status: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm bg-white"
                  >
                    <option value="OPEN">OPEN</option>
                    <option value="CLOSED">CLOSED</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                  Enrollment Deadline (optional)
                </label>
                <input
                  type="datetime-local"
                  value={courseForm.enrollmentDeadline}
                  onChange={(e) =>
                    setCourseForm({ ...courseForm, enrollmentDeadline: e.target.value })
                  }
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                />
              </div>

              <div className="pt-4 flex justify-end gap-3">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="px-4 py-2.5 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingCourse}
                  className="px-5 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white text-sm font-semibold"
                >
                  {savingCourse ? 'Saving...' : editingCourse ? 'Update Course' : 'Create Course'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </Layout>
  );
}
