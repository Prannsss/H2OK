import { describe, expect, it } from 'vitest';
import { decodeDocument, decodeValue } from '../src/values.js';
import { formatPeso } from '../src/money.js';

describe('Firestore value decoding', () => {
  it('decodes scalars', () => {
    expect(decodeValue({ stringValue: 'a' })).toBe('a');
    expect(decodeValue({ integerValue: '15000' })).toBe(15000);
    expect(decodeValue({ doubleValue: 1.5 })).toBe(1.5);
    expect(decodeValue({ booleanValue: false })).toBe(false);
    expect(decodeValue({ nullValue: null })).toBeNull();
    expect(decodeValue({ timestampValue: '2026-12-08T10:00:00.123456Z' })).toBe('2026-12-08T10:00:00.123456Z');
  });

  it('decodes nested maps and arrays', () => {
    const doc = decodeDocument({
      name: 'projects/p/databases/(default)/documents/orders/abc',
      fields: {
        status: { stringValue: 'PENDING' },
        lines: { arrayValue: { values: [{ mapValue: { fields: { qty: { integerValue: '2' }, name: { stringValue: 'Water' } } } }] } },
        empty: { arrayValue: {} },
        prefs: { mapValue: { fields: { master: { booleanValue: true } } } },
      },
    });
    expect(doc.id).toBe('abc');
    expect(doc.path).toBe('orders/abc');
    expect(doc.data.lines).toEqual([{ qty: 2, name: 'Water' }]);
    expect(doc.data.empty).toEqual([]);
    expect(doc.data.prefs).toEqual({ master: true });
  });

  it('formats pesos with commas and two decimals', () => {
    expect(formatPeso(15000)).toBe('₱150.00');
    expect(formatPeso(125000)).toBe('₱1,250.00');
    expect(formatPeso(123456789)).toBe('₱1,234,567.89');
    expect(formatPeso(5)).toBe('₱0.05');
    expect(formatPeso(0)).toBe('₱0.00');
  });
});
