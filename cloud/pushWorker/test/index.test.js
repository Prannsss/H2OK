import { afterEach, describe, expect, it, vi } from 'vitest';
import worker, { withBudget } from '../src/index.js';
import { jsonResponse, throwawayKey } from './helpers.js';

async function env() {
  const { pem } = await throwawayKey();
  return {
    FIREBASE_SERVICE_ACCOUNT: JSON.stringify({ project_id: 'h2ok-test', client_email: 'w@h2ok-test.iam.gserviceaccount.com', private_key: pem }),
    BREVO_API_KEY: 'brevo-secret',
  };
}

afterEach(() => vi.unstubAllGlobals());

describe('Worker routes', () => {
  it('GET /health returns ok and the cursor without secrets', async () => {
    const environment = await env();
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url) => {
        if (String(url).includes('oauth2')) return jsonResponse({ access_token: 'tok', expires_in: 3600 });
        if (String(url).includes('pushLastRun')) return jsonResponse({}, 404);
        return jsonResponse({ name: 'projects/h2ok-test/databases/(default)/documents/system/pushCursor', fields: { eventAt: { timestampValue: '2026-12-08T10:00:00Z' } } });
      }),
    );
    const response = await worker.fetch(new Request('https://x.dev/health'), environment);
    expect(response.status).toBe(200);
    const text = await response.text();
    expect(JSON.parse(text)).toEqual({ ok: true, cursor: '2026-12-08T10:00:00Z', lastRun: null });
    expect(text).not.toContain('brevo-secret');
    expect(text).not.toContain('PRIVATE');
  });

  it('GET /health reports a problem as 503, not a crash', async () => {
    const response = await worker.fetch(new Request('https://x.dev/health'), { FIREBASE_SERVICE_ACCOUNT: '' });
    expect(response.status).toBe(503);
    expect((await response.json()).ok).toBe(false);
  });

  it('GET /health shows the last run record', async () => {
    const environment = await env();
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url) => {
        if (String(url).includes('oauth2')) return jsonResponse({ access_token: 'tok', expires_in: 3600 });
        if (String(url).includes('pushLastRun')) {
          return jsonResponse({
            name: 'projects/h2ok-test/databases/(default)/documents/system/pushLastRun',
            fields: {
              at: { timestampValue: '2026-12-08T10:01:00Z' },
              ok: { booleanValue: false },
              summary: { stringValue: '' },
              notes: { arrayValue: { values: [{ stringValue: 'push run failed: HTTP 400' }] } },
            },
          });
        }
        return jsonResponse({}, 404);
      }),
    );
    const body = await (await worker.fetch(new Request('https://x.dev/health'), environment)).json();
    expect(body.cursor).toBeNull();
    expect(body.lastRun).toEqual({ at: '2026-12-08T10:01:00Z', ok: false, summary: '', notes: ['push run failed: HTTP 400'] });
  });

  it('everything else is 404', async () => {
    for (const path of ['/', '/admin', '/health/x']) {
      expect((await worker.fetch(new Request(`https://x.dev${path}`), {})).status).toBe(404);
    }
    expect((await worker.fetch(new Request('https://x.dev/health', { method: 'POST' }), {})).status).toBe(404);
  });
});

describe('scheduled run', () => {
  it('first run writes the cursor and sends nothing', async () => {
    const environment = await env();
    const calls = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url, init = {}) => {
        calls.push({ url: String(url), method: init.method || 'GET' });
        if (String(url).includes('oauth2')) return jsonResponse({ access_token: 'tok', expires_in: 3600 });
        if ((init.method || 'GET') === 'GET') return jsonResponse({}, 404);
        return jsonResponse({});
      }),
    );
    vi.spyOn(console, 'log').mockImplementation(() => {});
    await worker.scheduled({}, environment);
    expect(calls.some((c) => c.method === 'PATCH' && c.url.includes('system/pushCursor'))).toBe(true);
    expect(calls.some((c) => c.url.includes('fcm.googleapis.com') || c.url.includes('brevo.com'))).toBe(false);
  });

  it('records each run in system/pushLastRun with its outcome', async () => {
    const environment = await env();
    const patches = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url, init = {}) => {
        if (String(url).includes('oauth2')) return jsonResponse({ access_token: 'tok', expires_in: 3600 });
        if ((init.method || 'GET') === 'PATCH') patches.push({ url: String(url), body: JSON.parse(init.body) });
        if ((init.method || 'GET') === 'GET') return jsonResponse({}, 404);
        return jsonResponse({});
      }),
    );
    vi.spyOn(console, 'log').mockImplementation(() => {});
    await worker.scheduled({}, environment);
    const record = patches.find((p) => p.url.includes('system/pushLastRun'));
    expect(record).toBeDefined();
    expect(record.body.fields.ok).toEqual({ booleanValue: true });
    expect(JSON.parse(record.body.fields.summary.stringValue).firstRun).toBe(true);
    expect(JSON.stringify(record.body)).not.toContain('brevo-secret');
  });

  it('a failed run is recorded with its error message', async () => {
    const environment = await env();
    const patches = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (url, init = {}) => {
        if (String(url).includes('oauth2')) return jsonResponse({ access_token: 'tok', expires_in: 3600 });
        if ((init.method || 'GET') === 'PATCH') {
          patches.push({ url: String(url), body: JSON.parse(init.body) });
          return jsonResponse({});
        }
        return jsonResponse({ error: { status: 'INVALID_ARGUMENT' } }, 400);
      }),
    );
    vi.spyOn(console, 'error').mockImplementation(() => {});
    vi.spyOn(console, 'log').mockImplementation(() => {});
    await worker.scheduled({}, environment);
    const record = patches.find((p) => p.url.includes('system/pushLastRun'));
    expect(record.body.fields.ok).toEqual({ booleanValue: false });
    expect(record.body.fields.notes.arrayValue.values[0].stringValue).toMatch(/^push run failed: /);
  });

  it('a failing run is logged without throwing', async () => {
    const errors = vi.spyOn(console, 'error').mockImplementation(() => {});
    await expect(worker.scheduled({}, { FIREBASE_SERVICE_ACCOUNT: '' })).resolves.toBeUndefined();
    expect(errors).toHaveBeenCalled();
  });
});

describe('subrequest budget', () => {
  it('counts calls and refuses past the limit', async () => {
    const budgeted = withBudget(async () => 'ok', 2);
    expect(budgeted.remaining()).toBe(2);
    await budgeted();
    await budgeted();
    expect(budgeted.remaining()).toBe(0);
    await expect(budgeted()).rejects.toThrow('Subrequest limit');
  });
});
