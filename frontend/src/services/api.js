import axios from 'axios';
import toast from 'react-hot-toast';

const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const api = axios.create({ baseURL: API_BASE, timeout: 15000, headers: { 'Content-Type': 'application/json' } });

api.interceptors.request.use(config => {
  const token = localStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  res => res,
  error => {
    const status = error.response?.status;
    const message = error.response?.data?.message || error.response?.data?.error || error.message;
    if (status === 401) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      if (!window.location.pathname.includes('/login')) {
        toast.error('Session expired. Please log in again.');
        window.location.href = '/login';
      }
    } else if (status === 403) {
      toast.error('Access denied: insufficient permissions.');
    } else if (status === 409) {
      toast.error(message || 'Conflict: duplicate resource.');
    } else if (status >= 500) {
      toast.error('Server error. Please try again later.');
    }
    return Promise.reject(error);
  }
);

export default api;

// --- Auth ---
export const authAPI = {
  login: (data) => api.post('/auth/login', data),
  register: (data) => api.post('/auth/register', data),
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
  getById: (id) => api.get(`/courses/${id}`),
  getByInstructor: (instructorId) => api.get(`/courses/by-instructor/${instructorId}`),
  create: (data) => api.post('/courses', data),
  update: (id, data) => api.put(`/courses/${id}`, data),
  delete: (id) => api.delete(`/courses/${id}`),
};

// --- Enrollments ---
export const enrollmentAPI = {
  getAll: () => api.get('/enrollments'),
  getById: (id) => api.get(`/enrollments/${id}`),
  getByStudent: (studentId) => api.get(`/enrollments/by-student/${studentId}`),
  create: (data) => api.post('/enrollments', data),
  cancel: (id, reason) => api.post(`/enrollments/${id}/cancel?reason=${encodeURIComponent(reason || 'Cancelled by user')}`),
  reconcile: (id) => api.post(`/enrollments/${id}/reconcile`),
  update: (id, data) => api.put(`/enrollments/${id}`, data),
  delete: (id) => api.delete(`/enrollments/${id}`),
};

// --- Payments ---
export const paymentAPI = {
  getAll: () => api.get('/payments'),
  getById: (id) => api.get(`/payments/${id}`),
  getByEnrollment: (enrollmentId) => api.get(`/payments/by-enrollment/${enrollmentId}`),
  create: (data) => api.post('/payments', data),
  update: (id, data) => api.put(`/payments/${id}`, data),
  reconcile: (enrollmentId) => api.post(`/payments/reconcile/${enrollmentId}`),
  delete: (id) => api.delete(`/payments/${id}`),
};
