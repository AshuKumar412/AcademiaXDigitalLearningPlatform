import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { enrollmentAPI } from '../services/api';
import toast from 'react-hot-toast';
import {
  ShoppingCart,
  Trash2,
  BookOpen,
  ArrowRight,
  GraduationCap,
  Users,
  ArrowLeft,
  CheckCircle,
} from 'lucide-react';

export default function CartPage() {
  const navigate = useNavigate();
  const { isAuthenticated, role } = useAuth();
  const { cart, loading, removeFromCart, clearCart } = useCart();
  const [checkingOut, setCheckingOut] = useState(false);

  const handleCheckout = async () => {
    if (!isAuthenticated) {
      toast('Please sign in to complete enrollment', { icon: '🔐' });
      navigate('/login');
      return;
    }
    if (role !== 'STUDENT') {
      toast.error('Only student accounts can enroll in courses');
      return;
    }
    if (cart.items.length === 0) return;

    setCheckingOut(true);
    let enrolledCount = 0;
    try {
      for (const item of cart.items) {
        try {
          await enrollmentAPI.create({ courseId: item.courseId });
          enrolledCount++;
        } catch (err) {
          const msg = err.response?.data?.message || `Failed to enroll in ${item.title}`;
          toast.error(msg);
        }
      }
      if (enrolledCount > 0) {
        await clearCart();
        toast.success(`Successfully initiated enrollment for ${enrolledCount} course(s)!`);
        navigate('/enrollments');
      }
    } finally {
      setCheckingOut(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Top Bar */}
      <nav className="bg-white border-b border-slate-100 sticky top-0 z-40">
        <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between">
          <Link to="/" className="flex items-center gap-2 font-bold text-xl text-indigo-700">
            <GraduationCap className="w-6 h-6" />
            AcademiaX
          </Link>
          <div className="flex items-center gap-4">
            <Link
              to="/courses"
              className="text-sm font-medium text-slate-600 hover:text-indigo-600 flex items-center gap-1"
            >
              <ArrowLeft className="w-4 h-4" /> Continue Browsing
            </Link>
          </div>
        </div>
      </nav>

      <div className="max-w-6xl mx-auto px-4 py-10">
        <div className="flex items-center gap-3 mb-8">
          <div className="w-10 h-10 rounded-xl bg-indigo-100 flex items-center justify-center text-indigo-600">
            <ShoppingCart className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold text-slate-900">Your Course Cart</h1>
            <p className="text-sm text-slate-500">
              {cart.itemCount} {cart.itemCount === 1 ? 'course' : 'courses'} selected
            </p>
          </div>
        </div>

        {loading ? (
          <div className="space-y-4">
            {[1, 2].map((i) => (
              <div key={i} className="h-28 bg-white rounded-2xl animate-pulse border border-slate-100" />
            ))}
          </div>
        ) : cart.items.length === 0 ? (
          <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center">
            <ShoppingCart className="w-14 h-14 mx-auto text-slate-300 mb-4" />
            <h2 className="text-lg font-bold text-slate-800 mb-1">Your cart is empty</h2>
            <p className="text-sm text-slate-500 mb-6">
              Explore our catalogue to find courses that match your academic goals.
            </p>
            <Link
              to="/courses"
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-semibold"
            >
              Browse Courses <ArrowRight className="w-4 h-4" />
            </Link>
          </div>
        ) : (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
            {/* Cart Items */}
            <div className="lg:col-span-2 space-y-4">
              {cart.items.map((item) => (
                <div
                  key={item.courseId}
                  className="bg-white rounded-2xl border border-slate-200 p-5 flex items-center justify-between gap-4"
                >
                  <div className="flex items-center gap-4 min-w-0">
                    <div className="w-16 h-16 rounded-xl bg-gradient-to-br from-indigo-500 to-purple-600 flex items-center justify-center shrink-0">
                      <BookOpen className="w-7 h-7 text-white/90" />
                    </div>
                    <div className="min-w-0">
                      {item.category && (
                        <span className="inline-block px-2 py-0.5 rounded-full text-[11px] font-semibold bg-indigo-50 text-indigo-700 mb-1">
                          {item.category}
                        </span>
                      )}
                      <h3 className="font-bold text-slate-800 text-sm truncate">{item.title}</h3>
                      {item.instructor && (
                        <p className="text-xs text-slate-500 flex items-center gap-1 mt-0.5">
                          <Users className="w-3 h-3" /> {item.instructor}
                        </p>
                      )}
                      <p className="text-xs text-emerald-600 font-medium mt-1">
                        {item.availableSeats} seats remaining
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-4 shrink-0">
                    <span className="font-bold text-slate-900 text-base">
                      {Number(item.price || 0) > 0
                        ? `₹${Number(item.price).toLocaleString('en-IN')}`
                        : 'Free'}
                    </span>
                    <button
                      onClick={() => removeFromCart(item.courseId)}
                      className="p-2 rounded-xl text-slate-400 hover:text-red-600 hover:bg-red-50 transition-colors"
                      title="Remove from cart"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              ))}
            </div>

            {/* Order Summary */}
            <div className="bg-white rounded-2xl border border-slate-200 p-6 h-fit sticky top-24">
              <h2 className="font-bold text-slate-900 text-lg mb-4">Order Summary</h2>
              <div className="space-y-3 text-sm border-b border-slate-100 pb-4 mb-4">
                <div className="flex justify-between text-slate-600">
                  <span>Subtotal ({cart.itemCount} items)</span>
                  <span>₹{Number(cart.subtotal || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
                </div>
                <div className="flex justify-between text-slate-600">
                  <span>GST ({Math.round((cart.taxRate || 0.18) * 100)}%)</span>
                  <span>₹{Number(cart.taxAmount || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
                </div>
              </div>
              <div className="flex justify-between items-center font-extrabold text-slate-900 text-lg mb-6">
                <span>Total</span>
                <span>₹{Number(cart.total || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</span>
              </div>

              <button
                onClick={handleCheckout}
                disabled={checkingOut}
                className="w-full py-3 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white font-semibold text-sm flex items-center justify-center gap-2 transition-colors"
              >
                {checkingOut ? (
                  'Processing...'
                ) : isAuthenticated ? (
                  <>
                    <CheckCircle className="w-4 h-4" /> Proceed to Checkout
                  </>
                ) : (
                  <>
                    Sign In to Checkout <ArrowRight className="w-4 h-4" />
                  </>
                )}
              </button>
              {!isAuthenticated && (
                <p className="text-xs text-slate-500 text-center mt-3">
                  Your cart will be saved and merged automatically when you sign in.
                </p>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
