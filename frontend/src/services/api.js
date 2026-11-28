import axios from 'axios';
import toast from 'react-hot-toast';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const api = axios.create({ baseURL: API_BASE, timeout: 15000, headers: { 'Content-Type': 'application/json' } });

let isRedirectingToLogin = false;

const PUBLIC_AUTH_PATHS = ['/login', '/register/student', '/register/instructor', '/verify-otp'];

api.interceptors.request.use(config => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  res => {
    isRedirectingToLogin = false;
    return res;
  },
  error => {
    const status = error.response?.status;
    const message = error.response?.data?.message || error.response?.data?.error || error.message;
    const path = window.location.pathname;
    const onPublicAuthPage = PUBLIC_AUTH_PATHS.some((p) => path.startsWith(p));

    if (status === 401) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      if (!onPublicAuthPage && !isRedirectingToLogin) {
        isRedirectingToLogin = true;
        toast.error('Session expired. Please log in again.');
        window.location.replace('/login');
      }
    } else if (status === 403 && !onPublicAuthPage) {
      toast.error(message || 'Access denied: insufficient permissions.');
    } else if (status === 409) {
      toast.error(message || 'Conflict: duplicate resource.');
    } else if (status >= 500) {
      toast.error(message || 'Server error. Please try again later.');
    }
    return Promise.reject(error);
  }
);

export default api;

// --- Auth & Email OTP ---
export const authAPI = {
  login: (data) => api.post('/auth/login', data),
  register: (data) => api.post('/auth/register', data),
  registerStudent: (data) => api.post('/auth/register/student', data),
  registerInstructor: (data) => api.post('/auth/register/instructor', data),
  verifyOtp: (data) => api.post('/auth/verify-otp', data),
  resendOtp: (data) => api.post('/auth/resend-otp', data),
  getPendingInstructors: () => api.get('/auth/admin/pending-instructors'),
  approveInstructor: (id) => api.post(`/auth/admin/instructors/${id}/approve`),
  rejectInstructor: (id) => api.post(`/auth/admin/instructors/${id}/reject`),
};

// --- Users ---
export const userAPI = {
  getAll: () => api.get('/users'),
  getById: (userId) => api.get(`/users/${userId}`),
  exists: (userId) => api.get(`/users/${userId}/exists`),
  create: (data) => api.post('/users', data),
  update: (userId, data) => api.put(`/users/${userId}`, data),
  delete: (userId) => api.delete(`/users/${userId}`),
};

// --- Courses ---
export const courseAPI = {
  getAll: () => api.get('/courses'),
  search: (params) => api.get('/courses/search', { params }),
  getCategories: () => api.get('/courses/categories'),
  getById: (id) => api.get(`/courses/${id}`),
  getContent: (id) => api.get(`/courses/${id}/content`),
  getByInstructor: (instructorId) => api.get(`/courses/by-instructor/${instructorId}`),
  getPendingApproval: () => api.get('/courses/pending-approval'),
  create: (data) => api.post('/courses', data),
  update: (id, data) => api.put(`/courses/${id}`, data),
  submit: (id) => api.post(`/courses/${id}/submit`),
  approve: (id) => api.post(`/courses/${id}/approve`),
  reject: (id, reason) => api.post(`/courses/${id}/reject`, { reason }),
  delete: (id) => api.delete(`/courses/${id}`),
};

// --- Enrollments & Dashboard ---
export const enrollmentAPI = {
  getAll: () => api.get('/enrollments'),
  getDashboard: () => api.get('/enrollments/dashboard'),
  getById: (id) => api.get(`/enrollments/${id}`),
  getByStudent: (studentId) => api.get(`/enrollments/by-student/${studentId}`),
  create: (data) => api.post('/enrollments', data),
  cancel: (id, reason) => api.post(`/enrollments/${id}/cancel?reason=${encodeURIComponent(reason || 'Cancelled by user')}`),
  reconcile: (id) => api.post(`/enrollments/${id}/reconcile`),
  update: (id, data) => api.put(`/enrollments/${id}`, data),
  delete: (id) => api.delete(`/enrollments/${id}`),
};

// --- Notifications ---
export const notificationAPI = {
  getAll: () => api.get('/notifications'),
  getUnreadCount: () => api.get('/notifications/unread-count'),
  markAsRead: (id) => api.post(`/notifications/${id}/read`),
  markAllAsRead: () => api.post('/notifications/read-all'),
};

// --- Payments & PDF Receipt ---
export const paymentAPI = {
  getAll: () => api.get('/payments'),
  getById: (id) => api.get(`/payments/${id}`),
  getByEnrollment: (enrollmentId) => api.get(`/payments/by-enrollment/${enrollmentId}`),
  create: (data) => api.post('/payments', data),
  update: (id, data) => api.put(`/payments/${id}`, data),
  reconcile: (enrollmentId) => api.post(`/payments/reconcile/${enrollmentId}`),
  delete: (id) => api.delete(`/payments/${id}`),
  downloadReceipt: (id) => api.get(`/payments/${id}/receipt`, { responseType: 'blob' }),
};

// --- Shopping Cart ---
export const cartAPI = {
  get: () => api.get('/cart'),
  addItem: (courseId) => api.post('/cart/items', { courseId }),
  removeItem: (courseId) => api.delete(`/cart/items/${courseId}`),
  clear: () => api.delete('/cart'),
  merge: (courseIds) => api.post('/cart/merge', { courseIds }),
};

// --- Waitlist ---
export const waitlistAPI = {
  getMyPosition: (courseId) => api.get(`/waitlist/${courseId}/position`),
  getCourseWaitlist: (courseId) => api.get(`/waitlist/${courseId}`),
};

// --- Purchases & Manual UPI Verification ---
export const purchaseAPI = {
  create: (data) => api.post('/purchases', data),
  getMyPurchases: () => api.get('/purchases/my'),
  getById: (id) => api.get(`/purchases/${id}`),
  submitProof: (id, data) => api.put(`/purchases/${id}/proof`, data),
  getPendingVerification: () => api.get('/payments/admin/pending-verification'),
  verify: (id) => api.post(`/purchases/${id}/verify`),
  reject: (id, reason) => api.post(`/purchases/${id}/reject`, { reason }),
  refund: (id, reason) => api.post(`/purchases/${id}/refund`, { reason }),
};

// --- Reviews & Ratings (Phase 12) ---
export const reviewAPI = {
  getForCourse: (courseId) => api.get(`/courses/${courseId}/reviews`),
  submit: (courseId, data) => api.post(`/courses/${courseId}/reviews`, data),
  delete: (courseId, reviewId) => api.delete(`/courses/${courseId}/reviews/${reviewId}`),
};

// --- Instructor Analytics (Phase 9) ---
export const instructorAPI = {
  getAnalytics: (instructorId) =>
    api.get('/courses/instructor/analytics', instructorId ? { params: { instructorId } } : {}),
};

// --- Platform Settings (Phase 14) ---
export const settingsAPI = {
  getAll: () => api.get('/admin/settings'),
  get: (key) => api.get(`/admin/settings/${key}`),
  update: (key, value, description) => api.put(`/admin/settings/${key}`, { value, description }),
};

// --- Certificate Download (Phase 18) ---
export const certificateAPI = {
  download: (enrollmentId) =>
    api.get(`/enrollments/${enrollmentId}/certificate`, { responseType: 'blob' }),
};

// --- Admin Reports (Phase 19) ---
export const adminReportAPI = {
  enrollments: (params) => api.get('/enrollments/admin/report', { params }),
  enrollmentsCsv: (params) =>
    api.get('/enrollments/admin/report', { params: { ...params, exportCsv: true }, responseType: 'blob' }),
};

