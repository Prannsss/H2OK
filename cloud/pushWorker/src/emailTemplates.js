// HTML and plain-text emails. Inline CSS only, single column, works on small phones.

import { formatPeso } from './money.js';

const BRAND = '#016493';
const PAGE_BACKGROUND = '#FBF8F3';
const CARD_BACKGROUND = '#FFFFFF';
const TEXT = '#1B1C1E';
const MUTED = '#5C6166';
const LINE = '#E6E1D8';
const FONT = "-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";

const PAYMENT_LABELS = Object.freeze({
  CASH: 'Cash',
  GCASH: 'GCash',
  MAYA: 'Maya',
  UTANG: 'Utang (pay later)',
});

export function escapeHtml(value) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function paymentLabel(method) {
  const key = typeof method === 'string' ? method.toUpperCase() : '';
  return PAYMENT_LABELS[key] || 'Cash';
}

function firstName(fullName) {
  const name = typeof fullName === 'string' ? fullName.trim() : '';
  return name ? name.split(/\s+/)[0] : '';
}

function greeting(fullName) {
  const name = firstName(fullName);
  return name ? `Hi ${name},` : 'Hi,';
}

function shell(title, bodyHtml) {
  return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${escapeHtml(title)}</title></head>
<body style="margin:0;padding:0;background:${PAGE_BACKGROUND};">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background:${PAGE_BACKGROUND};">
<tr><td align="center" style="padding:24px 12px;">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:480px;background:${CARD_BACKGROUND};border-radius:20px;overflow:hidden;font-family:${FONT};color:${TEXT};">
<tr><td style="background:${BRAND};padding:18px 24px;color:#FFFFFF;font-size:20px;font-weight:700;letter-spacing:0.5px;">H2OK</td></tr>
<tr><td style="padding:24px;">${bodyHtml}</td></tr>
<tr><td style="padding:16px 24px 24px;border-top:1px solid ${LINE};color:${MUTED};font-size:12px;line-height:18px;">You get this email because you ordered water on H2OK. You can turn these emails off in the app under Settings, Notifications, Email.</td></tr>
</table>
</td></tr></table>
</body></html>`;
}

/** "Your water is on the way" email. imageUrl may be empty (the picture is then left out). */
export function onTheWayEmail({ fullName, orderNumber, imageUrl }) {
  const subject = `Your water is on the way (${orderNumber})`;
  const image = imageUrl
    ? `<img src="${escapeHtml(imageUrl)}" alt="Your water is on the way" width="280" style="display:block;margin:0 auto 16px;width:100%;max-width:280px;height:auto;border:0;">`
    : '';
  const html = shell(
    subject,
    `${image}
<h1 style="margin:0 0 12px;font-size:24px;line-height:30px;color:${BRAND};text-align:center;">Your water is on the way</h1>
<p style="margin:0 0 12px;font-size:16px;line-height:24px;">${escapeHtml(greeting(fullName))}</p>
<p style="margin:0 0 16px;font-size:16px;line-height:24px;">Order <strong>${escapeHtml(orderNumber)}</strong> has left the station and is on its way to you. Please keep your phone close and your containers ready.</p>
<p style="margin:0;font-size:14px;line-height:20px;color:${MUTED};">You can follow the order in the H2OK app.</p>`,
  );
  const text = [
    greeting(fullName),
    '',
    `Your water is on the way. Order ${orderNumber} has left the station.`,
    'Please keep your phone close and your containers ready.',
    '',
    'You can follow the order in the H2OK app.',
    'Turn these emails off in the app under Settings, Notifications, Email.',
  ].join('\n');
  return { subject, html, text };
}

function lineTotal(line) {
  return Math.round((Number(line.qty) || 0) * (Number(line.unitPrice) || 0));
}

/** Short receipt email for a delivered order. */
export function deliveredEmail({ fullName, orderNumber, order }) {
  const subject = `Delivered: your receipt for ${orderNumber}`;
  const lines = Array.isArray(order.lines) ? order.lines : [];
  const rows = lines
    .map((line) => {
      const qty = Math.max(1, Math.round(Number(line.qty) || 1));
      return `<tr><td style="padding:8px 0;font-size:15px;line-height:22px;border-bottom:1px solid ${LINE};">${escapeHtml(qty)} × ${escapeHtml(line.name || 'Item')}</td><td align="right" style="padding:8px 0;font-size:15px;line-height:22px;border-bottom:1px solid ${LINE};white-space:nowrap;">${escapeHtml(formatPeso(lineTotal(line)))}</td></tr>`;
    })
    .join('');
  const fee = (label, centavos) =>
    Number(centavos) > 0
      ? `<tr><td style="padding:6px 0;font-size:14px;color:${MUTED};">${label}</td><td align="right" style="padding:6px 0;font-size:14px;color:${MUTED};white-space:nowrap;">${escapeHtml(formatPeso(centavos))}</td></tr>`
      : '';
  const payment = paymentLabel(order.paymentMethod);
  const html = shell(
    subject,
    `<h1 style="margin:0 0 12px;font-size:24px;line-height:30px;color:${BRAND};">Your water was delivered</h1>
<p style="margin:0 0 12px;font-size:16px;line-height:24px;">${escapeHtml(greeting(fullName))}</p>
<p style="margin:0 0 16px;font-size:16px;line-height:24px;">Thank you! Here is your receipt for order <strong>${escapeHtml(orderNumber)}</strong>.</p>
<table role="presentation" width="100%" cellpadding="0" cellspacing="0">${rows}${fee('Delivery fee', order.deliveryFee)}${fee('Fetch fee', order.fetchFee)}
<tr><td style="padding:12px 0 4px;font-size:18px;font-weight:700;">Total</td><td align="right" style="padding:12px 0 4px;font-size:18px;font-weight:700;color:${BRAND};white-space:nowrap;">${escapeHtml(formatPeso(order.total))}</td></tr>
<tr><td style="padding:4px 0;font-size:14px;color:${MUTED};">Payment</td><td align="right" style="padding:4px 0;font-size:14px;color:${MUTED};">${escapeHtml(payment)}</td></tr>
</table>`,
  );
  const textLines = lines.map((line) => {
    const qty = Math.max(1, Math.round(Number(line.qty) || 1));
    return `${qty} x ${line.name || 'Item'}  ${formatPeso(lineTotal(line))}`;
  });
  const text = [
    greeting(fullName),
    '',
    `Your water was delivered. Receipt for order ${orderNumber}:`,
    '',
    ...textLines,
    ...(Number(order.deliveryFee) > 0 ? [`Delivery fee  ${formatPeso(order.deliveryFee)}`] : []),
    ...(Number(order.fetchFee) > 0 ? [`Fetch fee  ${formatPeso(order.fetchFee)}`] : []),
    `Total  ${formatPeso(order.total)}`,
    `Payment  ${payment}`,
    '',
    'Thank you!',
    'Turn these emails off in the app under Settings, Notifications, Email.',
  ].join('\n');
  return { subject, html, text };
}
