import { useState } from 'react';
import { api } from '../api/client';
import Modal from '../components/Modal';
import Field, { inputClass } from '../components/Field';
import { ErrorAlert } from '../components/Feedback';
import { useToast } from '../components/Toasts';
import { validateProduct } from '../utils/validation';

export default function ProductForm({ product, categories, onClose, onSaved }) {
  const notify = useToast();
  const isNew = !product;
  const [form, setForm] = useState({
    sku: product?.sku || '',
    name: product?.name || '',
    description: product?.description || '',
    categoryId: product?.categoryId || '',
    purchasePrice: product?.purchasePrice ?? '',
    salePrice: product?.salePrice ?? '',
    minStock: product?.minStock ?? 0,
    ...(isNew ? { initialStock: 0 } : {}),
  });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    const v = validateProduct({ ...form, purchasePrice: String(form.purchasePrice), salePrice: String(form.salePrice), minStock: String(form.minStock), ...(isNew ? { initialStock: String(form.initialStock) } : {}) });
    setErrors(v);
    if (Object.keys(v).length) return;
    const body = {
      ...form,
      sku: form.sku.trim(),
      name: form.name.trim(),
      categoryId: form.categoryId ? Number(form.categoryId) : null,
      purchasePrice: Number(form.purchasePrice),
      salePrice: Number(form.salePrice),
      minStock: Number(form.minStock),
      ...(isNew ? { initialStock: Number(form.initialStock) } : {}),
    };
    setBusy(true);
    setError(null);
    try {
      if (isNew) await api.post('/products', body);
      else await api.put(`/products/${product.id}`, body);
      notify(isNew ? 'Producto creado' : 'Producto actualizado');
      onSaved();
    } catch (err) {
      setError(err);
      if (err.fields) setErrors(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title={isNew ? 'Nuevo producto' : `Editar ${product.name}`} onClose={onClose} size="lg" footer={(
      <>
        <button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancelar</button>
        <button type="submit" form="product-form" className="btn btn-primary" disabled={busy}>
          {busy && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}Guardar
        </button>
      </>
    )}>
      <ErrorAlert error={error} />
      <form id="product-form" onSubmit={submit} noValidate className="row">
        <Field id="sku" label="SKU / código *" error={errors.sku} className="col-md-4 mb-3">
          <input id="sku" className={inputClass(errors.sku)} value={form.sku} onChange={set('sku')} maxLength={40} />
        </Field>
        <Field id="name" label="Nombre *" error={errors.name} className="col-md-8 mb-3">
          <input id="name" className={inputClass(errors.name)} value={form.name} onChange={set('name')} maxLength={150} />
        </Field>
        <Field id="description" label="Descripción" error={errors.description} className="col-12 mb-3">
          <textarea id="description" className={inputClass(errors.description)} rows={2} value={form.description} onChange={set('description')} maxLength={500} />
        </Field>
        <Field id="categoryId" label="Categoría" error={errors.categoryId} className="col-md-6 mb-3">
          <select id="categoryId" className="form-select" value={form.categoryId} onChange={set('categoryId')}>
            <option value="">Sin categoría</option>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </Field>
        <Field id="minStock" label="Stock mínimo *" error={errors.minStock} className="col-md-6 mb-3" hint="Se mostrará alerta al llegar a este número">
          <input id="minStock" type="number" min="0" step="1" className={inputClass(errors.minStock)} value={form.minStock} onChange={set('minStock')} />
        </Field>
        <Field id="purchasePrice" label="Precio de compra *" error={errors.purchasePrice} className="col-md-6 mb-3">
          <input id="purchasePrice" type="number" min="0" step="0.01" className={inputClass(errors.purchasePrice)} value={form.purchasePrice} onChange={set('purchasePrice')} />
        </Field>
        <Field id="salePrice" label="Precio de venta *" error={errors.salePrice} className="col-md-6 mb-3" hint="Precio final al cliente (IVA incluido)">
          <input id="salePrice" type="number" min="0" step="0.01" className={inputClass(errors.salePrice)} value={form.salePrice} onChange={set('salePrice')} />
        </Field>
        {isNew ? (
          <Field id="initialStock" label="Existencia inicial" error={errors.initialStock} className="col-md-6 mb-3" hint="Se registra como movimiento “Existencia inicial”">
            <input id="initialStock" type="number" min="0" step="1" className={inputClass(errors.initialStock)} value={form.initialStock} onChange={set('initialStock')} />
          </Field>
        ) : (
          <p className="small text-secondary col-12 mb-0">
            Existencia actual: <strong>{product.stock}</strong>. Para cambiarla registra una entrada o salida en “Movimientos”.
          </p>
        )}
      </form>
    </Modal>
  );
}
