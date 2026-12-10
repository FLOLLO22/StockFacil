import { describe, expect, it } from 'vitest';
import { PASSWORD_RULE, validateProduct, validateQuantity } from './validation';
import { isoDate } from './format';

describe('validateProduct', () => {
  const ok = { sku: 'ABC-1', name: 'Café', purchasePrice: '10', salePrice: '15.50', minStock: '2', initialStock: '0' };

  it('acepta un producto válido', () => {
    expect(validateProduct(ok)).toEqual({});
  });

  it('rechaza precios negativos y con más de dos decimales', () => {
    const e = validateProduct({ ...ok, purchasePrice: '-1', salePrice: '1.234' });
    expect(e.purchasePrice).toBeDefined();
    expect(e.salePrice).toBeDefined();
  });

  it('rechaza existencias no enteras y SKU inválido', () => {
    const e = validateProduct({ ...ok, minStock: '1.5', sku: 'con espacio' });
    expect(e.minStock).toBeDefined();
    expect(e.sku).toBeDefined();
  });
});

describe('otras reglas', () => {
  it('cantidad debe ser entero positivo', () => {
    expect(validateQuantity('0')).not.toBeNull();
    expect(validateQuantity('2.5')).not.toBeNull();
    expect(validateQuantity('3')).toBeNull();
  });

  it('contraseña con letras y números', () => {
    expect(PASSWORD_RULE.test('secreto123')).toBe(true);
    expect(PASSWORD_RULE.test('soloLetras')).toBe(false);
  });

  it('isoDate usa la fecha local', () => {
    expect(isoDate(new Date(2026, 0, 5))).toBe('2026-01-05');
  });
});
