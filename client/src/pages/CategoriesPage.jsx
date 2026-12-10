import { useState } from 'react';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { ConfirmDialog } from '../components/Modal';

export default function CategoriesPage() {
  const notify = useToast();
  const { data, loading, error, reload } = useFetch(() => api.get('/categories'), []);
  const [name, setName] = useState('');
  const [editing, setEditing] = useState(null);
  const [fieldError, setFieldError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [toggling, setToggling] = useState(null);

  const save = async (e) => {
    e.preventDefault();
    const value = (editing ? editing.name : name).trim();
    if (!value) return setFieldError('El nombre es obligatorio');
    setBusy(true);
    setFieldError(null);
    try {
      if (editing) await api.put(`/categories/${editing.id}`, { name: value });
      else await api.post('/categories', { name: value });
      notify(editing ? 'Categoría actualizada' : 'Categoría creada');
      setName('');
      setEditing(null);
      reload();
    } catch (err) {
      setFieldError(err.fields?.name || err.message);
    } finally {
      setBusy(false);
    }
  };

  const toggle = async () => {
    setBusy(true);
    try {
      await api.patch(`/categories/${toggling.id}/status`, { active: !toggling.active });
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
      <PageHeader title="Categorías" subtitle="Organiza tu catálogo" />
      <div className="card mb-3">
        <div className="card-body">
          <form className="row g-2 align-items-start" onSubmit={save} noValidate>
            <div className="col-md-6">
              <label htmlFor="catName" className="form-label small">{editing ? 'Editar categoría' : 'Nueva categoría'}</label>
              <input id="catName" className={`form-control ${fieldError ? 'is-invalid' : ''}`} maxLength={80}
                value={editing ? editing.name : name}
                onChange={(e) => (editing ? setEditing({ ...editing, name: e.target.value }) : setName(e.target.value))} />
              {fieldError && <div className="invalid-feedback">{fieldError}</div>}
            </div>
            <div className="col-md-6 d-flex gap-2 align-self-end">
              <button type="submit" className="btn btn-primary" disabled={busy}>{editing ? 'Guardar cambios' : 'Agregar'}</button>
              {editing && <button type="button" className="btn btn-outline-secondary" onClick={() => { setEditing(null); setFieldError(null); }}>Cancelar</button>}
            </div>
          </form>
        </div>
      </div>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card">
        <div className="card-body">
          {loading && <Loading />}
          {!loading && data?.length === 0 && <EmptyState icon="tags" title="Aún no hay categorías" />}
          {!loading && data?.length > 0 && (
            <ul className="list-group list-group-flush">
              {data.map((c) => (
                <li key={c.id} className="list-group-item d-flex justify-content-between align-items-center">
                  <span className={c.active ? '' : 'text-secondary'}>{c.name}{!c.active && <span className="badge text-bg-secondary ms-2">Inactiva</span>}</span>
                  <span className="text-nowrap">
                    <button type="button" className="btn btn-sm btn-outline-primary me-1" aria-label={`Editar ${c.name}`} onClick={() => { setEditing({ ...c }); setFieldError(null); }}><i className="bi bi-pencil" aria-hidden="true" /></button>
                    <button type="button" className={`btn btn-sm ${c.active ? 'btn-outline-danger' : 'btn-outline-success'}`} onClick={() => setToggling(c)}
                      aria-label={`${c.active ? 'Desactivar' : 'Activar'} ${c.name}`}><i className={`bi bi-${c.active ? 'slash-circle' : 'check-circle'}`} aria-hidden="true" /></button>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
      {toggling && (
        <ConfirmDialog title={toggling.active ? 'Desactivar categoría' : 'Activar categoría'}
          message={toggling.active ? 'No podrá asignarse a productos nuevos. Los productos existentes la conservan.' : 'La categoría volverá a estar disponible.'}
          confirmText={toggling.active ? 'Desactivar' : 'Activar'} variant={toggling.active ? 'danger' : 'success'}
          busy={busy} onConfirm={toggle} onCancel={() => setToggling(null)} />
      )}
    </>
  );
}
