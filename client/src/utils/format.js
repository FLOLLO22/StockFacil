const money = new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' });
const dateTime = new Intl.DateTimeFormat('es-MX', { dateStyle: 'medium', timeStyle: 'short' });
const date = new Intl.DateTimeFormat('es-MX', { dateStyle: 'medium' });

export const formatMoney = (v) => money.format(Number(v || 0));
export const formatDateTime = (v) => (v ? dateTime.format(new Date(v)) : '');
export const formatDate = (v) => (v ? date.format(new Date(`${v}T00:00:00`)) : '');

/** Fecha local en formato YYYY-MM-DD (para inputs type=date). */
export function isoDate(d = new Date()) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function daysAgo(n) {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return isoDate(d);
}

export const MOVEMENT_LABELS = {
  INITIAL: 'Existencia inicial',
  ENTRY: 'Entrada',
  EXIT: 'Salida',
  SALE: 'Venta',
};

export const ROLE_LABELS = { ADMIN: 'Administrador', EMPLOYEE: 'Empleado' };
