import { Routes, Route, Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import ProtectedRoute from '../components/ProtectedRoute';
import HomePage from '../pages/HomePage';
import PublicCourseCatalogPage from '../pages/PublicCourseCatalogPage';
import CartPage from '../pages/CartPage';
import LoginPage from '../pages/LoginPage';
import StudentDashboard from '../pages/StudentDashboard';
import CourseCatalogPage from '../pages/CourseCatalogPage';
import EnrollmentsPage from '../pages/EnrollmentsPage';
import PaymentsPage from '../pages/PaymentsPage';
import InstructorDashboard from '../pages/InstructorDashboard';
import AdminDashboard from '../pages/AdminDashboard';
import AdminUsersPage from '../pages/AdminUsersPage';
import NotificationsPage from '../pages/NotificationsPage';
import ProfilePage from '../pages/ProfilePage';
import AccessDeniedPage from '../pages/AccessDeniedPage';

function RootRedirect() {
  const { isAuthenticated, role } = useAuth();
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  if (role === 'ADMIN') return <Navigate to="/admin" replace />;
  if (role === 'INSTRUCTOR') return <Navigate to="/instructor" replace />;
  return <Navigate to="/dashboard" replace />;
}

function CoursesRoute() {
  const { isAuthenticated } = useAuth();
  return isAuthenticated ? <CourseCatalogPage /> : <PublicCourseCatalogPage />;
}

export default function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route path="/login" element={<LoginPage initialMode="login" />} />
      <Route path="/register/student" element={<LoginPage initialMode="register-student" />} />
      <Route path="/register/instructor" element={<LoginPage initialMode="register-instructor" />} />
      <Route path="/verify-otp" element={<LoginPage initialMode="verify-otp" />} />
      <Route path="/access-denied" element={<AccessDeniedPage />} />
      <Route path="/courses" element={<CoursesRoute />} />
      <Route path="/cart" element={<CartPage />} />

      <Route
        path="/dashboard"
        element={
          <ProtectedRoute allowedRoles={['STUDENT']}>
            <StudentDashboard />
          </ProtectedRoute>
        }
      />
      <Route
        path="/enrollments"
        element={
          <ProtectedRoute allowedRoles={['STUDENT', 'ADMIN']}>
            <EnrollmentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/payments"
        element={
          <ProtectedRoute allowedRoles={['STUDENT', 'ADMIN']}>
            <PaymentsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/notifications"
        element={
          <ProtectedRoute allowedRoles={['STUDENT', 'INSTRUCTOR', 'ADMIN']}>
            <NotificationsPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/instructor"
        element={
          <ProtectedRoute allowedRoles={['INSTRUCTOR']}>
            <InstructorDashboard />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminDashboard />
          </ProtectedRoute>
        }
      />
      <Route
        path="/admin/users"
        element={
          <ProtectedRoute allowedRoles={['ADMIN']}>
            <AdminUsersPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/profile"
        element={
          <ProtectedRoute allowedRoles={['STUDENT', 'INSTRUCTOR', 'ADMIN']}>
            <ProfilePage />
          </ProtectedRoute>
        }
      />
      <Route path="*" element={<RootRedirect />} />
    </Routes>
  );
}
