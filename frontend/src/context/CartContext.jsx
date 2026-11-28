import { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { useAuth } from './AuthContext';
import { cartAPI, courseAPI } from '../services/api';
import toast from 'react-hot-toast';

const GUEST_CART_KEY = 'academiax_guest_cart';
const TAX_RATE = 0.18;

const CartContext = createContext(null);

function readGuestCart() {
  try {
    const raw = localStorage.getItem(GUEST_CART_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function writeGuestCart(items) {
  localStorage.setItem(GUEST_CART_KEY, JSON.stringify(items));
}

export function CartProvider({ children }) {
  const { isAuthenticated, role } = useAuth();
  const isStudent = isAuthenticated && role === 'STUDENT';

  const [cart, setCart] = useState({
    items: [],
    itemCount: 0,
    subtotal: 0,
    taxRate: TAX_RATE,
    taxAmount: 0,
    total: 0,
  });
  const [loading, setLoading] = useState(false);

  const loadGuestCart = useCallback(async () => {
    const raw = readGuestCart();
    if (raw.length === 0) {
      setCart({ items: [], itemCount: 0, subtotal: 0, taxRate: TAX_RATE, taxAmount: 0, total: 0 });
      return;
    }
    setLoading(true);
    try {
      const results = await Promise.all(
        raw.map((entry) =>
          courseAPI
            .getById(entry.courseId)
            .then((r) => ({ ...r.data, courseId: r.data.id, addedAt: entry.addedAt }))
            .catch(() => null)
        )
      );
      const validItems = results.filter((c) => c && c.status !== 'CLOSED' && c.availableSeats > 0);
      // Persist cleaned guest cart
      writeGuestCart(validItems.map((c) => ({ courseId: c.courseId, addedAt: c.addedAt })));
      const subtotal = validItems.reduce((sum, c) => sum + Number(c.price || 0), 0);
      const taxAmount = Number((subtotal * TAX_RATE).toFixed(2));
      const total = Number((subtotal + taxAmount).toFixed(2));
      setCart({
        items: validItems,
        itemCount: validItems.length,
        subtotal: Number(subtotal.toFixed(2)),
        taxRate: TAX_RATE,
        taxAmount,
        total,
      });
    } finally {
      setLoading(false);
    }
  }, []);

  const syncCart = useCallback(async () => {
    if (!isAuthenticated) {
      await loadGuestCart();
      return;
    }
    if (!isStudent) {
      setCart({ items: [], itemCount: 0, subtotal: 0, taxRate: TAX_RATE, taxAmount: 0, total: 0 });
      return;
    }
    setLoading(true);
    try {
      const guestItems = readGuestCart();
      if (guestItems.length > 0) {
        const courseIds = guestItems.map((i) => i.courseId);
        const res = await cartAPI.merge(courseIds);
        localStorage.removeItem(GUEST_CART_KEY);
        setCart(res.data);
        if (res.data?.skippedCourseIds?.length > 0) {
          toast('Some guest cart items were unavailable or already enrolled and were removed.', { icon: 'ℹ️' });
        }
      } else {
        const res = await cartAPI.get();
        setCart(res.data);
      }
    } catch {
      // Ignore silent sync error
    } finally {
      setLoading(false);
    }
  }, [isAuthenticated, isStudent, loadGuestCart]);

  useEffect(() => {
    syncCart();
  }, [syncCart]);

  const addToCart = async (courseId) => {
    if (!isAuthenticated) {
      const current = readGuestCart();
      if (current.some((i) => i.courseId === courseId)) {
        toast('Course is already in your cart', { icon: '🛒' });
        return;
      }
      writeGuestCart([...current, { courseId, addedAt: new Date().toISOString() }]);
      await loadGuestCart();
      toast.success('Added to cart');
      return;
    }
    if (!isStudent) {
      toast.error('Only students can add courses to cart');
      return;
    }
    const res = await cartAPI.addItem(courseId);
    setCart(res.data);
    toast.success('Added to cart');
  };

  const removeFromCart = async (courseId) => {
    if (!isAuthenticated) {
      const filtered = readGuestCart().filter((i) => i.courseId !== courseId);
      writeGuestCart(filtered);
      await loadGuestCart();
      toast.success('Removed from cart');
      return;
    }
    const res = await cartAPI.removeItem(courseId);
    setCart(res.data);
    toast.success('Removed from cart');
  };

  const clearCart = async () => {
    if (!isAuthenticated) {
      localStorage.removeItem(GUEST_CART_KEY);
      setCart({ items: [], itemCount: 0, subtotal: 0, taxRate: TAX_RATE, taxAmount: 0, total: 0 });
      return;
    }
    const res = await cartAPI.clear();
    setCart(res.data);
  };

  const isInCart = (courseId) => cart.items.some((i) => i.courseId === courseId);

  return (
    <CartContext.Provider
      value={{
        cart,
        loading,
        addToCart,
        removeFromCart,
        clearCart,
        refreshCart: syncCart,
        isInCart,
      }}
    >
      {children}
    </CartContext.Provider>
  );
}

export const useCart = () => {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error('useCart must be used within CartProvider');
  return ctx;
};
