import { useState } from 'react';
import { useNavigate } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import PageHeader from '../components/PageHeader';
import Field, { inputClass } from '../components/Field';
import { ErrorAlert } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { PASSWORD_RULE } from '../utils/validation';
import { ROLE_LABELS } from '../utils/format';

export default function ProfilePage() {
  const { user, updateUser, isAdmin, logout } = useAuth();
  const notify = useToast();
  const navigate = useNavigate();
  const [name, setName] = useState(user.name);
  const [business, setBusiness] = useState(user.businessName);
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(null);

  const saveProfile = async (e) => {
    e.preventDefault();
    if (!name.trim()) return setErrors({ name: 'El nombre es obligatorio' });
    if (isAdmin && !business.trim()) return setErrors({ business: 'El nombre del negocio es obligatorio' });
    setBusy('profile');
    setError(null);
    setErrors({});
    try {
      await api.put('/profile', { name: name.trim() });
      if (isAdmin) await api.put('/business', { name: business.trim() });
      updateUser({ name: name.trim(), businessName: isAdmin ? business.trim() : user.businessName });
      notify('Perfil actualizado');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(null);
    }
  };

  const changePassword = async (e) => {
    e.preventDefault();
    const v = {};
    if (!pw.currentPassword) v.currentPassword = 'Escribe tu contraseña actual';
    if (!PASSWORD_RULE.test(pw.newPassword)) v.newPassword = 'Mínimo 8 caracteres, con letras y números';
    if (pw.newPassword !== pw.confirm) v.confirm = 'Las contraseñas no coinciden';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy('password');
    setError(null);
    try {
      await api.put('/profile/password', { currentPassword: pw.currentPassword, newPassword: pw.newPassword });
      notify('Contraseña actualizada. Inicia sesión de nuevo.');
      await logout();
      navigate('/login', { replace: true });
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(null);
    }
  };

  return (
    <>
      <PageHeader title="Mi perfil" subtitle={`${user.email} · ${ROLE_LABELS[user.role]}`} />
      <ErrorAlert error={error} />
      <div className="row g-3">
        <div className="col-lg-6">
          <form className="card card-body" onSubmit={saveProfile} noValidate>
            <h2 className="h6">Datos</h2>
            <Field id="pname" label="Nombre" error={errors.name}>
              <input id="pname" className={inputClass(errors.name)} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} />
            </Field>
            {isAdmin ? (
              <Field id="pbusiness" label="Nombre del negocio" error={errors.business}>
                <input id="pbusiness" className={inputClass(errors.business)} value={business} onChange={(e) => setBusiness(e.target.value)} maxLength={120} />
              </Field>
            ) : <p className="small text-secondary">Negocio: {user.businessName}</p>}
            <button type="submit" className="btn btn-primary align-self-start" disabled={busy === 'profile'}>Guardar</button>
          </form>
        </div>
        <div className="col-lg-6">
          <form className="card card-body" onSubmit={changePassword} noValidate>
            <h2 className="h6">Cambiar contraseña</h2>
            <Field id="cur" label="Contraseña actual" error={errors.currentPassword}>
              <input id="cur" type="password" autoComplete="current-password" className={inputClass(errors.currentPassword)} value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} />
            </Field>
            <Field id="new" label="Nueva contraseña" error={errors.newPassword}>
              <input id="new" type="password" autoComplete="new-password" className={inputClass(errors.newPassword)} value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} />
            </Field>
            <Field id="conf" label="Confirmar nueva contraseña" error={errors.confirm}>
              <input id="conf" type="password" autoComplete="new-password" className={inputClass(errors.confirm)} value={pw.confirm} onChange={(e) => setPw({ ...pw, confirm: e.target.value })} />
            </Field>
            <button type="submit" className="btn btn-outline-primary align-self-start" disabled={busy === 'password'}>Cambiar contraseña</button>
          </form>
        </div>
      </div>
    </>
  );
}
