import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import Field, { inputClass } from '../components/Field';
import { ErrorAlert } from '../components/Feedback';
import { EMAIL_RULE, PASSWORD_RULE } from '../utils/validation';

export default function RegisterPage() {
  const { user, register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ businessName: '', name: '', email: '', password: '', confirm: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/" replace />;
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!form.businessName.trim()) v.businessName = 'El nombre del negocio es obligatorio';
    if (!form.name.trim()) v.name = 'Tu nombre es obligatorio';
    if (!EMAIL_RULE.test(form.email.trim())) v.email = 'Escribe un correo válido';
    if (!PASSWORD_RULE.test(form.password)) v.password = 'Mínimo 8 caracteres, con letras y números';
    if (form.password !== form.confirm) v.confirm = 'Las contraseñas no coinciden';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      const { confirm: _c, ...data } = form;
      await register({ ...data, email: data.email.trim() });
      navigate('/', { replace: true });
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-wrapper">
      <div className="card auth-card p-4">
        <h1 className="h4 mb-1">Registrar mi negocio</h1>
        <p className="text-secondary small mb-3">Serás el administrador. Después podrás invitar a tus empleados.</p>
        <ErrorAlert error={error} />
        <form onSubmit={submit} noValidate>
          <Field id="businessName" label="Nombre del negocio" error={errors.businessName}>
            <input id="businessName" className={inputClass(errors.businessName)} value={form.businessName} onChange={set('businessName')} maxLength={120} />
          </Field>
          <Field id="name" label="Tu nombre" error={errors.name}>
            <input id="name" className={inputClass(errors.name)} autoComplete="name" value={form.name} onChange={set('name')} maxLength={120} />
          </Field>
          <Field id="email" label="Correo electrónico" error={errors.email}>
            <input id="email" type="email" autoComplete="email" className={inputClass(errors.email)} value={form.email} onChange={set('email')} />
          </Field>
          <Field id="password" label="Contraseña" error={errors.password} hint="Mínimo 8 caracteres, con letras y números">
            <input id="password" type="password" autoComplete="new-password" className={inputClass(errors.password)} value={form.password} onChange={set('password')} />
          </Field>
          <Field id="confirm" label="Confirmar contraseña" error={errors.confirm}>
            <input id="confirm" type="password" autoComplete="new-password" className={inputClass(errors.confirm)} value={form.confirm} onChange={set('confirm')} />
          </Field>
          <button type="submit" className="btn btn-primary w-100" disabled={busy}>
            {busy && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}Crear cuenta
          </button>
        </form>
        <p className="text-center small mt-3 mb-0"><Link to="/login">Ya tengo cuenta</Link></p>
      </div>
    </div>
  );
}
