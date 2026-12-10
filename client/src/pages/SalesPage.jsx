import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { formatDateTime, formatMoney } from '../utils/format';

export default function SalesPage() {
  const { isAdmin } = useAuth();
  const [filters, setFilters] = useState({ from: '', to: '', folio: '', page: 0 });
  const [folio, setFolio] = useState('');
  const { data, loading, error, reload } = useFetch(
    () => api.get('/sales', { ...filters, size: 25 }),
    [filters.from, filters.to, filters.folio, filters.page],
  );
  const set = (k) => (e) => setFilters({ ...filters, [k]: e.target.value, page: 0 });

  return (
    <>
      <PageHeader title="Ventas" subtitle={isAdmin ? 'Historial de todas las ventas del negocio' : 'Historial de tus ventas'}>
        <Link to="/ventas/nueva" className="btn btn-primary"><i className="bi bi-cart-plus me-1" aria-hidden="true" />Nueva venta</Link>
      </PageHeader>
      <div className="row g-2 mb-3 align-items-end">
        <div className="col-6 col-md-3">
          <label htmlFor="sfrom" className="form-label small">Desde</label>
          <input id="sfrom" type="date" className="form-control" value={filters.from} max={filters.to || undefined} onChange={set('from')} />
        </div>
        <div className="col-6 col-md-3">
          <label htmlFor="sto" className="form-label small">Hasta</label>
          <input id="sto" type="date" className="form-control" value={filters.to} min={filters.from || undefined} onChange={set('to')} />
        </div>
        <form className="col-12 col-md-3" onSubmit={(e) => { e.preventDefault(); setFilters({ ...filters, folio: folio.trim(), page: 0 }); }}>
          <label htmlFor="folio" className="form-label small">Folio</label>
          <div className="input-group">
            <input id="folio" type="number" min="1" className="form-control" value={folio} onChange={(e) => setFolio(e.target.value)} />
            <button type="submit" className="btn btn-outline-primary" aria-label="Buscar folio"><i className="bi bi-search" aria-hidden="true" /></button>
          </div>
        </form>
      </div>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card">
        <div className="card-body">
          {loading && <Loading />}
          {!loading && data?.items.length === 0 && <EmptyState icon="receipt" title="No hay ventas con estos filtros" />}
          {!loading && data?.items.length > 0 && (
            <div className="table-responsive">
              <table className="table table-hover">
                <thead><tr><th>Folio</th><th>Fecha</th><th className="d-none d-md-table-cell">Vendedor</th><th className="text-end">Unidades</th><th className="text-end">Total</th><th><span className="visually-hidden">Detalle</span></th></tr></thead>
                <tbody>
                  {data.items.map((s) => (
                    <tr key={s.id}>
                      <td className="fw-semibold">#{s.folio}</td>
                      <td className="small">{formatDateTime(s.createdAt)}</td>
                      <td className="d-none d-md-table-cell">{s.userName}</td>
                      <td className="text-end">{s.itemCount}</td>
                      <td className="text-end">{formatMoney(s.total)}</td>
                      <td className="text-end"><Link to={`/ventas/${s.id}`} className="btn btn-sm btn-outline-primary">Ver</Link></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={(page) => setFilters({ ...filters, page })} />}
        </div>
      </div>
    </>
  );
}
