import { describe, expect, it } from 'vitest';
import { buildFcmMessage, FcmSender, isDeadToken } from '../src/fcm.js';
import { BrevoMailer, buildBrevoPayload } from '../src/brevo.js';
import { deliveredEmail, onTheWayEmail } from '../src/emailTemplates.js';
import { jsonResponse, mockFetch, orderDoc } from './helpers.js';

const provider = { getToken: async () => 'access-token' };

describe('FCM', () => {
  it('builds a data-only, high priority message with string values', () => {
    const body = buildFcmMessage('tok', { kind: 'NEW_ORDER', count: 3, empty: null });
    expect(body).toEqual({
      message: { token: 'tok', data: { kind: 'NEW_ORDER', count: '3', empty: '' }, android: { priority: 'HIGH' } },
    });
    expect(body.message).not.toHaveProperty('notification');
  });

  it('posts to the project messages:send endpoint with a bearer token', async () => {
    const fetchFn = mockFetch(() => jsonResponse({ name: 'projects/p/messages/1' }));
    const result = await new FcmSender('h2ok-test', provider, fetchFn).send('tok', { kind: 'ORDER_STATUS' });
    expect(result).toEqual({ ok: true });
    expect(fetchFn.calls[0].url).toBe('https://fcm.googleapis.com/v1/projects/h2ok-test/messages:send');
    expect(fetchFn.calls[0].headers.authorization).toBe('Bearer access-token');
  });

  it('recognises dead tokens', () => {
    expect(isDeadToken(404, { error: { status: 'NOT_FOUND', details: [{ errorCode: 'UNREGISTERED' }] } })).toBe(true);
    expect(
      isDeadToken(400, {
        error: { status: 'INVALID_ARGUMENT', details: [{ fieldViolations: [{ field: 'message.token' }] }] },
      }),
    ).toBe(true);
    expect(isDeadToken(400, { error: { status: 'INVALID_ARGUMENT', message: 'The registration token is not a valid FCM registration token' } })).toBe(true);
    expect(isDeadToken(400, { error: { status: 'INVALID_ARGUMENT', message: 'Invalid JSON payload' } })).toBe(false);
    expect(isDeadToken(500, { error: { status: 'INTERNAL' } })).toBe(false);
    expect(isDeadToken(500, null)).toBe(false);
  });

  it('reports dead and transient failures differently', async () => {
    const dead = new FcmSender('p', provider, mockFetch(() => jsonResponse({ error: { status: 'NOT_FOUND', details: [{ errorCode: 'UNREGISTERED' }] } }, 404)));
    expect(await dead.send('t', {})).toEqual({ ok: false, dead: true });
    const down = new FcmSender('p', provider, mockFetch(() => jsonResponse({ error: {} }, 503)));
    expect(await down.send('t', {})).toMatchObject({ ok: false, dead: false, transient: true });
    const denied = new FcmSender('p', provider, mockFetch(() => new Response('nope', { status: 403 })));
    expect(await denied.send('t', {})).toMatchObject({ ok: false, dead: false, transient: false });
  });
});

describe('Brevo', () => {
  it('builds the transactional payload', () => {
    expect(
      buildBrevoPayload({ senderEmail: 'a@b.co', senderName: '', toEmail: 'x@y.co', toName: 'Maria', subject: 'S', html: '<p>h</p>', text: 't' }),
    ).toEqual({
      sender: { email: 'a@b.co', name: 'H2OK' },
      to: [{ email: 'x@y.co', name: 'Maria' }],
      subject: 'S',
      htmlContent: '<p>h</p>',
      textContent: 't',
    });
  });

  it('posts with the api-key header', async () => {
    const fetchFn = mockFetch(() => jsonResponse({ messageId: 'm' }, 201));
    const mailer = new BrevoMailer('secret-key', 'a@b.co', 'H2OK', fetchFn);
    expect(mailer.configured).toBe(true);
    expect(await mailer.send({ toEmail: 'x@y.co', toName: 'M', subject: 'S', html: 'h', text: 't' })).toEqual({ ok: true });
    expect(fetchFn.calls[0].url).toBe('https://api.brevo.com/v3/smtp/email');
    expect(fetchFn.calls[0].headers['api-key']).toBe('secret-key');
  });

  it('is not configured without a key or sender', () => {
    expect(new BrevoMailer('', 'a@b.co', 'H2OK', mockFetch(() => null)).configured).toBe(false);
    expect(new BrevoMailer('k', '', 'H2OK', mockFetch(() => null)).configured).toBe(false);
  });
});

describe('email templates', () => {
  it('on the way: image, brand color, text alternative, escaping', () => {
    const mail = onTheWayEmail({ fullName: 'Maria <b>Santos', orderNumber: 'WR-0142', imageUrl: 'https://push.example.dev/email/track.png' });
    expect(mail.subject).toContain('WR-0142');
    expect(mail.html).toContain('https://push.example.dev/email/track.png');
    expect(mail.html).toContain('#016493');
    expect(mail.html).toContain('viewport');
    expect(mail.html).not.toContain('<b>Santos');
    expect(mail.html).toContain('Hi Maria,');
    expect(mail.text).toContain('Your water is on the way');
    expect(mail.text).not.toContain('<');
  });

  it('on the way without an image url leaves the picture out', () => {
    expect(onTheWayEmail({ fullName: '', orderNumber: 'WR-1', imageUrl: '' }).html).not.toContain('<img');
  });

  it('delivered: receipt with items, total, payment method', () => {
    const order = orderDoc('o1', {
      status: 'COMPLETED',
      total: 125050,
      paymentMethod: 'GCASH',
      deliveryFee: 2000,
      lines: [
        { name: 'Purified 5 gal', qty: 2, unitPrice: 6000 },
        { name: 'Alkaline 5 gal', qty: 1, unitPrice: 12000 },
      ],
    }).data;
    const mail = deliveredEmail({ fullName: 'Maria Santos', orderNumber: 'WR-0142', order });
    expect(mail.html).toContain('2 × Purified 5 gal');
    expect(mail.html).toContain('₱120.00');
    expect(mail.html).toContain('₱1,250.50');
    expect(mail.html).toContain('GCash');
    expect(mail.html).toContain('Delivery fee');
    expect(mail.text).toContain('Total  ₱1,250.50');
    expect(mail.text).toContain('Payment  GCash');
    expect(mail.text).toContain('2 x Purified 5 gal  ₱120.00');
  });
});
