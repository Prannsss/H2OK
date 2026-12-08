import { FcmSender } from '../src/fcm.js';
import { BrevoMailer } from '../src/brevo.js';
import { OrderProcessor } from '../src/processor.js';

export const NOW = Date.parse('2026-12-08T10:00:00.000Z');
export const iso = (offsetMs) => new Date(NOW + offsetMs).toISOString();

/** A throwaway RSA key in PEM (PKCS8) form. Never a real credential. */
export async function throwawayKey() {
  const pair = await crypto.subtle.generateKey(
    { name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' },
    true,
    ['sign', 'verify'],
  );
  const der = new Uint8Array(await crypto.subtle.exportKey('pkcs8', pair.privateKey));
  let binary = '';
  for (const b of der) binary += String.fromCharCode(b);
  const body = btoa(binary).replace(/(.{64})/g, '$1\n');
  return { pem: `-----BEGIN PRIVATE KEY-----\n${body}\n-----END PRIVATE KEY-----\n`, publicKey: pair.publicKey };
}

export function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json' } });
}

/** A fetch mock that records calls; `handler(url, init)` returns a Response (or undefined for 200 {}). */
export function mockFetch(handler) {
  const calls = [];
  const fn = async (url, init = {}) => {
    const call = { url: String(url), method: init.method || 'GET', headers: init.headers || {}, body: init.body ? safeJson(init.body) : undefined };
    calls.push(call);
    const result = await handler(call);
    return result || jsonResponse({});
  };
  fn.calls = calls;
  return fn;
}

function safeJson(text) {
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

/** Builds a decoded order document as the Firestore client would hand it over. */
export function orderDoc(id, fields = {}, eventAt = iso(-1000)) {
  return {
    id,
    path: `orders/${id}`,
    data: {
      number: 'WR-0142',
      channel: 'app',
      fulfilment: 'delivery',
      status: 'PENDING',
      paymentMethod: 'CASH',
      total: 15000,
      customerName: 'Maria Santos',
      buyerUid: 'buyer1',
      lines: [{ name: 'Purified 5 gal', qty: 3, unitPrice: 5000 }],
      eventAt,
      ...fields,
    },
  };
}

/** In-memory stand-in for FirestoreClient. */
export class FakeFs {
  constructor() {
    this.cursor = null;
    this.setCursorCalls = [];
    this.pages = [];
    this.queries = [];
    this.owners = [{ id: 'owner1', data: { role: 'owner' } }];
    this.users = { buyer1: { id: 'buyer1', data: { role: 'buyer', email: 'maria@example.com', fullName: 'Maria Santos' } } };
    this.devices = {
      owner1: [{ id: 'od1', data: { token: 'owner-token-1' } }],
      buyer1: [{ id: 'bd1', data: { token: 'buyer-token-1' } }],
    };
    this.sent = {};
    this.deleted = [];
  }

  async getCursor() {
    return this.cursor;
  }

  async setCursor(cursor) {
    this.cursor = cursor;
    this.setCursorCalls.push(cursor);
  }

  async queryOrdersAfter(cursor) {
    this.queries.push(cursor);
    return this.pages.shift() || [];
  }

  async listOwners() {
    return this.owners;
  }

  async getUser(uid) {
    return this.users[uid] || null;
  }

  async listDevices(uid) {
    return this.devices[uid] || [];
  }

  async deleteDevice(uid, id) {
    this.deleted.push(`${uid}/${id}`);
  }

  async getSent(orderId) {
    return this.sent[orderId] || null;
  }

  async putSent(orderId, status, eventAt) {
    this.sent[orderId] = { status, eventAt };
  }
}

/** Processor wired to a FakeFs and a mock fetch for FCM and Brevo. */
export function makeProcessor({ fs = new FakeFs(), handler, mailerConfigured = true, publicBaseUrl = 'https://push.example.dev' } = {}) {
  const fetchFn = mockFetch(handler || (() => jsonResponse({ name: 'ok' })));
  const provider = { getToken: async () => 'access-token' };
  const logs = [];
  const processor = new OrderProcessor({
    fs,
    fcm: new FcmSender('h2ok-test', provider, fetchFn),
    mailer: new BrevoMailer(mailerConfigured ? 'brevo-key' : '', mailerConfigured ? 'noreply@example.com' : '', 'H2OK', fetchFn),
    publicBaseUrl,
    nowMs: () => NOW,
    log: (m) => logs.push(m),
  });
  return { processor, fs, fetchFn, logs, fcmCalls: () => fetchFn.calls.filter((c) => c.url.includes('fcm.googleapis.com')), brevoCalls: () => fetchFn.calls.filter((c) => c.url.includes('brevo.com')) };
}
