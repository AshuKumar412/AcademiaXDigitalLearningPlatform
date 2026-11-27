import { useEffect } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth, isTokenExpired } from '../context/AuthContext';
import AccessDeniedPage from '../pages/AccessDeniedPage';

export default function ProtectedRoute({ children, allowedRoles }) {
  const { isAuthenticated, role, logout } = useAuth();
  const location = useLocation();
  const token = localStorage.getItem('token');
  const tokenInvalid = !token || isTokenExpired(token);

  useEffect(() => {
    if (isAuthenticated && tokenInvalid) {
      logout();
    }
  }, [isAuthenticated, tokenInvalid, logout]);

  if (!isAuthenticated || tokenInvalid) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(role)) {
    return <AccessDeniedPage requiredRoles={allowedRoles} />;
  }

  return children;
}
