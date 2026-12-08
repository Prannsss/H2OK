// Turns an order document into the notifications it calls for, and applies each user's notification switches.

import { formatPeso } from './money.js';

export const Kind = Object.freeze({
  NEW_ORDER: 'NEW_ORDER',
  ORDER_CANCELLED: 'ORDER_CANCELLED',
  ORDER_STATUS: 'ORDER_STATUS',
});

export const EmailType = Object.freeze({
  ON_THE_WAY: 'ON_THE_WAY',
  DELIVERED: 'DELIVERED',
});

/** Which in-app switch (NotificationType) controls each push kind. */
const KIND_TO_SWITCH = Object.freeze({
  [Kind.NEW_ORDER]: 'NEW_ORDERS',
  [Kind.ORDER_CANCELLED]: 'NEW_ORDERS',
  [Kind.ORDER_STATUS]: 'ORDER_UPDATES',
});

const APP_CHANNELS = new Set(['APP', 'SCHEDULE']);

const BUYER_STATUSES = new Set([
  'ACCEPTED',
  'PREPARING',
  'OUT_FOR_DELIVERY',
  'READY_FOR_PICKUP',
  'COMPLETED',
  'DECLINED',
  'VOIDED',
]);

function upper(value) {
  return typeof value === 'string' ? value.trim().toUpperCase() : '';
}

/** Total gallons/items on the order (sum of line quantities, at least 1 line counts as 1). */
export function countItems(lines) {
  if (!Array.isArray(lines)) return 0;
  return lines.reduce((sum, line) => sum + Math.max(1, Math.round(Number(line && line.qty) || 1)), 0);
}

function buyerMessage(status, number, fulfilment, declineNote) {
  switch (status) {
    case 'ACCEPTED':
      return { title: 'Order accepted', body: `Order ${number} was accepted by the station.` };
    case 'PREPARING':
      return { title: 'Preparing your order', body: `Order ${number} is being prepared.` };
    case 'OUT_FOR_DELIVERY':
      return { title: 'Your water is on the way', body: `Order ${number} is out for delivery.` };
    case 'READY_FOR_PICKUP':
      return { title: 'Ready for pickup', body: `Order ${number} is ready for you at the station.` };
    case 'COMPLETED':
      return fulfilment === 'PICKUP'
        ? { title: 'Order completed', body: `Order ${number} is complete. Thank you!` }
        : { title: 'Your water was delivered', body: `Order ${number} was delivered. Thank you!` };
    case 'DECLINED':
      return {
        title: 'Order declined',
        body: declineNote ? `Order ${number} was declined: ${declineNote}` : `Order ${number} was declined by the station.`,
      };
    case 'VOIDED':
      return { title: 'Order voided', body: `Order ${number} was voided by the station.` };
    default:
      return null;
  }
}

/**
 * Decides what an order document at its current status should trigger.
 * Walk-in orders never notify. Returns { orderNumber, status, pushes, emails }.
 */
export function decideEvents(orderId, order) {
  const status = upper(order.status);
  const channel = upper(order.channel);
  const fulfilment = upper(order.fulfilment);
  const orderNumber = typeof order.number === 'string' && order.number ? order.number : orderId;
  const result = { orderId, orderNumber, status, pushes: [], emails: [] };
  if (!APP_CHANNELS.has(channel)) return result;

  const customerName = typeof order.customerName === 'string' ? order.customerName : '';
  const buyerUid = typeof order.buyerUid === 'string' && order.buyerUid ? order.buyerUid : '';
  const items = countItems(order.lines);
  const itemText = `${items} ${items === 1 ? 'item' : 'items'}`;

  if (status === 'PENDING') {
    const who = customerName || 'A customer';
    result.pushes.push({
      audience: 'owner',
      kind: Kind.NEW_ORDER,
      title: `New order ${orderNumber}`,
      body: `${who} · ${itemText} · ${formatPeso(order.total)}`,
    });
  } else if (status === 'CANCELLED') {
    result.pushes.push({
      audience: 'owner',
      kind: Kind.ORDER_CANCELLED,
      title: `Order ${orderNumber} cancelled`,
      body: `${customerName || 'The customer'} cancelled the order.`,
    });
  } else if (BUYER_STATUSES.has(status) && buyerUid) {
    const message = buyerMessage(status, orderNumber, fulfilment, order.declineNote);
    result.pushes.push({ audience: 'buyer', kind: Kind.ORDER_STATUS, ...message });
    if (status === 'OUT_FOR_DELIVERY') {
      result.emails.push(EmailType.ON_THE_WAY);
    } else if (status === 'COMPLETED' && (fulfilment === 'DELIVERY' || fulfilment === 'FETCH_REFILL')) {
      result.emails.push(EmailType.DELIVERED);
    }
  }
  return result;
}

/** The FCM data payload for one push (every value is a string). */
export function buildPushData(orderId, decision, push, order) {
  const data = {
    kind: push.kind,
    orderId,
    orderNumber: decision.orderNumber,
    status: decision.status,
    title: push.title,
    body: push.body,
  };
  if (push.audience === 'owner') {
    data.customerName = typeof order.customerName === 'string' ? order.customerName : '';
  }
  return data;
}

function switchOn(value) {
  return value !== false;
}

/** Whether a user's switches allow this push kind. Absent prefs mean everything is on. */
export function allowsPush(prefs, kind) {
  if (!prefs || typeof prefs !== 'object') return true;
  if (!switchOn(prefs.master)) return false;
  const types = prefs.types && typeof prefs.types === 'object' ? prefs.types : {};
  return switchOn(types[KIND_TO_SWITCH[kind]]);
}

/** Whether a user's switches allow this email type. The master switch only covers push. */
export function allowsEmail(prefs, type) {
  if (!prefs || typeof prefs !== 'object') return true;
  const email = prefs.email && typeof prefs.email === 'object' ? prefs.email : {};
  return switchOn(email[type]);
}
