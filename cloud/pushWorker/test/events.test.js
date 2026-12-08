import { describe, expect, it } from 'vitest';
import { allowsEmail, allowsPush, buildPushData, decideEvents, EmailType, Kind } from '../src/events.js';
import { orderDoc } from './helpers.js';

const decide = (fields) => decideEvents('o1', orderDoc('o1', fields).data);

describe('event decisions', () => {
  it('new app order notifies the owner with the order summary', () => {
    const d = decide({ status: 'PENDING' });
    expect(d.pushes).toEqual([
      { audience: 'owner', kind: Kind.NEW_ORDER, title: 'New order WR-0142', body: 'Maria Santos · 3 items · ₱150.00' },
    ]);
    expect(d.emails).toEqual([]);
  });

  it('new scheduled order notifies the owner too, with singular item text', () => {
    const d = decide({ channel: 'schedule', lines: [{ qty: 1 }], total: 5000 });
    expect(d.pushes[0].kind).toBe(Kind.NEW_ORDER);
    expect(d.pushes[0].body).toBe('Maria Santos · 1 item · ₱50.00');
  });

  it('buyer cancel notifies the owner only', () => {
    const d = decide({ status: 'CANCELLED' });
    expect(d.pushes).toHaveLength(1);
    expect(d.pushes[0]).toMatchObject({ audience: 'owner', kind: Kind.ORDER_CANCELLED, title: 'Order WR-0142 cancelled' });
  });

  it.each([
    ['ACCEPTED', 'Order accepted'],
    ['PREPARING', 'Preparing your order'],
    ['OUT_FOR_DELIVERY', 'Your water is on the way'],
    ['READY_FOR_PICKUP', 'Ready for pickup'],
    ['COMPLETED', 'Your water was delivered'],
    ['DECLINED', 'Order declined'],
    ['VOIDED', 'Order voided'],
  ])('%s sends the buyer an ORDER_STATUS push', (status, title) => {
    const d = decide({ status });
    expect(d.pushes).toHaveLength(1);
    expect(d.pushes[0]).toMatchObject({ audience: 'buyer', kind: Kind.ORDER_STATUS, title });
    expect(d.pushes[0].body).toContain('WR-0142');
  });

  it('pickup completion is worded as completed, and declines include the note', () => {
    expect(decide({ status: 'COMPLETED', fulfilment: 'pickup' }).pushes[0].title).toBe('Order completed');
    expect(decide({ status: 'DECLINED', declineNote: 'Out of stock' }).pushes[0].body).toBe('Order WR-0142 was declined: Out of stock');
  });

  it('walk-in orders never notify', () => {
    for (const status of ['PENDING', 'COMPLETED', 'VOIDED', 'CANCELLED']) {
      const d = decide({ channel: 'walk_in', status });
      expect(d.pushes).toEqual([]);
      expect(d.emails).toEqual([]);
    }
  });

  it('buyer pushes need a buyer uid', () => {
    expect(decide({ status: 'ACCEPTED', buyerUid: undefined }).pushes).toEqual([]);
  });

  it('OUT_FOR_DELIVERY adds the on-the-way email', () => {
    expect(decide({ status: 'OUT_FOR_DELIVERY' }).emails).toEqual([EmailType.ON_THE_WAY]);
  });

  it('COMPLETED adds the delivered email for delivery and fetch, not pickup', () => {
    expect(decide({ status: 'COMPLETED', fulfilment: 'delivery' }).emails).toEqual([EmailType.DELIVERED]);
    expect(decide({ status: 'COMPLETED', fulfilment: 'fetch_refill' }).emails).toEqual([EmailType.DELIVERED]);
    expect(decide({ status: 'COMPLETED', fulfilment: 'pickup' }).emails).toEqual([]);
  });

  it('other statuses send no email', () => {
    for (const status of ['ACCEPTED', 'PREPARING', 'READY_FOR_PICKUP', 'DECLINED', 'VOIDED']) {
      expect(decide({ status }).emails).toEqual([]);
    }
  });
});

describe('push payload data', () => {
  it('uses the schema keys; customerName only for owner kinds', () => {
    const order = orderDoc('o1').data;
    const decision = decideEvents('o1', order);
    expect(buildPushData('o1', decision, decision.pushes[0], order)).toEqual({
      kind: 'NEW_ORDER',
      orderId: 'o1',
      orderNumber: 'WR-0142',
      status: 'PENDING',
      customerName: 'Maria Santos',
      title: 'New order WR-0142',
      body: 'Maria Santos · 3 items · ₱150.00',
    });
    const accepted = orderDoc('o1', { status: 'ACCEPTED' }).data;
    const d2 = decideEvents('o1', accepted);
    expect(buildPushData('o1', d2, d2.pushes[0], accepted)).not.toHaveProperty('customerName');
  });
});

describe('notification preferences', () => {
  it('absent prefs mean everything on', () => {
    expect(allowsPush(undefined, Kind.NEW_ORDER)).toBe(true);
    expect(allowsEmail(undefined, EmailType.DELIVERED)).toBe(true);
    expect(allowsPush({}, Kind.ORDER_STATUS)).toBe(true);
  });

  it('master off blocks every push but not email switches', () => {
    const prefs = { master: false };
    expect(allowsPush(prefs, Kind.NEW_ORDER)).toBe(false);
    expect(allowsPush(prefs, Kind.ORDER_STATUS)).toBe(false);
    expect(allowsEmail(prefs, EmailType.ON_THE_WAY)).toBe(true);
  });

  it('NEW_ORDERS controls owner kinds and ORDER_UPDATES controls buyer kinds', () => {
    const prefs = { master: true, types: { NEW_ORDERS: false, ORDER_UPDATES: true } };
    expect(allowsPush(prefs, Kind.NEW_ORDER)).toBe(false);
    expect(allowsPush(prefs, Kind.ORDER_CANCELLED)).toBe(false);
    expect(allowsPush(prefs, Kind.ORDER_STATUS)).toBe(true);
    const other = { types: { NEW_ORDERS: true, ORDER_UPDATES: false } };
    expect(allowsPush(other, Kind.NEW_ORDER)).toBe(true);
    expect(allowsPush(other, Kind.ORDER_STATUS)).toBe(false);
  });

  it('email switches are per type', () => {
    const prefs = { email: { ON_THE_WAY: false, DELIVERED: true } };
    expect(allowsEmail(prefs, EmailType.ON_THE_WAY)).toBe(false);
    expect(allowsEmail(prefs, EmailType.DELIVERED)).toBe(true);
  });
});
