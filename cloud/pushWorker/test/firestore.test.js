import { describe, expect, it } from 'vitest';
import { FirestoreClient, FirestoreError } from '../src/firestore.js';
import { jsonResponse, mockFetch } from './helpers.js';

const provider = { getToken: async () => 'access-token' };
const ROOT = 'https://firestore.googleapis.com/v1/projects/h2ok-test/databases/(default)/documents';

function client(handler) {
  const fetchFn = mockFetch(handler);
  return { fs: new FirestoreClient('h2ok-test', provider, fetchFn), fetchFn };
}

describe('FirestoreClient', () => {
  it('returns null when the cursor does not exist (first run)', async () => {
    const { fs } = client(() => jsonResponse({ error: {} }, 404));
    expect(await fs.getCursor()).toBeNull();
  });

  it('reads the cursor', async () => {
    const { fs, fetchFn } = client(() =>
      jsonResponse({
        name: 'projects/h2ok-test/databases/(default)/documents/system/pushCursor',
        fields: { eventAt: { timestampValue: '2026-12-08T10:00:00.5Z' }, orderId: { stringValue: 'abc' } },
      }),
    );
    expect(await fs.getCursor()).toEqual({ eventAt: '2026-12-08T10:00:00.5Z', orderId: 'abc' });
    expect(fetchFn.calls[0].url).toBe(`${ROOT}/system/pushCursor`);
  });

  it('writes the cursor with an update mask', async () => {
    const { fs, fetchFn } = client(() => jsonResponse({}));
    await fs.setCursor({ eventAt: '2026-12-08T10:00:00Z', orderId: 'abc' }, '2026-12-08T10:01:00Z');
    const call = fetchFn.calls[0];
    expect(call.method).toBe('PATCH');
    expect(call.url).toContain('system/pushCursor?updateMask.fieldPaths=eventAt&updateMask.fieldPaths=orderId&updateMask.fieldPaths=updatedAt');
    expect(call.body.fields.orderId).toEqual({ stringValue: 'abc' });
    expect(call.body.fields.eventAt).toEqual({ timestampValue: '2026-12-08T10:00:00Z' });
  });

  it('queries orders after the cursor, eventAt then name ascending, limit 100', async () => {
    const { fs, fetchFn } = client(() =>
      jsonResponse([
        { document: { name: 'projects/h2ok-test/databases/(default)/documents/orders/o2', fields: { status: { stringValue: 'PENDING' } } } },
        { readTime: 'x' },
      ]),
    );
    const docs = await fs.queryOrdersAfter({ eventAt: '2026-12-08T10:00:00Z', orderId: 'o1' });
    expect(docs.map((d) => d.id)).toEqual(['o2']);
    const call = fetchFn.calls[0];
    expect(call.url).toBe(`${ROOT}:runQuery`);
    const q = call.body.structuredQuery;
    expect(q.from).toEqual([{ collectionId: 'orders' }]);
    expect(q.orderBy.map((o) => [o.field.fieldPath, o.direction])).toEqual([
      ['eventAt', 'ASCENDING'],
      ['__name__', 'ASCENDING'],
    ]);
    expect(q.limit).toBe(100);
    expect(q.startAt.before).toBe(false);
    expect(q.startAt.values[0]).toEqual({ timestampValue: '2026-12-08T10:00:00Z' });
    expect(q.startAt.values[1].referenceValue).toBe('projects/h2ok-test/databases/(default)/documents/orders/o1');
  });

  it('finds owners by role and lists devices', async () => {
    const { fs, fetchFn } = client((call) =>
      call.url.endsWith(':runQuery')
        ? jsonResponse([{ document: { name: 'x/documents/users/u1', fields: { role: { stringValue: 'owner' } } } }])
        : jsonResponse({ documents: [{ name: 'x/documents/users/u1/devices/d1', fields: { token: { stringValue: 't' } } }] }),
    );
    const owners = await fs.listOwners();
    expect(owners[0].id).toBe('u1');
    expect(fetchFn.calls[0].body.structuredQuery.where.fieldFilter).toEqual({
      field: { fieldPath: 'role' },
      op: 'EQUAL',
      value: { stringValue: 'owner' },
    });
    const devices = await fs.listDevices('u1');
    expect(devices[0].data.token).toBe('t');
    expect(fetchFn.calls[1].url).toContain('/users/u1/devices?pageSize=300');
  });

  it('deletes a device document', async () => {
    const { fs, fetchFn } = client(() => jsonResponse({}));
    await fs.deleteDevice('u1', 'd1');
    expect(fetchFn.calls[0]).toMatchObject({ method: 'DELETE', url: `${ROOT}/users/u1/devices/d1` });
  });

  it('throws a FirestoreError on server failure without leaking the token', async () => {
    const { fs } = client(() => jsonResponse({}, 503));
    const error = await fs.getUser('u1').catch((e) => e);
    expect(error).toBeInstanceOf(FirestoreError);
    expect(error.status).toBe(503);
    expect(error.message).not.toContain('access-token');
  });
});
