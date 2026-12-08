// Firestore REST client: only the few calls the Worker needs.

import { decodeDocument, stringValue, timestampValue } from './values.js';

export const ORDER_PAGE_SIZE = 100;
const CURSOR_PATH = 'system/pushCursor';
const SENT_COLLECTION = 'system/pushState/sent';
const LAST_RUN_PATH = 'system/pushLastRun';

/** A failed Firestore call. `status` is the HTTP status (never includes tokens). */
export class FirestoreError extends Error {
  constructor(message, status) {
    super(message);
    this.name = 'FirestoreError';
    this.status = status;
  }
}

export class FirestoreClient {
  constructor(projectId, tokenProvider, fetchFn) {
    this.projectId = projectId;
    this.tokenProvider = tokenProvider;
    this.fetchFn = fetchFn;
    this.root = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents`;
  }

  async request(method, url, body) {
    const token = await this.tokenProvider.getToken();
    const response = await this.fetchFn(url, {
      method,
      headers: {
        authorization: `Bearer ${token}`,
        'content-type': 'application/json',
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    if (response.status === 404) return null;
    if (!response.ok) {
      throw new FirestoreError(`Firestore ${method} failed with HTTP ${response.status}`, response.status);
    }
    const text = await response.text();
    return text ? JSON.parse(text) : {};
  }

  /** Returns the decoded document, or null when it does not exist. */
  async getDocument(path) {
    const doc = await this.request('GET', `${this.root}/${path}`);
    return doc && doc.name ? decodeDocument(doc) : null;
  }

  /** Lists every document of a collection path such as users/abc/devices. */
  async listDocuments(path) {
    const docs = [];
    let pageToken = '';
    do {
      const url = `${this.root}/${path}?pageSize=300${pageToken ? `&pageToken=${encodeURIComponent(pageToken)}` : ''}`;
      const page = await this.request('GET', url);
      if (!page) break;
      for (const raw of page.documents || []) docs.push(decodeDocument(raw));
      pageToken = page.nextPageToken || '';
    } while (pageToken);
    return docs;
  }

  /** Runs a structured query and returns the decoded documents. */
  async runQuery(structuredQuery) {
    const rows = await this.request('POST', `${this.root}:runQuery`, { structuredQuery });
    return (rows || []).filter((row) => row.document).map((row) => decodeDocument(row.document));
  }

  async patchDocument(path, fields) {
    const mask = Object.keys(fields)
      .map((key) => `updateMask.fieldPaths=${encodeURIComponent(key)}`)
      .join('&');
    await this.request('PATCH', `${this.root}/${path}?${mask}`, { fields });
  }

  async deleteDocument(path) {
    await this.request('DELETE', `${this.root}/${path}`);
  }

  /** system/pushCursor as { eventAt, orderId }, or null on the very first run. */
  async getCursor() {
    const doc = await this.getDocument(CURSOR_PATH);
    if (!doc || !doc.data.eventAt) return null;
    return { eventAt: doc.data.eventAt, orderId: doc.data.orderId || '' };
  }

  async setCursor(cursor, nowIso) {
    await this.patchDocument(CURSOR_PATH, {
      eventAt: timestampValue(cursor.eventAt),
      orderId: stringValue(cursor.orderId || ''),
      updatedAt: timestampValue(nowIso),
    });
  }

  /**
   * Orders after the cursor, oldest event first: eventAt ascending, document name ascending as the tie
   * breaker. The start point is exclusive, so the order the cursor points at is not returned again.
   */
  async queryOrdersAfter(cursor, limit = ORDER_PAGE_SIZE) {
    const values = [timestampValue(cursor.eventAt)];
    if (cursor.orderId) {
      values.push({ referenceValue: `projects/${this.projectId}/databases/(default)/documents/orders/${cursor.orderId}` });
    }
    return this.runQuery({
      from: [{ collectionId: 'orders' }],
      orderBy: [
        { field: { fieldPath: 'eventAt' }, direction: 'ASCENDING' },
        { field: { fieldPath: '__name__' }, direction: 'ASCENDING' },
      ],
      startAt: { values, before: false },
      limit,
    });
  }

  /** All users whose role is 'owner'. */
  async listOwners() {
    return this.runQuery({
      from: [{ collectionId: 'users' }],
      where: {
        fieldFilter: { field: { fieldPath: 'role' }, op: 'EQUAL', value: stringValue('owner') },
      },
    });
  }

  async getUser(uid) {
    return this.getDocument(`users/${uid}`);
  }

  async listDevices(uid) {
    return this.listDocuments(`users/${uid}/devices`);
  }

  async deleteDevice(uid, deviceId) {
    await this.deleteDocument(`users/${uid}/devices/${deviceId}`);
  }

  /** What was last notified for an order: { status, eventAt } or null. */
  /** Saves what the latest run did (counts, order ids and HTTP statuses only; never tokens or emails). */
  async setLastRun({ at, ok, summary, notes }) {
    await this.patchDocument(LAST_RUN_PATH, {
      at: timestampValue(at),
      ok: { booleanValue: Boolean(ok) },
      summary: stringValue(summary || ''),
      notes: { arrayValue: { values: (notes || []).map((n) => stringValue(n)) } },
    });
  }

  /** The latest run's record, or null. */
  async getLastRun() {
    const doc = await this.getDocument(LAST_RUN_PATH);
    if (!doc) return null;
    return {
      at: doc.data.at || null,
      ok: doc.data.ok === true,
      summary: doc.data.summary || '',
      notes: Array.isArray(doc.data.notes) ? doc.data.notes : [],
    };
  }

  async getSent(orderId) {
    const doc = await this.getDocument(`${SENT_COLLECTION}/${orderId}`);
    return doc ? { status: doc.data.status || '', eventAt: doc.data.eventAt || '' } : null;
  }

  async putSent(orderId, status, eventAt, nowIso) {
    await this.patchDocument(`${SENT_COLLECTION}/${orderId}`, {
      status: stringValue(status),
      eventAt: timestampValue(eventAt),
      updatedAt: timestampValue(nowIso),
    });
  }
}
