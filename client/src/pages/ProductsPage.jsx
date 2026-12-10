import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { ConfirmDialog } from '../components/Modal';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import ProductForm from './ProductForm';
import { formatMoney } from '../utils/format';

export default function ProductsPage() {
  const { isAdmin } = useAuth();
  const notify = useToast();
  const [params, setParams] = useSearchParams();
  const [q, setQ] = useState(params.get('q') || '');
  const [editing, setEditing] = useState(null);
  const [toggling, setToggling] = useState(null);
  const [busy, setBusy] = useState(false);

  const filters = {
    q: params.get('q') || '',
    categoryId: params.get('categoryId') || '',
    status: params.get('status') || 'active',
    lowStock: params.get('lowStock') === 'true',
    page: Number(params.get('page') || 0),
  };
  const setFilter = (changes) => {
    const next = { ...filters, page: 0, ...changes };
    const p = {};
    Object.entries(next).forEach(([k, v]) => {
      if (v !== '' && v !== false && !(k === 'page' && v === 0) && !(k === 'status' && v === 'active')) p[k] = String(v);
    });
    setParams(p);
  };

  const categories = useFetch(() => api.get('/categories'), []);
  const { data, loading, error, reload } = useFetch(
    () => api.get('/products', { ...filters, lowStock: filters.lowStock || undefined, size: 20 }),
    [params.toString()],
  );

  const toggle = async () => {
    setBusy(true);
    try {
      await api.patch(`/products/${toggling.id}/status`, { active: !toggling.active });
      notify(toggling.active ? 'Producto desactivado' : 'Producto activado');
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
      <PageHeader title="Productos" subtitle="Catálogo e inventario">
        {isAdmin && <button type="button" className="btn btn-primary" onClick={() => setEditing({})}><i className="bi bi-plus-lg me-1" aria-hidden="true" />Nuevo producto</button>}
      </PageHeader>

      <div className="card mb-3">
        <div className="card-body">
          <form className="row g-2 align-items-end" onSubmit={(e) => { e.preventDefault(); setFilter({ q: q.trim() }); }}>
            <div className="col-12 col-md-4">
              <label htmlFor="q" className="form-label small">Buscar por nombre o SKU</label>
              <div className="input-group">
                <input id="q" className="form-control" value={q} onChange={(e) => setQ(e.target.value)} placeholder="Ej. café, ABC-01" />
                <button className="btn btn-outline-primary" type="submit" aria-label="Buscar"><i className="bi bi-search" aria-hidden="true" /></button>
              </div>
            </div>
            <div className="col-6 col-md-3">
              <label htmlFor="cat" className="form-label small">Categoría</label>
              <select id="cat" className="form-select" value={filters.categoryId} onChange={(e) => setFilter({ categoryId: e.target.value })}>
                <option value="">Todas</option>
                {(categories.data || []).map((c) => <option key={c.id} value={c.id}>{c.name}{c.active ? '' : ' (inactiva)'}</option>)}
              </select>
            </div>
            <div className="col-6 col-md-2">
              <label htmlFor="status" className="form-label small">Estado</label>
              <select id="status" className="form-select" value={filters.status} onChange={(e) => setFilter({ status: e.target.value })}>
                <option value="active">Activos</option>
                <option value="inactive">Inactivos</option>
                <option value="all">Todos</option>
              </select>
            </div>
            <div className="col-12 col-md-3">
              <div className="form-check">
                <input id="low" type="checkbox" className="form-check-input" checked={filters.lowStock} onChange={(e) => setFilter({ lowStock: e.target.checked })} />
                <label htmlFor="low" className="form-check-label">Solo stock bajo</label>
              </div>
            </div>
          </form>
        </div>
      </div>

      <ErrorAlert error={error} onRetry={reload} />
      <div className="card">
        <div className="card-body">
          {loading && <Loading />}
          {!loading && data && data.items.length === 0 && (
            <EmptyState icon="box" title="No hay productos con estos filtros">
              {isAdmin && 'Crea tu primer producto con el botón “Nuevo producto”.'}
            </EmptyState>
          )}
          {!loading && data && data.items.length > 0 && (
            <div className="table-responsive">
              <table className="table table-hover">
                <thead>
                  <tr>
                    <th>SKU</th><th>Producto</th><th className="d-none d-md-table-cell">Categoría</th>
                    {isAdmin && <th className="text-end d-none d-lg-table-cell">Costo</th>}
                    <th className="text-end">Precio</th><th className="text-end">Existencia</th><th className="text-end d-none d-sm-table-cell">Mínimo</th>
                    {isAdmin && <th className="text-end">Acciones</th>}
                  </tr>
                </thead>
                <tbody>
                  {data.items.map((p) => (
                    <tr key={p.id} className={p.active ? '' : 'text-secondary'}>
                      <td className="text-nowrap">{p.sku}</td>
                      <td>
                        {p.name}
                        {!p.active && <span className="badge text-bg-secondary ms-2">Inactivo</span>}
                        {p.lowStock && <span className="badge text-bg-danger ms-2">Stock bajo</span>}
                      </td>
                      <td className="d-none d-md-table-cell">{p.categoryName || '—'}</td>
                      {isAdmin && <td className="text-end d-none d-lg-table-cell">{formatMoney(p.purchasePrice)}</td>}
                      <td className="text-end">{formatMoney(p.salePrice)}</td>
                      <td className={`text-end fw-semibold ${p.lowStock ? 'text-danger' : ''}`}>{p.stock}</td>
                      <td className="text-end d-none d-sm-table-cell">{p.minStock}</td>
                      {isAdmin && (
                        <td className="text-end text-nowrap">
                          <button type="button" className="btn btn-sm btn-outline-primary me-1" onClick={() => setEditing(p)} aria-label={`Editar ${p.name}`}><i className="bi bi-pencil" aria-hidden="true" /></button>
                          <button type="button" className={`btn btn-sm ${p.active ? 'btn-outline-danger' : 'btn-outline-success'}`} onClick={() => setToggling(p)}
                            aria-label={`${p.active ? 'Desactivar' : 'Activar'} ${p.name}`}><i className={`bi bi-${p.active ? 'slash-circle' : 'check-circle'}`} aria-hidden="true" /></button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={(page) => setFilter({ ...filters, page })} />}
        </div>
      </div>

      {editing && (
        <ProductForm product={editing.id ? editing : null} categories={(categories.data || []).filter((c) => c.active || c.id === editing.categoryId)}
          onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />
      )}
      {toggling && (
        <ConfirmDialog
          title={toggling.active ? 'Desactivar producto' : 'Activar producto'}
          message={toggling.active
            ? `“${toggling.name}” dejará de aparecer en ventas. Su historial se conserva.`
            : `“${toggling.name}” volverá a estar disponible para ventas.`}
          confirmText={toggling.active ? 'Desactivar' : 'Activar'} variant={toggling.active ? 'danger' : 'success'}
          busy={busy} onConfirm={toggle} onCancel={() => setToggling(null)} />
      )}
    </>
  );
}
