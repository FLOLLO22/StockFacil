import { useState } from 'react';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import Modal from '../components/Modal';
import Field, { inputClass } from '../components/Field';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { EMAIL_RULE, PASSWORD_RULE } from '../utils/validation';
import { ROLE_LABELS } from '../utils/format';

function UserForm({ user, mode, onClose, onSaved }) {
  const notify = useToast();
  const isNew = mode === 'new';
  const isPassword = mode === 'password';
  const [form, setForm] = useState({ name: user?.name || '', email: '', password: '', role: user?.role || 'EMPLOYEE', active: user?.active ?? true });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!isPassword && !form.name.trim()) v.name = 'El nombre es obligatorio';
    if (isNew && !EMAIL_RULE.test(form.email.trim())) v.email = 'Correo inválido';
    if ((isNew || isPassword) && !PASSWORD_RULE.test(form.password)) v.password = 'Mínimo 8 caracteres, con letras y números';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      if (isNew) await api.post('/users', { name: form.name.trim(), email: form.email.trim(), password: form.password, role: form.role });
      else if (isPassword) await api.put(`/users/${user.id}/password`, { password: form.password });
      else await api.put(`/users/${user.id}`, { name: form.name.trim(), role: form.role, active: form.active });
      notify(isNew ? 'Usuario creado' : isPassword ? 'Contraseña restablecida; se cerraron sus sesiones' : 'Usuario actualizado');
      onSaved();
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  const title = isNew ? 'Nuevo usuario' : isPassword ? `Restablecer contraseña de ${user.name}` : `Editar ${user.name}`;
  return (
    <Modal title={title} onClose={onClose} footer={(
      <>
        <button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancelar</button>
        <button type="submit" form="user-form" className="btn btn-primary" disabled={busy}>Guardar</button>
      </>
    )}>
      <ErrorAlert error={error} />
      <form id="user-form" onSubmit={submit} noValidate>
        {!isPassword && (
          <Field id="uname" label="Nombre *" error={errors.name}>
            <input id="uname" className={inputClass(errors.name)} value={form.name} onChange={set('name')} maxLength={120} />
          </Field>
        )}
        {isNew && (
          <Field id="uemail" label="Correo *" error={errors.email} hint="Lo usará para iniciar sesión">
            <input id="uemail" type="email" className={inputClass(errors.email)} value={form.email} onChange={set('email')} maxLength={160} />
          </Field>
        )}
        {(isNew || isPassword) && (
          <Field id="upass" label={isNew ? 'Contraseña inicial *' : 'Nueva contraseña *'} error={errors.password} hint="Compártela por un medio seguro; la persona puede cambiarla en su perfil">
            <input id="upass" type="password" autoComplete="new-password" className={inputClass(errors.password)} value={form.password} onChange={set('password')} />
          </Field>
        )}
        {!isPassword && (
          <Field id="urole" label="Rol *" error={errors.role}>
            <select id="urole" className="form-select" value={form.role} onChange={set('role')}>
              <option value="EMPLOYEE">Empleado: consulta productos y registra ventas</option>
              <option value="ADMIN">Administrador: acceso total</option>
            </select>
          </Field>
        )}
        {mode === 'edit' && (
          <div className="form-check">
            <input id="uactive" type="checkbox" className="form-check-input" checked={form.active} onChange={set('active')} />
            <label htmlFor="uactive" className="form-check-label">Cuenta activa</label>
          </div>
        )}
      </form>
    </Modal>
  );
}

export default function UsersPage() {
  const { user: me } = useAuth();
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState(null);
  const { data, loading, error, reload } = useFetch(() => api.get('/users', { page, size: 20 }), [page]);

  return (
    <>
      <PageHeader title="Usuarios" subtitle="Personas con acceso a tu negocio">
        <button type="button" className="btn btn-primary" onClick={() => setEditing({ mode: 'new' })}><i className="bi bi-person-plus me-1" aria-hidden="true" />Nuevo usuario</button>
      </PageHeader>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card">
        <div className="card-body">
          {loading && <Loading />}
          {!loading && data?.items.length === 0 && <EmptyState icon="people" title="Sin usuarios" />}
          {!loading && data?.items.length > 0 && (
            <div className="table-responsive">
              <table className="table table-hover">
                <thead><tr><th>Nombre</th><th className="d-none d-md-table-cell">Correo</th><th>Rol</th><th>Estado</th><th className="text-end">Acciones</th></tr></thead>
                <tbody>
                  {data.items.map((u) => (
                    <tr key={u.id}>
                      <td>{u.name}{u.id === me.id && <span className="badge text-bg-light ms-2">Tú</span>}</td>
                      <td className="d-none d-md-table-cell">{u.email}</td>
                      <td>{ROLE_LABELS[u.role]}</td>
                      <td>{u.active ? <span className="badge text-bg-success">Activo</span> : <span className="badge text-bg-secondary">Inactivo</span>}</td>
                      <td className="text-end text-nowrap">
                        <button type="button" className="btn btn-sm btn-outline-primary me-1" onClick={() => setEditing({ mode: 'edit', user: u })} aria-label={`Editar ${u.name}`}><i className="bi bi-pencil" aria-hidden="true" /></button>
                        {u.id !== me.id && <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => setEditing({ mode: 'password', user: u })} aria-label={`Restablecer contraseña de ${u.name}`}><i className="bi bi-key" aria-hidden="true" /></button>}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={setPage} />}
        </div>
      </div>
      {editing && <UserForm mode={editing.mode} user={editing.user} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />}
    </>
  );
}
