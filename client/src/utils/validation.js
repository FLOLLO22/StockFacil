// Validaciones del lado cliente. El backend repite todas estas reglas: aquí solo mejoran la experiencia.
export const PASSWORD_RULE = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/;
export const EMAIL_RULE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
export const SKU_RULE = /^[A-Za-z0-9._-]+$/;

export function required(v) {
  return v === undefined || v === null || String(v).trim() === '' ? 'Este campo es obligatorio' : null;
}

export function validateProduct(p) {
  const e = {};
  if (required(p.sku)) e.sku = 'El SKU es obligatorio';
  else if (!SKU_RULE.test(p.sku.trim())) e.sku = 'Solo letras, números, punto, guion y guion bajo';
  else if (p.sku.trim().length > 40) e.sku = 'Máximo 40 caracteres';
  if (required(p.name)) e.name = 'El nombre es obligatorio';
  ['purchasePrice', 'salePrice'].forEach((k) => {
    const n = Number(p[k]);
    if (p[k] === '' || Number.isNaN(n)) e[k] = 'Ingresa un número';
    else if (n < 0) e[k] = 'No puede ser negativo';
    else if (!/^\d+(\.\d{1,2})?$/.test(String(p[k]))) e[k] = 'Máximo 2 decimales';
  });
  ['minStock', 'initialStock'].forEach((k) => {
    if (p[k] === undefined) return;
    const n = Number(p[k]);
    if (p[k] === '' || !Number.isInteger(n)) e[k] = 'Ingresa un número entero';
    else if (n < 0) e[k] = 'No puede ser negativo';
  });
  return e;
}

export function validateQuantity(q) {
  const n = Number(q);
  if (q === '' || !Number.isInteger(n)) return 'Ingresa un número entero';
  if (n < 1) return 'La cantidad debe ser mayor a 0';
  return null;
}
