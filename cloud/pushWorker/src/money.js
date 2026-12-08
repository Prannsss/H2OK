/** Formats whole centavos as pesos with commas and two decimals, e.g. 125000 -> "₱1,250.00". */
export function formatPeso(centavos) {
  const value = Math.round(Number(centavos) || 0);
  const sign = value < 0 ? '-' : '';
  const abs = Math.abs(value);
  const pesos = Math.floor(abs / 100);
  const cents = String(abs % 100).padStart(2, '0');
  return `${sign}₱${String(pesos).replace(/\B(?=(\d{3})+(?!\d))/g, ',')}.${cents}`;
}
