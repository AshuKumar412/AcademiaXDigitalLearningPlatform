import { useEffect, useState, useCallback, useRef } from 'react';
import { useNavigate, Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { courseAPI } from '../services/api';
import toast from 'react-hot-toast';
import {
  Search, Users, Calendar, BookOpen, GraduationCap, Filter,
  ChevronLeft, ChevronRight, X, ArrowRight, TrendingUp, ShoppingCart,
} from 'lucide-react';

const CATEGORY_COLORS = {
  'Computer Science': 'from-blue-500 to-indigo-600',
  'Mathematics': 'from-purple-500 to-pink-600',
  'Business': 'from-amber-500 to-orange-600',
  'Engineering': 'from-teal-500 to-cyan-600',
  'Science': 'from-green-500 to-emerald-600',
  'Arts': 'from-rose-500 to-pink-600',
};

function SkeletonCard() {
  return (
    <div className="bg-white rounded-2xl overflow-hidden shadow-sm border border-slate-100 animate-pulse">
      <div className="h-40 bg-slate-200" />
      <div className="p-4 space-y-3">
        <div className="h-3 bg-slate-200 rounded w-1/3" />
        <div className="h-4 bg-slate-200 rounded w-3/4" />
        <div className="h-3 bg-slate-200 rounded w-1/2" />
        <div className="h-9 bg-slate-200 rounded-xl mt-4" />
      </div>
    </div>
  );
}

function CourseCard({ course }) {
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const { addToCart, isInCart } = useCart();
  const gradient = CATEGORY_COLORS[course.category] || 'from-indigo-500 to-purple-600';
  const isFull = course.availableSeats === 0;
  const isFew = course.availableSeats > 0 && course.availableSeats <= 5;
  const inCart = isInCart(course.id);

  const handleEnroll = () => {
    if (!isAuthenticated) {
      toast('Please sign in to enroll in courses', { icon: '🔐' });
      navigate('/login');
      return;
    }
    // Authenticated users → go to the authenticated catalog
    navigate('/courses');
  };

  return (
    <div className="bg-white rounded-2xl shadow-sm border border-slate-100 overflow-hidden hover:shadow-md transition-all duration-300 hover:-translate-y-0.5 flex flex-col">
      {course.thumbnail ? (
        <img src={course.thumbnail} alt={course.title} className="w-full h-40 object-cover" />
      ) : (
        <div className={`w-full h-40 bg-gradient-to-br ${gradient} flex items-center justify-center`}>
          <BookOpen className="w-12 h-12 text-white/80" />
        </div>
      )}

      <div className="p-5 flex flex-col flex-1">
        {course.category && (
          <span className="inline-block px-2.5 py-0.5 rounded-full text-xs font-semibold bg-indigo-50 text-indigo-700 mb-2 self-start">
            {course.category}
          </span>
        )}

        <h3 className="font-bold text-slate-800 text-sm leading-tight mb-1 line-clamp-2">{course.title}</h3>

        {course.instructor && (
          <p className="text-xs text-slate-500 mb-2 flex items-center gap-1">
            <Users className="w-3 h-3" /> {course.instructor}
          </p>
        )}

        {course.description && (
          <p className="text-xs text-slate-600 line-clamp-2 mb-3">{course.description}</p>
        )}

        {course.enrollmentDeadline && (
          <p className="text-xs text-slate-400 flex items-center gap-1 mb-2">
            <Calendar className="w-3 h-3" />
            Deadline: {new Date(course.enrollmentDeadline).toLocaleDateString('en-IN')}
          </p>
        )}

        <div className="mt-auto space-y-3">
          <div className="flex items-center justify-between text-xs">
            <span className={`font-medium ${isFull ? 'text-red-500' : isFew ? 'text-amber-600' : 'text-green-600'}`}>
              {isFull ? '● Full' : isFew ? `⚡ ${course.availableSeats} seats left` : `✓ ${course.availableSeats} seats available`}
            </span>
            <span className="text-slate-400">{course.capacity} total</span>
          </div>

          <div className="flex items-center justify-between gap-2">
            <span className="font-bold text-slate-800 text-sm">
              {course.price > 0 ? `₹${Number(course.price).toLocaleString('en-IN')}` : (
                <span className="text-green-600">Free</span>
              )}
            </span>
            <div className="flex items-center gap-1.5">
              <button
                onClick={() => (inCart ? navigate('/cart') : addToCart(course.id))}
                disabled={isFull}
                className={`px-2.5 py-1.5 rounded-xl text-xs font-semibold border transition-all flex items-center gap-1 ${
                  isFull
                    ? 'border-slate-100 text-slate-300 cursor-not-allowed'
                    : inCart
                    ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
                    : 'border-slate-200 text-slate-700 hover:bg-slate-50'
                }`}
              >
                <ShoppingCart className="w-3.5 h-3.5" />
                {inCart ? 'In Cart' : 'Add'}
              </button>
              <button
                onClick={handleEnroll}
                disabled={isFull}
                className={`px-3 py-1.5 rounded-xl text-xs font-semibold transition-all ${
                  isFull
                    ? 'bg-slate-100 text-slate-400 cursor-not-allowed'
                    : 'bg-indigo-600 hover:bg-indigo-700 text-white'
                }`}
              >
                {isFull ? 'Full' : 'Enroll'}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default function PublicCourseCatalogPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { isAuthenticated, role } = useAuth();
  const { cart } = useCart();

  const [courses, setCourses] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [search, setSearch] = useState(searchParams.get('q') || '');
  const [debouncedSearch, setDebouncedSearch] = useState(search);
  const [categoryFilter, setCategoryFilter] = useState(searchParams.get('category') || 'ALL');
  const [availableOnly, setAvailableOnly] = useState(false);
  const [sortBy, setSortBy] = useState('title');
  const [sortDir, setSortDir] = useState('asc');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  const debounceRef = useRef(null);

  // Redirect authenticated users to the full catalog
  useEffect(() => {
    if (isAuthenticated) {
      if (role === 'ADMIN') navigate('/admin', { replace: true });
      else if (role === 'INSTRUCTOR') navigate('/instructor', { replace: true });
      else navigate('/courses', { replace: true });
    }
  }, [isAuthenticated, role, navigate]);

  useEffect(() => {
    courseAPI.getCategories().then(r => setCategories(Array.isArray(r.data) ? r.data : [])).catch(() => {});
  }, []);

  useEffect(() => {
    if (debounceRef.current) clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => setDebouncedSearch(search), 300);
    return () => clearTimeout(debounceRef.current);
  }, [search]);

  const loadCourses = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await courseAPI.search({
        q: debouncedSearch.trim() || undefined,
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
    } catch {
      setError('Unable to load courses. Please try again.');
    } finally {
      setLoading(false);
    }
  }, [debouncedSearch, categoryFilter, availableOnly, sortBy, sortDir, page]);

  useEffect(() => { loadCourses(); }, [loadCourses]);

  const clearFilters = () => {
    setSearch('');
    setCategoryFilter('ALL');
    setAvailableOnly(false);
    setSortBy('title');
    setSortDir('asc');
    setPage(0);
  };

  const hasFilters = search || categoryFilter !== 'ALL' || availableOnly;

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Nav */}
      <nav className="fixed top-0 inset-x-0 z-50 bg-white/90 backdrop-blur border-b border-slate-100">
        <div className="max-w-7xl mx-auto px-4 h-16 flex items-center justify-between">
          <Link to="/" className="flex items-center gap-2 font-bold text-xl text-indigo-700">
            <GraduationCap className="w-6 h-6" />
            AcademiaX
          </Link>
          <div className="flex items-center gap-3">
            <Link to="/cart" className="relative p-2 rounded-xl text-slate-600 hover:bg-slate-100 transition-colors" title="Cart">
              <ShoppingCart className="w-5 h-5" />
              {cart.itemCount > 0 && (
                <span className="absolute -top-0.5 -right-0.5 w-4 h-4 rounded-full bg-indigo-600 text-white text-[10px] font-bold flex items-center justify-center">
                  {cart.itemCount}
                </span>
              )}
            </Link>
            <Link to="/login" className="text-sm font-semibold text-slate-700 hover:text-indigo-600">Sign In</Link>
            <Link to="/register/student" className="px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold">
              Get Started
            </Link>
          </div>
        </div>
      </nav>

      <div className="pt-20 max-w-7xl mx-auto px-4 py-8">
        {/* Header */}
        <div className="mb-8">
          <div className="flex items-center gap-2 text-sm text-slate-500 mb-2">
            <Link to="/" className="hover:text-indigo-600">Home</Link>
            <ChevronRight className="w-3 h-3" />
            <span className="text-slate-800 font-medium">Explore Courses</span>
          </div>
          <h1 className="text-3xl font-extrabold text-slate-900 mb-1">Explore Courses</h1>
          <p className="text-slate-500">
            {totalElements > 0 ? `${totalElements} courses available` : 'Browse our full catalogue'}
          </p>
        </div>

        {/* Search + filters */}
        <div className="bg-white rounded-2xl border border-slate-200 p-4 mb-6 flex flex-wrap gap-3 items-center">
          {/* Search */}
          <div className="flex items-center bg-slate-50 rounded-xl px-3 gap-2 flex-1 min-w-0">
            <Search className="w-4 h-4 text-slate-400 shrink-0" />
            <input
              type="text"
              value={search}
              onChange={(e) => { setSearch(e.target.value); setPage(0); }}
              placeholder="Search courses or instructors..."
              className="bg-transparent py-2.5 text-sm outline-none w-full"
            />
            {search && (
              <button onClick={() => setSearch('')} className="text-slate-400 hover:text-slate-600">
                <X className="w-4 h-4" />
              </button>
            )}
          </div>

          {/* Category */}
          <select
            value={categoryFilter}
            onChange={(e) => { setCategoryFilter(e.target.value); setPage(0); }}
            className="px-3 py-2.5 rounded-xl border border-slate-200 text-sm bg-white text-slate-700"
          >
            <option value="ALL">All Categories</option>
            {categories.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>

          {/* Sort */}
          <select
            value={`${sortBy}:${sortDir}`}
            onChange={(e) => {
              const [sb, sd] = e.target.value.split(':');
              setSortBy(sb); setSortDir(sd); setPage(0);
            }}
            className="px-3 py-2.5 rounded-xl border border-slate-200 text-sm bg-white text-slate-700"
          >
            <option value="title:asc">Title A–Z</option>
            <option value="title:desc">Title Z–A</option>
            <option value="enrolledCount:desc">Most Popular</option>
            <option value="capacity:desc">Largest Capacity</option>
          </select>

          {/* Available only */}
          <label className="flex items-center gap-2 text-sm text-slate-600 cursor-pointer select-none whitespace-nowrap">
            <input
              type="checkbox"
              checked={availableOnly}
              onChange={(e) => { setAvailableOnly(e.target.checked); setPage(0); }}
              className="rounded accent-indigo-600"
            />
            Available only
          </label>

          {hasFilters && (
            <button onClick={clearFilters} className="flex items-center gap-1 text-xs text-indigo-600 font-semibold hover:text-indigo-800">
              <X className="w-3.5 h-3.5" /> Clear
            </button>
          )}
        </div>

        {/* Guest sign-in banner */}
        <div className="mb-6 bg-gradient-to-r from-indigo-50 to-purple-50 border border-indigo-100 rounded-2xl p-4 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <TrendingUp className="w-5 h-5 text-indigo-600 shrink-0" />
            <div>
              <p className="text-sm font-semibold text-slate-800">Sign in to enroll and track progress</p>
              <p className="text-xs text-slate-500">Create a free account to start your learning journey today</p>
            </div>
          </div>
          <div className="flex gap-2 shrink-0">
            <Link to="/login" className="px-4 py-2 rounded-xl border border-indigo-200 text-indigo-700 text-xs font-semibold hover:bg-indigo-50">Sign In</Link>
            <Link to="/register/student" className="px-4 py-2 rounded-xl bg-indigo-600 text-white text-xs font-semibold hover:bg-indigo-700 flex items-center gap-1">
              Register <ArrowRight className="w-3 h-3" />
            </Link>
          </div>
        </div>

        {/* Course grid */}
        {error ? (
          <div className="text-center py-16">
            <p className="text-red-500 font-medium">{error}</p>
            <button onClick={loadCourses} className="mt-4 px-4 py-2 bg-indigo-600 text-white rounded-xl text-sm font-semibold">
              Retry
            </button>
          </div>
        ) : loading ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {[...Array(9)].map((_, i) => <SkeletonCard key={i} />)}
          </div>
        ) : courses.length === 0 ? (
          <div className="text-center py-20">
            <BookOpen className="w-14 h-14 mx-auto text-slate-300 mb-4" />
            <h3 className="font-bold text-slate-700 text-lg">No courses found</h3>
            <p className="text-slate-500 text-sm mt-1">Try adjusting your filters or search term.</p>
            {hasFilters && (
              <button onClick={clearFilters} className="mt-4 px-4 py-2 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700 hover:bg-slate-50">
                <X className="w-4 h-4 inline mr-1" />Clear Filters
              </button>
            )}
          </div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {courses.map((course) => <CourseCard key={course.id} course={course} />)}
          </div>
        )}

        {/* Pagination */}
        {totalPages > 1 && (
          <div className="mt-10 flex justify-center items-center gap-3">
            <button
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0}
              className="p-2 rounded-xl border border-slate-200 disabled:opacity-30 hover:bg-slate-50"
            >
              <ChevronLeft className="w-4 h-4" />
            </button>
            <span className="text-sm text-slate-600 font-medium">
              Page {page + 1} of {totalPages}
            </span>
            <button
              onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
              disabled={page >= totalPages - 1}
              className="p-2 rounded-xl border border-slate-200 disabled:opacity-30 hover:bg-slate-50"
            >
              <ChevronRight className="w-4 h-4" />
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
