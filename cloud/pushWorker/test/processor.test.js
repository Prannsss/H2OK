import { describe, expect, it } from 'vitest';
import { MAX_EVENT_AGE_MS, MIN_BUDGET_PER_ORDER } from '../src/processor.js';
import { FakeFs, iso, jsonResponse, makeProcessor, orderDoc } from './helpers.js';

const deadTokenResponse = () =>
  jsonResponse({ error: { status: 'NOT_FOUND', details: [{ errorCode: 'UNREGISTERED' }] } }, 404);

function setup(pages, options = {}) {
  const fs = options.fs || new FakeFs();
  fs.cursor = options.cursor === undefined ? { eventAt: iso(-60000), orderId: 'old' } : options.cursor;
  fs.pages = pages;
  return makeProcessor({ ...options, fs });
}

describe('first run and cursor', () => {
  it('first run sets the cursor to now and sends nothing', async () => {
    const { processor, fs, fetchFn } = setup([[orderDoc('o1')]], { cursor: null });
    const summary = await processor.run();
    expect(summary.firstRun).toBe(true);
    expect(fs.cursor).toEqual({ eventAt: iso(0), orderId: '' });
    expect(fs.queries).toHaveLength(0);
    expect(fetchFn.calls).toHaveLength(0);
  });

  it('advances the cursor to the last processed order', async () => {
    const { processor, fs } = setup([[orderDoc('o1', {}, iso(-3000)), orderDoc('o2', {}, iso(-2000))]]);
    await processor.run();
    expect(fs.cursor).toEqual({ eventAt: iso(-2000), orderId: 'o2' });
    expect(fs.setCursorCalls).toHaveLength(1);
  });

  it('does not write the cursor when nothing changed', async () => {
    const { processor, fs } = setup([[]]);
    await processor.run();
    expect(fs.setCursorCalls).toHaveLength(0);
    expect(fs.queries[0]).toEqual({ eventAt: iso(-60000), orderId: 'old' });
  });

  it('keeps reading pages while they are full', async () => {
    const page = Array.from({ length: 100 }, (_, i) => orderDoc(`a${i}`, { channel: 'walk_in' }, iso(-5000 + i)));
    const { processor, fs } = setup([page, [orderDoc('z1', { channel: 'walk_in' }, iso(-100))]]);
    const summary = await processor.run();
    expect(summary.orders).toBe(101);
    expect(fs.cursor.orderId).toBe('z1');
    expect(fs.queries).toHaveLength(2);
  });
});

describe('sending', () => {
  it('new order pushes to every owner device, data only', async () => {
    const fs = new FakeFs();
    fs.owners = [{ id: 'owner1', data: {} }, { id: 'owner2', data: {} }];
    fs.devices = { owner1: [{ id: 'a', data: { token: 't1' } }, { id: 'b', data: { token: 't2' } }], owner2: [{ id: 'c', data: { token: 't3' } }] };
    const { processor, fcmCalls } = setup([[orderDoc('o1')]], { fs });
    const summary = await processor.run();
    expect(summary.pushes).toBe(3);
    const calls = fcmCalls();
    expect(calls.map((c) => c.body.message.token)).toEqual(['t1', 't2', 't3']);
    expect(calls[0].body.message.data).toMatchObject({ kind: 'NEW_ORDER', orderId: 'o1', orderNumber: 'WR-0142', status: 'PENDING', customerName: 'Maria Santos' });
    expect(calls[0].body.message.android.priority).toBe('HIGH');
    expect(calls[0].body.message).not.toHaveProperty('notification');
  });

  it('owner prefs gate the owner push', async () => {
    const fs = new FakeFs();
    fs.owners = [
      { id: 'owner1', data: { notificationPrefs: { master: true, types: { NEW_ORDERS: false } } } },
      { id: 'owner2', data: { notificationPrefs: { master: false } } },
      { id: 'owner3', data: {} },
    ];
    fs.devices = { owner1: [{ id: 'a', data: { token: 't1' } }], owner2: [{ id: 'b', data: { token: 't2' } }], owner3: [{ id: 'c', data: { token: 't3' } }] };
    const { processor, fcmCalls } = setup([[orderDoc('o1')]], { fs });
    await processor.run();
    expect(fcmCalls().map((c) => c.body.message.token)).toEqual(['t3']);
  });

  it('buyer status push respects ORDER_UPDATES and master', async () => {
    const fs = new FakeFs();
    fs.users.buyer1.data.notificationPrefs = { master: true, types: { ORDER_UPDATES: false } };
    const first = setup([[orderDoc('o1', { status: 'ACCEPTED' })]], { fs });
    await first.processor.run();
    expect(first.fcmCalls()).toHaveLength(0);

    const fs2 = new FakeFs();
    const second = setup([[orderDoc('o1', { status: 'ACCEPTED' })]], { fs: fs2 });
    await second.processor.run();
    expect(second.fcmCalls()).toHaveLength(1);
    expect(second.fcmCalls()[0].body.message.data).toMatchObject({ kind: 'ORDER_STATUS', status: 'ACCEPTED', title: 'Order accepted' });
    expect(second.fcmCalls()[0].body.message.data).not.toHaveProperty('customerName');
  });

  it('deletes device docs whose token FCM reports as UNREGISTERED', async () => {
    const { processor, fs, fcmCalls } = setup([[orderDoc('o1')]], { handler: deadTokenResponse });
    const summary = await processor.run();
    expect(fcmCalls()).toHaveLength(1);
    expect(fs.deleted).toEqual(['owner1/od1']);
    expect(summary.deadTokens).toBe(1);
    expect(fs.cursor.orderId).toBe('o1');
  });

  it('walk-in orders send nothing', async () => {
    const { processor, fetchFn } = setup([[orderDoc('o1', { channel: 'walk_in', status: 'COMPLETED' })]]);
    await processor.run();
    expect(fetchFn.calls).toHaveLength(0);
  });
});

describe('email', () => {
  it('out for delivery sends the push and the on-the-way email', async () => {
    const { processor, brevoCalls, fcmCalls } = setup([[orderDoc('o1', { status: 'OUT_FOR_DELIVERY' })]]);
    const summary = await processor.run();
    expect(fcmCalls()).toHaveLength(1);
    expect(brevoCalls()).toHaveLength(1);
    expect(summary.emails).toBe(1);
    const body = brevoCalls()[0].body;
    expect(body.to).toEqual([{ email: 'maria@example.com', name: 'Maria Santos' }]);
    expect(body.sender).toEqual({ email: 'noreply@example.com', name: 'H2OK' });
    expect(body.htmlContent).toContain('https://push.example.dev/email/track.png');
    expect(brevoCalls()[0].headers['api-key']).toBe('brevo-key');
  });

  it('completed delivery sends the receipt; pickup does not', async () => {
    const delivered = setup([[orderDoc('o1', { status: 'COMPLETED' })]]);
    await delivered.processor.run();
    expect(delivered.brevoCalls()[0].body.subject).toContain('WR-0142');
    expect(delivered.brevoCalls()[0].body.htmlContent).toContain('₱150.00');
    const pickup = setup([[orderDoc('o2', { status: 'COMPLETED', fulfilment: 'pickup' })]]);
    await pickup.processor.run();
    expect(pickup.brevoCalls()).toHaveLength(0);
  });

  it('email switches gate each email type', async () => {
    const fs = new FakeFs();
    fs.users.buyer1.data.notificationPrefs = { email: { ON_THE_WAY: false, DELIVERED: true } };
    const off = setup([[orderDoc('o1', { status: 'OUT_FOR_DELIVERY' })]], { fs });
    await off.processor.run();
    expect(off.brevoCalls()).toHaveLength(0);
    expect(off.fcmCalls()).toHaveLength(1);
    const fs2 = new FakeFs();
    fs2.users.buyer1.data.notificationPrefs = { email: { ON_THE_WAY: false, DELIVERED: true } };
    const on = setup([[orderDoc('o1', { status: 'COMPLETED' })]], { fs: fs2 });
    await on.processor.run();
    expect(on.brevoCalls()).toHaveLength(1);
  });

  it('skips email when Brevo is not configured or the address is missing, and logs no address', async () => {
    const unconfigured = setup([[orderDoc('o1', { status: 'OUT_FOR_DELIVERY' })]], { mailerConfigured: false });
    await unconfigured.processor.run();
    expect(unconfigured.brevoCalls()).toHaveLength(0);
    expect(unconfigured.fs.cursor.orderId).toBe('o1');
    const fs = new FakeFs();
    fs.users.buyer1.data.email = '';
    const noAddress = setup([[orderDoc('o1', { status: 'OUT_FOR_DELIVERY' })]], { fs });
    await noAddress.processor.run();
    expect(noAddress.brevoCalls()).toHaveLength(0);
    expect(JSON.stringify(unconfigured.logs)).not.toContain('@');
  });
});

describe('skip reasons are logged without personal data', () => {
  it('names why an email was not sent', async () => {
    const fs = new FakeFs();
    fs.users.buyer1.data.email = '';
    const noAddress = setup([[orderDoc('o1', { status: 'OUT_FOR_DELIVERY' })]], { fs });
    await noAddress.processor.run();
    expect(noAddress.logs.join(' | ')).toContain('order o1: OUT_FOR_DELIVERY, 1 push, 1 email');
    expect(noAddress.logs.join(' | ')).toContain('order o1: email skipped, buyer has no valid email address');

    const fs2 = new FakeFs();
    fs2.users.buyer1.data.notificationPrefs = { email: { ON_THE_WAY: false } };
    const off = setup([[orderDoc('o1', { status: 'OUT_FOR_DELIVERY' })]], { fs: fs2 });
    await off.processor.run();
    expect(off.logs.join(' | ')).toContain('order o1: email ON_THE_WAY off in buyer settings');
    expect(JSON.stringify([noAddress.logs, off.logs])).not.toContain('@');
  });

  it('names an event that was too old', async () => {
    const old = setup([[orderDoc('o1', {}, iso(-MAX_EVENT_AGE_MS - 1000))]]);
    await old.processor.run();
    expect(old.logs).toContain('order o1: skipped, event too old');
  });
});

describe('idempotency and failures', () => {
  it('does not resend the same order at the same eventAt', async () => {
    const doc = orderDoc('o1', {}, iso(-2000));
    const { processor, fs, fcmCalls } = setup([[doc], [doc]]);
    await processor.run();
    fs.cursor = { eventAt: iso(-60000), orderId: 'old' }; // simulate a lost cursor write
    await processor.run();
    expect(fcmCalls()).toHaveLength(1);
  });

  it('does not repeat the same order, even in a fresh processor, via the sent marker', async () => {
    const fs = new FakeFs();
    const first = setup([[orderDoc('o1', {}, iso(-2000))]], { fs });
    await first.processor.run();
    fs.cursor = { eventAt: iso(-60000), orderId: 'old' };
    const second = setup([[orderDoc('o1', {}, iso(-2000))]], { fs });
    await second.processor.run();
    expect(second.fcmCalls()).toHaveLength(0);
  });

  it('a payment-only change (same status, new eventAt) does not send a second NEW_ORDER', async () => {
    const fs = new FakeFs();
    const first = setup([[orderDoc('o1', {}, iso(-5000))]], { fs });
    await first.processor.run();
    const second = setup([[orderDoc('o1', { paymentStatus: 'PAID' }, iso(-2000))]], { fs, cursor: { eventAt: iso(-5000), orderId: 'o1' } });
    await second.processor.run();
    expect(second.fcmCalls()).toHaveLength(0);
    expect(fs.cursor.eventAt).toBe(iso(-2000));
  });

  it('a later status change is still sent', async () => {
    const fs = new FakeFs();
    const first = setup([[orderDoc('o1', {}, iso(-5000))]], { fs });
    await first.processor.run();
    const second = setup([[orderDoc('o1', { status: 'ACCEPTED' }, iso(-2000))]], { fs, cursor: { eventAt: iso(-5000), orderId: 'o1' } });
    await second.processor.run();
    expect(second.fcmCalls()).toHaveLength(1);
  });

  it('announces nothing for events older than the age limit but still moves the cursor', async () => {
    const stale = orderDoc('o1', {}, iso(-MAX_EVENT_AGE_MS - 1000));
    const { processor, fs, fetchFn } = setup([[stale]]);
    await processor.run();
    expect(fetchFn.calls).toHaveLength(0);
    expect(fs.cursor.orderId).toBe('o1');
  });

  it('a temporary FCM failure stops before that order so the next run retries it', async () => {
    const { processor, fs } = setup(
      [[orderDoc('o1', { channel: 'walk_in' }, iso(-4000)), orderDoc('o2', {}, iso(-3000)), orderDoc('o3', {}, iso(-2000))]],
      { handler: () => jsonResponse({ error: {} }, 503) },
    );
    const summary = await processor.run();
    expect(summary.stoppedEarly).toBe(true);
    expect(fs.cursor).toEqual({ eventAt: iso(-4000), orderId: 'o1' });
    expect(fs.sent.o2).toBeUndefined();
  });

  it('a permanent send failure is logged and the order is not retried forever', async () => {
    const { processor, fs, logs } = setup([[orderDoc('o1')]], { handler: () => jsonResponse({ error: {} }, 403) });
    await processor.run();
    expect(fs.cursor.orderId).toBe('o1');
    expect(logs.join(' ')).toContain('HTTP 403');
  });

  it('stops early when the subrequest budget runs low', async () => {
    const fs = new FakeFs();
    fs.cursor = { eventAt: iso(-60000), orderId: 'old' };
    fs.pages = [[orderDoc('o1', { channel: 'walk_in' }, iso(-3000)), orderDoc('o2', { channel: 'walk_in' }, iso(-2000))]];
    const { processor } = makeProcessor({ fs });
    const levels = [MIN_BUDGET_PER_ORDER, MIN_BUDGET_PER_ORDER - 1];
    processor.budget = { remaining: () => levels.shift() };
    const summary = await processor.run();
    expect(summary.stoppedEarly).toBe(true);
    expect(summary.orders).toBe(1);
    expect(fs.cursor).toEqual({ eventAt: iso(-3000), orderId: 'o1' });
  });
});
