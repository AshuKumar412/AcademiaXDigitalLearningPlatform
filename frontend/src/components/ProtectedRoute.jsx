import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({ children, allowedRoles }) {
  const { isAuthenticated, role } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(role)) {
    // Redirect to user's default dashboard
    const fallback =
      role === 'ADMIN'
        ? '/admin'
        : role === 'INSTRUCTOR'
        ? '/instructor'
        : '/dashboard';
    return <Navigate to={fallback} replace />;
  }

  return children;
}
