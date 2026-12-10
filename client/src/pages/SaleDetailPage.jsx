import { Link, useParams } from 'react-router';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import { ErrorAlert, Loading } from '../components/Feedback';
import { formatDateTime, formatMoney } from '../utils/format';

export default function SaleDetailPage() {
  const { id } = useParams();
  const { data, loading, error, reload } = useFetch(() => api.get(`/sales/${id}`), [id]);

  return (
    <>
      <PageHeader title={data ? `Venta #${data.folio}` : 'Detalle de venta'} subtitle={data && `${formatDateTime(data.createdAt)} · ${data.userName}`}>
        <Link to="/ventas" className="btn btn-outline-secondary">Volver</Link>
        <Link to="/ventas/nueva" className="btn btn-primary">Nueva venta</Link>
      </PageHeader>
      <ErrorAlert error={error} onRetry={error?.status === 404 ? undefined : reload} />
      {loading && <Loading />}
      {data && (
        <div className="card">
          <div className="card-body">
            <div className="table-responsive">
              <table className="table">
                <thead><tr><th>SKU</th><th>Producto</th><th className="text-end">Cantidad</th><th className="text-end">Precio aplicado</th><th className="text-end">Importe</th></tr></thead>
                <tbody>
                  {data.items.map((i) => (
                    <tr key={i.productId}><td>{i.productSku}</td><td>{i.productName}</td><td className="text-end">{i.quantity}</td><td className="text-end">{formatMoney(i.unitPrice)}</td><td className="text-end">{formatMoney(i.lineTotal)}</td></tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr><th colSpan={4} className="text-end">Subtotal</th><td className="text-end">{formatMoney(data.subtotal)}</td></tr>
                  <tr><th colSpan={4} className="text-end">Total</th><td className="text-end fw-bold fs-5">{formatMoney(data.total)}</td></tr>
                </tfoot>
              </table>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
