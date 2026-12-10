import { useState } from 'react';
import { Link } from 'react-router';
import { Bar, Line } from 'react-chartjs-2';
import { BarElement, CategoryScale, Chart, Filler, LinearScale, LineElement, PointElement, Tooltip } from 'chart.js';
import { api } from '../api/client';
import useFetch from '../components/useFetch';
import PageHeader from '../components/PageHeader';
import { EmptyState, ErrorAlert, Loading } from '../components/Feedback';
import { daysAgo, formatDate, formatMoney, isoDate } from '../utils/format';

Chart.register(CategoryScale, LinearScale, BarElement, LineElement, PointElement, Tooltip, Filler);

function Stat({ label, value, icon, tone = 'success', to }) {
  const body = (
    <div className="card h-100">
      <div className="card-body d-flex align-items-center gap-3">
        <i className={`bi bi-${icon} fs-2 text-${tone}`} aria-hidden="true" />
        <div>
          <div className="text-secondary small">{label}</div>
          <div className="stat-value">{value}</div>
        </div>
      </div>
    </div>
  );
  return to ? <Link to={to} className="text-decoration-none text-reset">{body}</Link> : body;
}

export default function DashboardPage() {
  const [range, setRange] = useState({ from: daysAgo(29), to: isoDate() });
  const [draft, setDraft] = useState(range);
  const { data, loading, error, reload } = useFetch(() => api.get('/dashboard/summary', range), [range.from, range.to]);

  const apply = (e) => {
    e.preventDefault();
    if (draft.from && draft.to && draft.from <= draft.to) setRange(draft);
  };
  const hasSales = data && data.period.count > 0;

  return (
    <>
      <PageHeader title="Dashboard" subtitle="Resumen de inventario y ventas">
        <Link to="/ventas/nueva" className="btn btn-primary"><i className="bi bi-cart-plus me-1" aria-hidden="true" />Nueva venta</Link>
      </PageHeader>

      <form className="row g-2 align-items-end mb-3" onSubmit={apply} aria-label="Filtro de fechas">
        <div className="col-6 col-md-3">
          <label htmlFor="from" className="form-label small">Desde</label>
          <input id="from" type="date" className="form-control" value={draft.from} max={draft.to}
            onChange={(e) => setDraft({ ...draft, from: e.target.value })} />
        </div>
        <div className="col-6 col-md-3">
          <label htmlFor="to" className="form-label small">Hasta</label>
          <input id="to" type="date" className="form-control" value={draft.to} min={draft.from}
            onChange={(e) => setDraft({ ...draft, to: e.target.value })} />
        </div>
        <div className="col-12 col-md-2">
          <button type="submit" className="btn btn-outline-primary w-100" disabled={!draft.from || !draft.to || draft.from > draft.to}>Aplicar</button>
        </div>
      </form>

      <ErrorAlert error={error} onRetry={reload} />
      {loading && !data && <Loading />}
      {data && (
        <>
          <div className="row g-3 mb-3">
            <div className="col-6 col-lg-3"><Stat label="Productos activos" value={data.activeProducts} icon="box-seam" to="/productos" /></div>
            <div className="col-6 col-lg-3"><Stat label="Stock bajo" value={data.lowStockCount} icon="exclamation-triangle" tone={data.lowStockCount ? 'danger' : 'success'} to="/productos?lowStock=true" /></div>
            <div className="col-6 col-lg-3"><Stat label={`Ventas de hoy (${data.today.count})`} value={formatMoney(data.today.total)} icon="cash-coin" /></div>
            <div className="col-6 col-lg-3"><Stat label={`Ventas del periodo (${data.period.count})`} value={formatMoney(data.period.total)} icon="graph-up" /></div>
          </div>

          <div className="row g-3">
            <div className="col-lg-8">
              <div className="card h-100">
                <div className="card-body">
                  <h2 className="h6">Ventas por día · {formatDate(data.from)} – {formatDate(data.to)}</h2>
                  {hasSales ? (
                    <div className="chart-box">
                      <Line
                        data={{
                          labels: data.daily.map((d) => formatDate(d.date)),
                          datasets: [{ label: 'Total vendido', data: data.daily.map((d) => Number(d.total)), borderColor: '#0f766e', backgroundColor: 'rgba(15,118,110,.12)', fill: true, tension: 0.25 }],
                        }}
                        options={{ maintainAspectRatio: false, plugins: { tooltip: { callbacks: { label: (c) => formatMoney(c.raw) } } } }}
                      />
                    </div>
                  ) : <EmptyState icon="bar-chart" title="Sin ventas en este periodo" />}
                </div>
              </div>
            </div>
            <div className="col-lg-4">
              <div className="card h-100">
                <div className="card-body">
                  <h2 className="h6">Productos más vendidos</h2>
                  {data.topProducts.length ? (
                    <div className="chart-box">
                      <Bar
                        data={{ labels: data.topProducts.map((t) => t.name), datasets: [{ label: 'Unidades', data: data.topProducts.map((t) => t.quantity), backgroundColor: '#14b8a6', maxBarThickness: 28 }] }}
                        options={{ indexAxis: 'y', maintainAspectRatio: false }}
                      />
                    </div>
                  ) : <EmptyState icon="trophy" title="Aún no hay datos" />}
                </div>
              </div>
            </div>
            <div className="col-12">
              <div className="card">
                <div className="card-body">
                  <div className="d-flex justify-content-between align-items-center">
                    <h2 className="h6 mb-0"><i className="bi bi-exclamation-triangle text-danger me-1" aria-hidden="true" />Productos con stock bajo</h2>
                    <Link to="/productos?lowStock=true" className="small">Ver todos</Link>
                  </div>
                  {data.lowStockProducts.length ? (
                    <div className="table-responsive mt-2">
                      <table className="table table-sm mb-0">
                        <thead><tr><th>SKU</th><th>Producto</th><th className="text-end">Existencia</th><th className="text-end">Mínimo</th></tr></thead>
                        <tbody>
                          {data.lowStockProducts.map((p) => (
                            <tr key={p.id}><td>{p.sku}</td><td>{p.name}</td><td className="text-end text-danger fw-semibold">{p.stock}</td><td className="text-end">{p.minStock}</td></tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : <p className="text-secondary small mb-0 mt-2">Ningún producto está por debajo de su mínimo.</p>}
                </div>
              </div>
            </div>
          </div>
        </>
      )}
    </>
  );
}
