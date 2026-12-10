import { useState } from 'react';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import Modal, { ConfirmDialog } from '../components/Modal';
import Field, { inputClass } from '../components/Field';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { EMAIL_RULE } from '../utils/validation';

function SupplierForm({ supplier, onClose, onSaved }) {
  const notify = useToast();
  const [form, setForm] = useState({
    name: supplier?.name || '', contactName: supplier?.contactName || '', phone: supplier?.phone || '',
    email: supplier?.email || '', notes: supplier?.notes || '',
  });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!form.name.trim()) v.name = 'El nombre es obligatorio';
    if (form.email && !EMAIL_RULE.test(form.email.trim())) v.email = 'Correo inválido';
    if (form.phone && !/^[0-9+()\-\s]*$/.test(form.phone)) v.phone = 'Teléfono inválido';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      if (supplier) await api.put(`/suppliers/${supplier.id}`, form);
      else await api.post('/suppliers', form);
      notify(supplier ? 'Proveedor actualizado' : 'Proveedor registrado');
      onSaved();
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title={supplier ? 'Editar proveedor' : 'Nuevo proveedor'} onClose={onClose} footer={(
      <>
        <button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancelar</button>
        <button type="submit" form="supplier-form" className="btn btn-primary" disabled={busy}>Guardar</button>
      </>
    )}>
      <ErrorAlert error={error} />
      <form id="supplier-form" onSubmit={submit} noValidate>
        <Field id="sname" label="Nombre o razón social *" error={errors.name}>
          <input id="sname" className={inputClass(errors.name)} value={form.name} onChange={set('name')} maxLength={150} />
        </Field>
        <Field id="contact" label="Persona de contacto" error={errors.contactName}>
          <input id="contact" className={inputClass(errors.contactName)} value={form.contactName} onChange={set('contactName')} maxLength={120} />
        </Field>
        <div className="row">
          <Field id="phone" label="Teléfono" error={errors.phone} className="col-md-6 mb-3">
            <input id="phone" type="tel" className={inputClass(errors.phone)} value={form.phone} onChange={set('phone')} maxLength={30} />
          </Field>
          <Field id="semail" label="Correo" error={errors.email} className="col-md-6 mb-3">
            <input id="semail" type="email" className={inputClass(errors.email)} value={form.email} onChange={set('email')} maxLength={160} />
          </Field>
        </div>
        <Field id="notes" label="Notas" error={errors.notes}>
          <textarea id="notes" rows={2} className={inputClass(errors.notes)} value={form.notes} onChange={set('notes')} maxLength={500} />
        </Field>
      </form>
    </Modal>
  );
}

export default function SuppliersPage() {
  const notify = useToast();
  const [filters, setFilters] = useState({ q: '', page: 0 });
  const [q, setQ] = useState('');
  const [editing, setEditing] = useState(null);
  const [toggling, setToggling] = useState(null);
  const [busy, setBusy] = useState(false);
  const { data, loading, error, reload } = useFetch(() => api.get('/suppliers', { ...filters, size: 20 }), [filters.q, filters.page]);

  const toggle = async () => {
    setBusy(true);
    try {
      await api.patch(`/suppliers/${toggling.id}/status`, { active: !toggling.active });
      notify('Estado actualizado');
      setToggling(null);
      reload();
    } catch (e) {
      notify(e.message, 'danger');
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Proveedores">
        <button type="button" className="btn btn-primary" onClick={() => setEditing({})}><i className="bi bi-plus-lg me-1" aria-hidden="true" />Nuevo proveedor</button>
      </PageHeader>
      <form className="mb-3" onSubmit={(e) => { e.preventDefault(); setFilters({ q: q.trim(), page: 0 }); }}>
        <label htmlFor="sq" className="visually-hidden">Buscar proveedor</label>
        <div className="input-group" style={{ maxWidth: 420 }}>
          <input id="sq" className="form-control" placeholder="Buscar por nombre o contacto" value={q} onChange={(e) => setQ(e.target.value)} />
          <button className="btn btn-outline-primary" type="submit" aria-label="Buscar"><i className="bi bi-search" aria-hidden="true" /></button>
        </div>
      </form>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card">
        <div className="card-body">
          {loading && <Loading />}
          {!loading && data?.items.length === 0 && <EmptyState icon="truck" title="No hay proveedores registrados" />}
          {!loading && data?.items.length > 0 && (
            <div className="table-responsive">
              <table className="table table-hover">
                <thead><tr><th>Nombre</th><th>Contacto</th><th className="d-none d-md-table-cell">Teléfono</th><th className="d-none d-lg-table-cell">Correo</th><th className="text-end">Acciones</th></tr></thead>
                <tbody>
                  {data.items.map((s) => (
                    <tr key={s.id} className={s.active ? '' : 'text-secondary'}>
                      <td>{s.name}{!s.active && <span className="badge text-bg-secondary ms-2">Inactivo</span>}</td>
                      <td>{s.contactName || '—'}</td>
                      <td className="d-none d-md-table-cell">{s.phone || '—'}</td>
                      <td className="d-none d-lg-table-cell">{s.email || '—'}</td>
                      <td className="text-end text-nowrap">
                        <button type="button" className="btn btn-sm btn-outline-primary me-1" aria-label={`Editar ${s.name}`} onClick={() => setEditing(s)}><i className="bi bi-pencil" aria-hidden="true" /></button>
                        <button type="button" className={`btn btn-sm ${s.active ? 'btn-outline-danger' : 'btn-outline-success'}`} onClick={() => setToggling(s)}
                          aria-label={`${s.active ? 'Desactivar' : 'Activar'} ${s.name}`}><i className={`bi bi-${s.active ? 'slash-circle' : 'check-circle'}`} aria-hidden="true" /></button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={(page) => setFilters({ ...filters, page })} />}
        </div>
      </div>
      {editing && <SupplierForm supplier={editing.id ? editing : null} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />}
      {toggling && (
        <ConfirmDialog title={toggling.active ? 'Desactivar proveedor' : 'Activar proveedor'}
          message={toggling.active ? 'No podrá seleccionarse en nuevas entradas. El historial se conserva.' : 'El proveedor volverá a estar disponible.'}
          confirmText={toggling.active ? 'Desactivar' : 'Activar'} variant={toggling.active ? 'danger' : 'success'}
          busy={busy} onConfirm={toggle} onCancel={() => setToggling(null)} />
      )}
    </>
  );
}
