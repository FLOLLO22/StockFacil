import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABELS } from '../utils/format';

const LINKS = [
  { to: '/', label: 'Dashboard', icon: 'speedometer2', admin: true, end: true },
  { to: '/ventas/nueva', label: 'Nueva venta', icon: 'cart-plus' },
  { to: '/ventas', label: 'Ventas', icon: 'receipt', end: true },
  { to: '/productos', label: 'Productos', icon: 'box-seam' },
  { to: '/movimientos', label: 'Movimientos', icon: 'arrow-left-right' },
  { to: '/categorias', label: 'Categorías', icon: 'tags', admin: true },
  { to: '/proveedores', label: 'Proveedores', icon: 'truck', admin: true },
  { to: '/usuarios', label: 'Usuarios', icon: 'people', admin: true },
];

export default function Layout() {
  const { user, isAdmin, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <>
      <a href="#contenido" className="visually-hidden-focusable">Saltar al contenido</a>
      <nav className="navbar navbar-expand-xl navbar-dark bg-brand sticky-top">
        <div className="container-fluid">
          <NavLink className="navbar-brand fw-bold" to={isAdmin ? '/' : '/ventas/nueva'}>
            <i className="bi bi-box-seam me-2" aria-hidden="true" />StockFácil
          </NavLink>
          <button className="navbar-toggler" type="button" aria-controls="menu" aria-expanded={open}
            aria-label="Abrir menú" onClick={() => setOpen((o) => !o)}>
            <span className="navbar-toggler-icon" />
          </button>
          <div className={`collapse navbar-collapse ${open ? 'show' : ''}`} id="menu">
            <ul className="navbar-nav me-auto">
              {LINKS.filter((l) => !l.admin || isAdmin).map((l) => (
                <li className="nav-item" key={l.to}>
                  <NavLink className="nav-link text-nowrap" to={l.to} end={l.end} onClick={() => setOpen(false)}>
                    <i className={`bi bi-${l.icon} me-1`} aria-hidden="true" />{l.label}
                  </NavLink>
                </li>
              ))}
            </ul>
            <div className="d-flex align-items-center gap-2 text-white-50 small">
              <NavLink to="/perfil" className="nav-link text-white" onClick={() => setOpen(false)}>
                <i className="bi bi-person-circle me-1" aria-hidden="true" />{user?.name}
                <span className="d-none d-xl-inline"> · {ROLE_LABELS[user?.role]} · {user?.businessName}</span>
              </NavLink>
              <button type="button" className="btn btn-sm btn-outline-light" onClick={handleLogout}>Salir</button>
            </div>
          </div>
        </div>
      </nav>
      <main id="contenido" className="container-xl py-4">
        <Outlet />
      </main>
    </>
  );
}
