import { useEffect, useState } from 'react';
import { api } from '../api/client';
import { formatMoney } from '../utils/format';

/** Buscador de productos activos por nombre o SKU (con espera para no saturar la API). */
export default function ProductPicker({ id, onSelect, invalid, onlyInStock = false, placeholder = 'Escribe nombre o SKU…' }) {
  const [q, setQ] = useState('');
  const [results, setResults] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (q.trim().length < 1) return undefined;
    const t = setTimeout(() => {
      setLoading(true);
      setError(null);
      api.get('/products', { q: q.trim(), status: 'active', size: 8 })
        .then((d) => setResults(onlyInStock ? d.items.filter((p) => p.stock > 0) : d.items))
        .catch((e) => setError(e.message))
        .finally(() => setLoading(false));
    }, 250);
    return () => clearTimeout(t);
  }, [q, onlyInStock]);

  // Sin texto de búsqueda no se muestran resultados anteriores.
  const visible = q.trim() ? results : [];

  const choose = (p) => {
    onSelect(p);
    setQ('');
    setResults([]);
  };

  return (
    <div className="position-relative">
      <input id={id} className={`form-control${invalid ? ' is-invalid' : ''}`} value={q} placeholder={placeholder}
        onChange={(e) => setQ(e.target.value)} autoComplete="off" role="combobox" aria-expanded={visible.length > 0}
        aria-controls={`${id}-list`} />
      {(loading || error || (q.trim() && visible.length === 0)) && (
        <div className="small text-secondary mt-1" aria-live="polite">
          {loading ? 'Buscando…' : error || 'Sin coincidencias'}
        </div>
      )}
      {visible.length > 0 && (
        <ul id={`${id}-list`} className="list-group position-absolute w-100 shadow" style={{ zIndex: 1060 }} role="listbox">
          {visible.map((p) => (
            <li key={p.id} role="option" aria-selected="false">
              <button type="button" className="list-group-item list-group-item-action d-flex justify-content-between" onClick={() => choose(p)}>
                <span><strong>{p.sku}</strong> · {p.name}</span>
                <span className="text-secondary small text-nowrap ms-2">{formatMoney(p.salePrice)} · {p.stock} disp.</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
