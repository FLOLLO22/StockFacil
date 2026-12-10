import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import Pagination from '../components/Pagination';
import Modal from '../components/Modal';
import Field, { inputClass } from '../components/Field';
import ProductPicker from '../components/ProductPicker';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { formatDateTime, formatMoney, MOVEMENT_LABELS } from '../utils/format';
import { validateQuantity } from '../utils/validation';

const TONES = { INITIAL: 'secondary', ENTRY: 'success', EXIT: 'warning', SALE: 'primary' };

function MovementForm({ kind, onClose, onSaved }) {
  const notify = useToast();
  const isEntry = kind === 'ENTRY';
  const suppliers = useFetch(() => (isEntry ? api.get('/suppliers', { active: true, size: 100 }) : Promise.resolve(null)), [isEntry]);
  const [product, setProduct] = useState(null);
  const [form, setForm] = useState({ quantity: '', supplierId: '', unitCost: '', reason: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = {};
    if (!product) v.productId = 'Selecciona un producto';
    const qErr = validateQuantity(form.quantity);
    if (qErr) v.quantity = qErr;
    else if (!isEntry && product && Number(form.quantity) > product.stock) v.quantity = `Solo hay ${product.stock} unidades`;
    if (!isEntry && !form.reason.trim()) v.reason = 'Indica el motivo de la salida';
    if (isEntry && form.unitCost !== '' && (Number(form.unitCost) < 0 || Number.isNaN(Number(form.unitCost)))) v.unitCost = 'Costo inválido';
    setErrors(v);
    if (Object.keys(v).length) return;
    setBusy(true);
    setError(null);
    try {
      const body = isEntry
        ? { productId: product.id, quantity: Number(form.quantity), supplierId: form.supplierId ? Number(form.supplierId) : null,
            unitCost: form.unitCost === '' ? null : Number(form.unitCost), reason: form.reason.trim() || null }
        : { productId: product.id, quantity: Number(form.quantity), reason: form.reason.trim() };
      await api.post(isEntry ? '/inventory/entries' : '/inventory/exits', body);
      notify(isEntry ? 'Entrada registrada' : 'Salida registrada');
      onSaved();
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title={isEntry ? 'Registrar entrada (compra)' : 'Registrar salida (merma o ajuste)'} onClose={onClose} footer={(
      <>
        <button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancelar</button>
        <button type="submit" form="mov-form" className="btn btn-primary" disabled={busy}>
          {busy && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}Registrar
        </button>
      </>
    )}>
      <ErrorAlert error={error} />
      <form id="mov-form" onSubmit={submit} noValidate>
        <Field id="mov-product" label="Producto *" error={errors.productId}>
          {product ? (
            <div className="d-flex justify-content-between align-items-center border rounded p-2">
              <span><strong>{product.sku}</strong> · {product.name} <span className="text-secondary">(existencia {product.stock})</span></span>
              <button type="button" className="btn btn-sm btn-link" onClick={() => setProduct(null)}>Cambiar</button>
            </div>
          ) : <ProductPicker id="mov-product" onSelect={setProduct} invalid={!!errors.productId} />}
        </Field>
        <Field id="quantity" label="Cantidad *" error={errors.quantity}>
          <input id="quantity" type="number" min="1" step="1" className={inputClass(errors.quantity)} value={form.quantity} onChange={set('quantity')} />
        </Field>
        {isEntry && (
          <div className="row">
            <Field id="supplier" label="Proveedor" error={errors.supplierId} className="col-md-7 mb-3">
              <select id="supplier" className="form-select" value={form.supplierId} onChange={set('supplierId')} disabled={suppliers.loading}>
                <option value="">Sin proveedor</option>
                {(suppliers.data?.items || []).map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </select>
            </Field>
            <Field id="unitCost" label="Costo unitario" error={errors.unitCost} className="col-md-5 mb-3">
              <input id="unitCost" type="number" min="0" step="0.01" className={inputClass(errors.unitCost)} value={form.unitCost} onChange={set('unitCost')} />
            </Field>
          </div>
        )}
        <Field id="reason" label={isEntry ? 'Nota (opcional)' : 'Motivo *'} error={errors.reason}
          hint={isEntry ? 'Por defecto: “Entrada por compra”' : 'Ej. producto dañado, caducado, ajuste de conteo'}>
          <input id="reason" className={inputClass(errors.reason)} value={form.reason} onChange={set('reason')} maxLength={255} />
        </Field>
      </form>
    </Modal>
  );
}

export default function MovementsPage() {
  const { isAdmin } = useAuth();
  const [filters, setFilters] = useState({ type: '', from: '', to: '', page: 0 });
  const [form, setForm] = useState(null);
  const { data, loading, error, reload } = useFetch(
    () => api.get('/inventory/movements', { ...filters, size: 25 }),
    [filters.type, filters.from, filters.to, filters.page],
  );
  const set = (k) => (e) => setFilters({ ...filters, [k]: e.target.value, page: 0 });

  return (
    <>
      <PageHeader title="Movimientos de inventario" subtitle="Historial de entradas, salidas y ventas">
        {isAdmin && (
          <>
            <button type="button" className="btn btn-primary" onClick={() => setForm('ENTRY')}><i className="bi bi-box-arrow-in-down me-1" aria-hidden="true" />Entrada</button>
            <button type="button" className="btn btn-outline-primary" onClick={() => setForm('EXIT')}><i className="bi bi-box-arrow-up me-1" aria-hidden="true" />Salida</button>
          </>
        )}
      </PageHeader>
      <div className="row g-2 mb-3">
        <div className="col-12 col-md-3">
          <label htmlFor="type" className="form-label small">Tipo</label>
          <select id="type" className="form-select" value={filters.type} onChange={set('type')}>
            <option value="">Todos</option>
            {Object.entries(MOVEMENT_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
        <div className="col-6 col-md-3">
          <label htmlFor="mfrom" className="form-label small">Desde</label>
          <input id="mfrom" type="date" className="form-control" value={filters.from} max={filters.to || undefined} onChange={set('from')} />
        </div>
        <div className="col-6 col-md-3">
          <label htmlFor="mto" className="form-label small">Hasta</label>
          <input id="mto" type="date" className="form-control" value={filters.to} min={filters.from || undefined} onChange={set('to')} />
        </div>
      </div>
      <ErrorAlert error={error} onRetry={reload} />
      <div className="card">
        <div className="card-body">
          {loading && <Loading />}
          {!loading && data?.items.length === 0 && <EmptyState icon="arrow-left-right" title="No hay movimientos con estos filtros" />}
          {!loading && data?.items.length > 0 && (
            <div className="table-responsive">
              <table className="table table-sm table-hover">
                <thead><tr><th>Fecha</th><th>Tipo</th><th>Producto</th><th className="text-end">Cant.</th><th className="text-end d-none d-md-table-cell">Antes → Después</th><th className="d-none d-lg-table-cell">Motivo</th><th className="d-none d-md-table-cell">Usuario</th></tr></thead>
                <tbody>
                  {data.items.map((m) => (
                    <tr key={m.id}>
                      <td className="text-nowrap small">{formatDateTime(m.createdAt)}</td>
                      <td><span className={`badge text-bg-${TONES[m.type]}`}>{MOVEMENT_LABELS[m.type]}</span></td>
                      <td><span className="small text-secondary">{m.productSku}</span> {m.productName}</td>
                      <td className={`text-end fw-semibold ${['EXIT', 'SALE'].includes(m.type) ? 'text-danger' : 'text-success'}`}>
                        {['EXIT', 'SALE'].includes(m.type) ? '−' : '+'}{m.quantity}
                      </td>
                      <td className="text-end d-none d-md-table-cell">{m.stockBefore} → {m.stockAfter}</td>
                      <td className="d-none d-lg-table-cell small">
                        {m.saleId ? <Link to={`/ventas/${m.saleId}`}>{m.reason}</Link> : m.reason}
                        {m.supplierName && <span className="text-secondary"> · {m.supplierName}</span>}
                        {m.unitCost != null && <span className="text-secondary"> · {formatMoney(m.unitCost)} c/u</span>}
                      </td>
                      <td className="d-none d-md-table-cell small">{m.userName}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {data && <Pagination page={data.page} totalPages={data.totalPages} totalItems={data.totalItems} onChange={(page) => setFilters({ ...filters, page })} />}
        </div>
      </div>
      {form && <MovementForm kind={form} onClose={() => setForm(null)} onSaved={() => { setForm(null); reload(); }} />}
    </>
  );
}
