import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router';
import { AuthProvider, useAuth } from './auth/AuthContext';
import { ToastProvider } from './components/Toasts';
import Layout from './components/Layout';
import { RequireAdmin, RequireAuth } from './components/Guards';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import ProductsPage from './pages/ProductsPage';
import CategoriesPage from './pages/CategoriesPage';
import SuppliersPage from './pages/SuppliersPage';
import MovementsPage from './pages/MovementsPage';
import NewSalePage from './pages/NewSalePage';
import SalesPage from './pages/SalesPage';
import SaleDetailPage from './pages/SaleDetailPage';
import UsersPage from './pages/UsersPage';
import ProfilePage from './pages/ProfilePage';
import NotFoundPage from './pages/NotFoundPage';
import { Loading } from './components/Feedback';

// El dashboard incluye Chart.js; se carga bajo demanda para aligerar el resto de la app.
const DashboardPage = lazy(() => import('./pages/DashboardPage'));

function Home() {
  const { isAdmin } = useAuth();
  return isAdmin ? <Suspense fallback={<Loading />}><DashboardPage /></Suspense> : <Navigate to="/ventas/nueva" replace />;
}

export default function App() {
  return (
    <AuthProvider>
      <ToastProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/registro" element={<RegisterPage />} />
            <Route element={<RequireAuth />}>
              <Route element={<Layout />}>
                <Route index element={<Home />} />
                <Route path="ventas/nueva" element={<NewSalePage />} />
                <Route path="ventas" element={<SalesPage />} />
                <Route path="ventas/:id" element={<SaleDetailPage />} />
                <Route path="productos" element={<ProductsPage />} />
                <Route path="movimientos" element={<MovementsPage />} />
                <Route path="perfil" element={<ProfilePage />} />
                <Route element={<RequireAdmin />}>
                  <Route path="categorias" element={<CategoriesPage />} />
                  <Route path="proveedores" element={<SuppliersPage />} />
                  <Route path="usuarios" element={<UsersPage />} />
                </Route>
                <Route path="*" element={<NotFoundPage />} />
              </Route>
            </Route>
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  );
}
