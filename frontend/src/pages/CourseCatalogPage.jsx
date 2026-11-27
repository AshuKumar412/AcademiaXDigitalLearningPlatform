import { useEffect, useState, useCallback } from 'react';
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
  RotateCcw,
} from 'lucide-react';

const DEFAULT_TUITION_FEE = 500;

export default function CourseCatalogPage() {
  const { role, user, profile } = useAuth();
  const navigate = useNavigate();

  const [courses, setCourses] = useState([]);
  const [allInstructors, setAllInstructors] = useState([]);
  const [categories, setCategories] = useState([]);
  const [enrollments, setEnrollments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Server-backed search & filter controls
  const [search, setSearch] = useState('');
  const [instructorFilter, setInstructorFilter] = useState('ALL');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [sortBy, setSortBy] = useState('title');
  const [sortDir, setSortDir] = useState('asc');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  const [selectedCourse, setSelectedCourse] = useState(null);
  const [enrollingId, setEnrollingId] = useState(null);

  // Admin Create/Edit Modal
  const [modalOpen, setModalOpen] = useState(false);
  const [editingCourse, setEditingCourse] = useState(null);
  const [courseForm, setCourseForm] = useState({
    title: '',
    instructorId: '',
    category: '',
    capacity: 30,
    status: 'OPEN',
    enrollmentDeadline: '',
  });
  const [savingCourse, setSavingCourse] = useState(false);

  const loadMetadata = useCallback(async () => {
    try {
      const [allRes, catRes] = await Promise.all([
        courseAPI.getAll(),
        courseAPI.getCategories().catch(() => ({ data: [] })),
      ]);
      const all = Array.isArray(allRes.data) ? allRes.data : [];
      const instSet = new Set(all.map((c) => c.instructor).filter(Boolean));
      setAllInstructors(Array.from(instSet).sort());
      setCategories(Array.isArray(catRes.data) ? catRes.data : []);
      if (role === 'STUDENT') {
        const eRes = await enrollmentAPI.getAll();
        setEnrollments(Array.isArray(eRes.data) ? eRes.data : []);
      }
    } catch {
      // handled in main search call
    }
  }, [role]);

  const loadCourses = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await courseAPI.search({
        q: search.trim() || undefined,
        instructor: instructorFilter !== 'ALL' ? instructorFilter : undefined,
        category: categoryFilter !== 'ALL' ? categoryFilter : undefined,
        availableOnly,
        sortBy,
        sortDir,
        page,
        size: 9,
      });
      setCourses(res.data?.content || []);
      setTotalPages(Math.max(1, res.data?.totalPages || 1));
      setTotalElements(res.data?.totalElements || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load courses.');
    } finally {
      setLoading(false);
    }
  }, [search, instructorFilter, categoryFilter, availableOnly, sortBy, sortDir, page]);

  useEffect(() => {
    loadMetadata();
  }, [loadMetadata]);

  useEffect(() => {
    const timer = setTimeout(() => {
      loadCourses();
    }, 200);
    return () => clearTimeout(timer);
  }, [loadCourses]);

  const clearFilters = () => {
    setSearch('');
    setInstructorFilter('ALL');
    setCategoryFilter('ALL');
    setAvailableOnly(false);
    setSortBy('title');
    setSortDir('asc');
    setPage(0);
  };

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
      toast.success(`Enrollment #${res.data.id} created (PENDING PAYMENT). Proceed to complete tuition.`);
      setSelectedCourse(null);
      await loadMetadata();
      await loadCourses();
      navigate('/payments');
    } catch (err) {
      toast.error(err.response?.data?.message || 'Could not complete enrollment.');
    } finally {
      setEnrollingId(null);
    }
  };

  const openCreateModal = () => {
    setEditingCourse(null);
    setCourseForm({
      title: '',
      instructorId: '',
      category: '',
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
      category: course.category || '',
      capacity: course.capacity || 30,
      status: course.status || 'OPEN',
      enrollmentDeadline: course.enrollmentDeadline ? course.enrollmentDeadline.slice(0, 16) : '',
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
        category: courseForm.category.trim() || null,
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
      await loadMetadata();
      await loadCourses();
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
      loadCourses();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Could not delete course.');
    }
  };

  return (
    <Layout
      title="Course Explorer"
      subtitle="Search, filter, and enroll in verified university courses"
    >
      {/* Smart Search & Filter Bar */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 mb-6 space-y-3 shadow-xs">
        <div className="flex flex-col lg:flex-row gap-3">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder="Search courses by title or instructor..."
              className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/30"
            />
          </div>

          <select
            value={instructorFilter}
            onChange={(e) => {
              setInstructorFilter(e.target.value);
              setPage(0);
            }}
            className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm bg-white text-slate-700"
          >
            <option value="ALL">All Instructors</option>
            {allInstructors.map((inst) => (
              <option key={inst} value={inst}>
                {inst}
              </option>
            ))}
          </select>

          <select
            value={categoryFilter}
            onChange={(e) => {
              setCategoryFilter(e.target.value);
              setPage(0);
            }}
            className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm bg-white text-slate-700"
          >
            <option value="ALL">All Categories</option>
            {categories.map((cat) => (
              <option key={cat} value={cat}>
                {cat}
              </option>
            ))}
          </select>

          <select
            value={`${sortBy}:${sortDir}`}
            onChange={(e) => {
              const [field, dir] = e.target.value.split(':');
              setSortBy(field);
              setSortDir(dir);
              setPage(0);
            }}
            className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm bg-white text-slate-700"
          >
            <option value="title:asc">Title (A → Z)</option>
            <option value="title:desc">Title (Z → A)</option>
            <option value="capacity:desc">Highest Capacity</option>
            <option value="instructor:asc">Instructor (A → Z)</option>
          </select>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
          <div className="flex items-center gap-4">
            <label className="inline-flex items-center gap-2 text-xs font-medium text-slate-600 cursor-pointer">
              <input
                type="checkbox"
                checked={availableOnly}
                onChange={(e) => {
                  setAvailableOnly(e.target.checked);
                  setPage(0);
                }}
                className="rounded border-slate-300 text-indigo-600"
              />
              Available seats only
            </label>
            <button
              type="button"
              onClick={clearFilters}
              className="inline-flex items-center gap-1 text-xs font-semibold text-slate-500 hover:text-indigo-600"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Clear Filters
            </button>
          </div>

          <div className="flex items-center gap-3">
            <span className="text-xs text-slate-500">{totalElements} course(s) found</span>
            {role === 'ADMIN' && (
              <button
                onClick={openCreateModal}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-semibold"
              >
                <Plus className="w-4 h-4" />
                Add Course
              </button>
            )}
          </div>
        </div>
      </div>

      {error && (
        <div className="mb-6">
          <ErrorState message={error} onRetry={loadCourses} />
        </div>
      )}

      {loading ? (
        <SkeletonCards count={6} />
      ) : courses.length === 0 ? (
        <EmptyState
          title="No courses match your search"
          description="Try adjusting your search query, instructor, or category filter."
          action={
            <button
              onClick={clearFilters}
              className="px-4 py-2 rounded-xl bg-indigo-600 text-white text-xs font-semibold hover:bg-indigo-700"
            >
              Reset Filters
            </button>
          }
        />
      ) : (
        <>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {courses.map((course) => {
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
                        {course.category || `Course #${course.id}`}
                      </span>
                      <StatusBadge status={course.status} />
                    </div>

                    <h3 className="text-lg font-bold text-slate-900 leading-snug">
                      {course.title}
                    </h3>
                    <p className="text-sm text-slate-500 mt-1">
                      Instructor:{' '}
                      <span className="font-medium text-slate-700">
                        {course.instructor || 'TBA'}
                      </span>
                    </p>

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
                        <span
                          className={
                            deadlinePassed ? 'text-rose-600 font-semibold' : 'font-medium'
                          }
                        >
                          {course.enrollmentDeadline
                            ? new Date(course.enrollmentDeadline).toLocaleDateString()
                            : 'Open'}
                        </span>
                      </div>
                    </div>
                  </div>

                  <div className="mt-5 pt-4 border-t border-slate-100 flex items-center gap-2">
                    <button
                      onClick={() => setSelectedCourse(course)}
                      className="flex-1 py-2 px-3 rounded-xl border border-slate-200 text-slate-700 hover:bg-slate-50 text-xs font-semibold transition-colors"
                    >
                      Details
                    </button>

                    {role === 'STUDENT' &&
                      (existing ? (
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
                      ))}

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

          {totalPages > 1 && (
            <div className="mt-8 flex items-center justify-center gap-3">
              <button
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
                className="px-4 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold disabled:opacity-40"
              >
                Previous
              </button>
              <span className="text-xs font-medium text-slate-600">
                Page {page + 1} of {totalPages}
              </span>
              <button
                onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                disabled={page + 1 >= totalPages}
                className="px-4 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold disabled:opacity-40"
              >
                Next
              </button>
            </div>
          )}
        </>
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
                <p className="text-xs text-slate-500">Category</p>
                <p className="font-bold text-slate-900">
                  {selectedCourse.category || 'General'}
                </p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Available Seats</p>
                <p className="font-bold text-emerald-600">
                  {selectedCourse.availableSeats} / {selectedCourse.capacity}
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
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                    Instructor ID
                  </label>
                  <input
                    type="text"
                    value={courseForm.instructorId}
                    onChange={(e) =>
                      setCourseForm({ ...courseForm, instructorId: e.target.value })
                    }
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                    required
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold uppercase text-slate-600 mb-1">
                    Category
                  </label>
                  <input
                    type="text"
                    value={courseForm.category}
                    onChange={(e) =>
                      setCourseForm({ ...courseForm, category: e.target.value })
                    }
                    placeholder="e.g. Computer Science"
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  />
                </div>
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
