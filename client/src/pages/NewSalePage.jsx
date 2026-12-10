import { useState } from 'react';
import { useNavigate } from 'react-router';
import { api } from '../api/client';
import PageHeader from '../components/PageHeader';
import ProductPicker from '../components/ProductPicker';
import { ConfirmDialog } from '../components/Modal';
import { ErrorAlert } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { formatMoney } from '../utils/format';

/** Punto de venta. El total mostrado es estimado: el servidor recalcula precios y existencias al confirmar. */
export default function NewSalePage() {
  const notify = useToast();
  const navigate = useNavigate();
  const [cart, setCart] = useState([]);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);

  const add = (p) => {
    setError(null);
    setCart((c) => {
      const existing = c.find((i) => i.product.id === p.id);
      if (existing) {
        return c.map((i) => (i.product.id === p.id ? { ...i, quantity: Math.min(i.quantity + 1, p.stock) } : i));
      }
      return [...c, { product: p, quantity: 1 }];
    });
  };
  const setQty = (id, value) => {
    setCart((c) => c.map((i) => (i.product.id === id ? { ...i, quantity: value } : i)));
  };
  const remove = (id) => setCart((c) => c.filter((i) => i.product.id !== id));

  const invalid = cart.some((i) => !Number.isInteger(Number(i.quantity)) || Number(i.quantity) < 1 || Number(i.quantity) > i.product.stock);
  const total = cart.reduce((sum, i) => sum + Number(i.product.salePrice) * (Number(i.quantity) || 0), 0);
  const units = cart.reduce((sum, i) => sum + (Number(i.quantity) || 0), 0);

  const submit = async () => {
    setBusy(true);
    setError(null);
    try {
      const sale = await api.post('/sales', { items: cart.map((i) => ({ productId: i.product.id, quantity: Number(i.quantity) })) });
      notify(`Venta folio ${sale.folio} registrada por ${formatMoney(sale.total)}`);
      setConfirming(false);
      navigate(`/ventas/${sale.id}`);
    } catch (e) {
      setConfirming(false);
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Nueva venta" subtitle="Busca productos y agrégalos al ticket" />
      <div className="row g-3">
        <div className="col-lg-8">
          <div className="card">
            <div className="card-body">
              <label htmlFor="sale-picker" className="form-label">Agregar producto</label>
              <ProductPicker id="sale-picker" onSelect={add} onlyInStock />
            </div>
          </div>
          <div className="card mt-3">
            <div className="card-body">
              {cart.length === 0 ? (
                <p className="text-secondary text-center my-4"><i className="bi bi-cart fs-2 d-block" aria-hidden="true" />El ticket está vacío</p>
              ) : (
                <div className="table-responsive">
                  <table className="table align-middle">
                    <thead><tr><th>Producto</th><th className="text-end">Precio</th><th style={{ width: 120 }}>Cantidad</th><th className="text-end">Importe</th><th><span className="visually-hidden">Quitar</span></th></tr></thead>
                    <tbody>
                      {cart.map((i) => {
                        const q = Number(i.quantity);
                        const bad = !Number.isInteger(q) || q < 1 || q > i.product.stock;
                        return (
                          <tr key={i.product.id}>
                            <td>{i.product.name}<div className="small text-secondary">{i.product.sku} · {i.product.stock} disponibles</div></td>
                            <td className="text-end">{formatMoney(i.product.salePrice)}</td>
                            <td>
                              <label className="visually-hidden" htmlFor={`qty-${i.product.id}`}>Cantidad de {i.product.name}</label>
                              <input id={`qty-${i.product.id}`} type="number" min="1" max={i.product.stock} step="1"
                                className={`form-control form-control-sm ${bad ? 'is-invalid' : ''}`} value={i.quantity}
                                onChange={(e) => setQty(i.product.id, e.target.value)} />
                              {bad && <div className="invalid-feedback">1 a {i.product.stock}</div>}
                            </td>
                            <td className="text-end">{formatMoney(Number(i.product.salePrice) * (q || 0))}</td>
                            <td className="text-end">
                              <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => remove(i.product.id)} aria-label={`Quitar ${i.product.name}`}><i className="bi bi-x-lg" aria-hidden="true" /></button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </div>
        <div className="col-lg-4">
          <div className="card position-sticky" style={{ top: '5rem' }}>
            <div className="card-body">
              <h2 className="h6">Resumen</h2>
              <div className="d-flex justify-content-between"><span>Productos</span><span>{cart.length}</span></div>
              <div className="d-flex justify-content-between mb-2"><span>Unidades</span><span>{units}</span></div>
              <div className="d-flex justify-content-between align-items-center border-top pt-2">
                <span>Total</span><span className="cart-total">{formatMoney(total)}</span>
              </div>
              <p className="small text-secondary mt-1">El total final lo calcula el sistema con los precios vigentes.</p>
              <ErrorAlert error={error} />
              <button type="button" className="btn btn-primary w-100" disabled={!cart.length || invalid || busy} onClick={() => setConfirming(true)}>
                <i className="bi bi-check2-circle me-1" aria-hidden="true" />Cobrar
              </button>
              {cart.length > 0 && <button type="button" className="btn btn-link w-100 mt-1" onClick={() => setCart([])} disabled={busy}>Vaciar ticket</button>}
            </div>
          </div>
        </div>
      </div>
      {confirming && (
        <ConfirmDialog title="Confirmar venta" variant="primary" confirmText="Registrar venta" busy={busy}
          message={`Se registrará una venta de ${units} unidad(es) por aproximadamente ${formatMoney(total)} y se descontarán las existencias. Las ventas no se pueden cancelar.`}
          onConfirm={submit} onCancel={() => setConfirming(false)} />
      )}
    </>
  );
}
