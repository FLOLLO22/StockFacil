import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import Field, { inputClass } from '../components/Field';
import { ErrorAlert, Loading } from '../components/Feedback';
import { EMAIL_RULE } from '../utils/validation';

export default function LoginPage() {
  const { user, ready, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (!ready) return <Loading />;
  if (user) return <Navigate to={location.state?.from || '/'} replace />;

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!EMAIL_RULE.test(form.email.trim())) v.email = 'Escribe un correo válido';
    if (!form.password) v.password = 'Escribe tu contraseña';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      await login(form.email.trim(), form.password);
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-wrapper">
      <div className="card auth-card p-4">
        <h1 className="h3 text-center mb-1"><i className="bi bi-box-seam me-2 text-success" aria-hidden="true" />StockFácil</h1>
        <p className="text-center text-secondary mb-4">Inicia sesión para continuar</p>
        <ErrorAlert error={error} />
        <form onSubmit={submit} noValidate>
          <Field id="email" label="Correo electrónico" error={errors.email}>
            <input id="email" type="email" autoComplete="email" className={inputClass(errors.email)}
              value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          </Field>
          <Field id="password" label="Contraseña" error={errors.password}>
            <input id="password" type="password" autoComplete="current-password" className={inputClass(errors.password)}
              value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
          </Field>
          <button type="submit" className="btn btn-primary w-100" disabled={busy}>
            {busy && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}Entrar
          </button>
        </form>
        <p className="text-center small mt-3 mb-0">
          ¿Tienes un negocio nuevo? <Link to="/registro">Regístralo aquí</Link>
        </p>
        <p className="text-center small text-secondary mt-2 mb-0">
          ¿Olvidaste tu contraseña? Pide al administrador de tu negocio que la restablezca.
        </p>
      </div>
    </div>
  );
}
