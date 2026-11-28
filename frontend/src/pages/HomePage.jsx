import { useEffect, useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { courseAPI } from '../services/api';
import {
  BookOpen,
  Search,
  Users,
  ArrowRight,
  Star,
  Clock,
  Award,
  Zap,
  GraduationCap,
  ChevronRight,
  TrendingUp,
  ShoppingCart,
} from 'lucide-react';

const CATEGORY_COLORS = {
  'Computer Science': 'from-blue-500 to-indigo-600',
  'Mathematics': 'from-purple-500 to-pink-600',
  'Business': 'from-amber-500 to-orange-600',
  'Engineering': 'from-teal-500 to-cyan-600',
  'Science': 'from-green-500 to-emerald-600',
  'Arts': 'from-rose-500 to-pink-600',
  'default': 'from-indigo-500 to-purple-600',
};

const FEATURES = [
  { icon: GraduationCap, title: 'Expert Instructors', desc: 'Learn from verified university faculty and industry experts.' },
  { icon: Clock, title: 'Flexible Learning', desc: 'Study at your own pace with 24/7 access to course materials.' },
  { icon: Award, title: 'Certificates', desc: 'Earn recognized certificates upon successful course completion.' },
  { icon: Zap, title: 'Instant Enrollment', desc: 'Enroll instantly and start learning on the same day.' },
];

function CourseCard({ course }) {
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const gradient = CATEGORY_COLORS[course.category] || CATEGORY_COLORS['default'];
  const isFull = course.availableSeats === 0;
  const isFew = course.availableSeats > 0 && course.availableSeats <= 5;

  const handleEnroll = () => {
    if (!isAuthenticated) {
      navigate('/login');
    } else {
      navigate('/courses');
    }
  };

  return (
    <div className="bg-white rounded-2xl shadow-sm border border-slate-100 overflow-hidden hover:shadow-md transition-all duration-300 hover:-translate-y-0.5 flex flex-col">
      {/* Thumbnail / gradient header */}
      {course.thumbnail ? (
        <img src={course.thumbnail} alt={course.title} className="w-full h-40 object-cover" />
      ) : (
        <div className={`w-full h-40 bg-gradient-to-br ${gradient} flex items-center justify-center`}>
          <BookOpen className="w-12 h-12 text-white/80" />
        </div>
      )}

      <div className="p-5 flex flex-col flex-1">
        {/* Category chip */}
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

        <div className="mt-auto space-y-3">
          {/* Seats */}
          <div className="flex items-center justify-between text-xs">
            <span className={`font-medium ${isFull ? 'text-red-500' : isFew ? 'text-amber-600' : 'text-green-600'}`}>
              {isFull ? 'Full' : isFew ? `${course.availableSeats} seats left` : `${course.availableSeats} seats`}
            </span>
            <span className="text-slate-400">{course.capacity} total</span>
          </div>

          {/* Price + CTA */}
          <div className="flex items-center justify-between">
            <span className="font-bold text-slate-800 text-sm">
              {course.price > 0 ? `₹${Number(course.price).toLocaleString('en-IN')}` : 'Free'}
            </span>
            <button
              onClick={handleEnroll}
              disabled={isFull}
              className={`px-3 py-1.5 rounded-xl text-xs font-semibold transition-all ${
                isFull
                  ? 'bg-slate-100 text-slate-400 cursor-not-allowed'
                  : 'bg-indigo-600 hover:bg-indigo-700 text-white'
              }`}
            >
              {isFull ? 'Full' : 'Enroll Now'}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

export default function HomePage() {
  const navigate = useNavigate();
  const { isAuthenticated, role } = useAuth();
  const { cart } = useCart();
  const [featuredCourses, setFeaturedCourses] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  // Redirect logged-in users to their dashboard
  useEffect(() => {
    if (isAuthenticated) {
      if (role === 'ADMIN') navigate('/admin', { replace: true });
      else if (role === 'INSTRUCTOR') navigate('/instructor', { replace: true });
      else navigate('/dashboard', { replace: true });
    }
  }, [isAuthenticated, role, navigate]);

  useEffect(() => {
    const load = async () => {
      try {
        const [coursesRes, catsRes] = await Promise.all([
          courseAPI.search({ size: 6, sortBy: 'title', sortDir: 'asc', page: 0 }).catch(() => ({ data: { content: [] } })),
          courseAPI.getCategories().catch(() => ({ data: [] })),
        ]);
        setFeaturedCourses(coursesRes.data?.content || []);
        setCategories(Array.isArray(catsRes.data) ? catsRes.data.slice(0, 8) : []);
      } finally {
        setLoading(false);
      }
    };
    load();
  }, []);

  const handleSearch = (e) => {
    e.preventDefault();
    navigate(`/courses?q=${encodeURIComponent(search)}`);
  };

  return (
    <div className="min-h-screen bg-gradient-to-b from-slate-50 to-white">
      {/* ── Navbar ── */}
      <nav className="fixed top-0 inset-x-0 z-50 bg-white/90 backdrop-blur border-b border-slate-100">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between">
          <Link to="/" className="flex items-center gap-2 font-bold text-xl text-indigo-700 tracking-tight">
            <GraduationCap className="w-6 h-6" />
            AcademiaX
          </Link>
          <div className="hidden sm:flex items-center gap-6 text-sm font-medium text-slate-600">
            <Link to="/courses" className="hover:text-indigo-600 transition-colors">Explore</Link>
          </div>
          <div className="flex items-center gap-3">
            <Link to="/cart" className="relative p-2 rounded-xl text-slate-600 hover:bg-slate-100 transition-colors" title="Cart">
              <ShoppingCart className="w-5 h-5" />
              {cart.itemCount > 0 && (
                <span className="absolute -top-0.5 -right-0.5 w-4 h-4 rounded-full bg-indigo-600 text-white text-[10px] font-bold flex items-center justify-center">
                  {cart.itemCount}
                </span>
              )}
            </Link>
            <Link to="/login" className="text-sm font-semibold text-slate-700 hover:text-indigo-600 transition-colors">
              Sign In
            </Link>
            <Link
              to="/register/student"
              className="px-4 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold transition-colors"
            >
              Get Started
            </Link>
          </div>
        </div>
      </nav>

      {/* ── Hero ── */}
      <section className="pt-24 pb-20 px-4 text-center bg-gradient-to-br from-indigo-50 via-white to-purple-50">
        <div className="max-w-4xl mx-auto">
          <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-indigo-100 text-indigo-700 text-xs font-semibold mb-6">
            <TrendingUp className="w-3.5 h-3.5" />
            Higher Education Reimagined
          </div>
          <h1 className="text-4xl sm:text-5xl lg:text-6xl font-extrabold text-slate-900 leading-tight mb-6">
            Your Future.{' '}
            <span className="text-transparent bg-clip-text bg-gradient-to-r from-indigo-600 to-purple-600">
              Your Courses.
            </span>{' '}
            Your Success.
          </h1>
          <p className="text-lg text-slate-600 max-w-2xl mx-auto mb-10">
            Join thousands of students on AcademiaX — the premium platform for higher education
            course enrollment, flexible tuition, and expert-led learning.
          </p>

          {/* Search bar */}
          <form onSubmit={handleSearch} className="flex items-center max-w-xl mx-auto bg-white rounded-2xl shadow-lg border border-slate-200 overflow-hidden mb-8">
            <Search className="w-5 h-5 text-slate-400 ml-4 shrink-0" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search for courses, subjects, or instructors..."
              className="flex-1 px-3 py-4 text-sm outline-none bg-transparent"
            />
            <button
              type="submit"
              className="m-2 px-5 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold transition-colors whitespace-nowrap"
            >
              Search
            </button>
          </form>

          {/* CTA buttons */}
          <div className="flex flex-wrap justify-center gap-4">
            <Link
              to="/register/student"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-2xl bg-indigo-600 hover:bg-indigo-700 text-white font-semibold transition-all shadow-md hover:shadow-lg"
            >
              Start Learning Free <ArrowRight className="w-4 h-4" />
            </Link>
            <Link
              to="/courses"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-2xl bg-white hover:bg-slate-50 text-slate-700 font-semibold border border-slate-200 transition-all"
            >
              Browse Courses <ChevronRight className="w-4 h-4" />
            </Link>
          </div>
        </div>
      </section>

      {/* ── Stats Banner ── */}
      <section className="py-10 bg-indigo-700">
        <div className="max-w-5xl mx-auto px-4 grid grid-cols-2 sm:grid-cols-4 gap-6 text-center text-white">
          {[
            { label: 'Students', value: '10,000+' },
            { label: 'Courses', value: '500+' },
            { label: 'Instructors', value: '200+' },
            { label: 'Satisfaction', value: '98%' },
          ].map((s) => (
            <div key={s.label}>
              <p className="text-3xl font-extrabold">{s.value}</p>
              <p className="text-indigo-200 text-sm mt-1">{s.label}</p>
            </div>
          ))}
        </div>
      </section>

      {/* ── Categories ── */}
      {categories.length > 0 && (
        <section className="py-16 px-4">
          <div className="max-w-6xl mx-auto">
            <h2 className="text-2xl font-bold text-slate-900 mb-8 text-center">Browse by Category</h2>
            <div className="flex flex-wrap justify-center gap-3">
              {categories.map((cat) => (
                <Link
                  key={cat}
                  to={`/courses?category=${encodeURIComponent(cat)}`}
                  className="px-5 py-2.5 rounded-full bg-white border border-slate-200 hover:border-indigo-300 hover:bg-indigo-50 text-sm font-medium text-slate-700 hover:text-indigo-700 transition-all shadow-sm"
                >
                  {cat}
                </Link>
              ))}
            </div>
          </div>
        </section>
      )}

      {/* ── Featured Courses ── */}
      <section className="py-10 px-4 bg-slate-50">
        <div className="max-w-6xl mx-auto">
          <div className="flex items-center justify-between mb-8">
            <h2 className="text-2xl font-bold text-slate-900">Featured Courses</h2>
            <Link to="/courses" className="text-sm font-semibold text-indigo-600 hover:text-indigo-700 flex items-center gap-1">
              View all <ChevronRight className="w-4 h-4" />
            </Link>
          </div>

          {loading ? (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
              {[...Array(6)].map((_, i) => (
                <div key={i} className="bg-white rounded-2xl h-64 animate-pulse" />
              ))}
            </div>
          ) : featuredCourses.length === 0 ? (
            <div className="text-center py-16 text-slate-500">
              <BookOpen className="w-12 h-12 mx-auto mb-3 opacity-30" />
              <p className="font-medium">No courses available yet</p>
              <p className="text-sm mt-1">Check back soon — new courses are added regularly.</p>
            </div>
          ) : (
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
              {featuredCourses.map((course) => (
                <CourseCard key={course.id} course={course} />
              ))}
            </div>
          )}
        </div>
      </section>

      {/* ── Features ── */}
      <section className="py-20 px-4">
        <div className="max-w-5xl mx-auto">
          <h2 className="text-2xl font-bold text-slate-900 text-center mb-12">Why AcademiaX?</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-8">
            {FEATURES.map(({ icon: Icon, title, desc }) => (
              <div key={title} className="text-center">
                <div className="w-14 h-14 rounded-2xl bg-indigo-50 flex items-center justify-center mx-auto mb-4">
                  <Icon className="w-7 h-7 text-indigo-600" />
                </div>
                <h3 className="font-bold text-slate-800 mb-2">{title}</h3>
                <p className="text-sm text-slate-500 leading-relaxed">{desc}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── CTA Banner ── */}
      <section className="py-20 px-4 bg-gradient-to-br from-indigo-600 to-purple-700 text-white text-center">
        <div className="max-w-2xl mx-auto">
          <h2 className="text-3xl font-extrabold mb-4">Ready to transform your future?</h2>
          <p className="text-indigo-100 mb-8">
            Join AcademiaX today and access hundreds of courses taught by expert faculty.
          </p>
          <div className="flex flex-wrap justify-center gap-4">
            <Link
              to="/register/student"
              className="px-8 py-3.5 rounded-2xl bg-white text-indigo-700 font-bold hover:bg-indigo-50 transition-all shadow-lg"
            >
              Join as Student
            </Link>
            <Link
              to="/register/instructor"
              className="px-8 py-3.5 rounded-2xl border-2 border-white/40 text-white font-bold hover:bg-white/10 transition-all"
            >
              Become an Instructor
            </Link>
          </div>
        </div>
      </section>

      {/* ── Footer ── */}
      <footer className="py-8 px-4 bg-slate-900 text-center text-slate-400 text-sm">
        <p className="font-semibold text-white mb-1">AcademiaX</p>
        <p className="text-xs">Your Future. Your Courses. Your Success. &copy; {new Date().getFullYear()}</p>
      </footer>
    </div>
  );
}
