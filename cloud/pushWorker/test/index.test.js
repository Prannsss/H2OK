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
      vi.fn(async (url) =>
        String(url).includes('oauth2')
          ? jsonResponse({ access_token: 'tok', expires_in: 3600 })
          : jsonResponse({ name: 'projects/h2ok-test/databases/(default)/documents/system/pushCursor', fields: { eventAt: { timestampValue: '2026-12-08T10:00:00Z' } } }),
      ),
    );
    const response = await worker.fetch(new Request('https://x.dev/health'), environment);
    expect(response.status).toBe(200);
    const text = await response.text();
    expect(JSON.parse(text)).toEqual({ ok: true, cursor: '2026-12-08T10:00:00Z' });
    expect(text).not.toContain('brevo-secret');
    expect(text).not.toContain('PRIVATE');
  });

  it('GET /health reports a problem as 503, not a crash', async () => {
    const response = await worker.fetch(new Request('https://x.dev/health'), { FIREBASE_SERVICE_ACCOUNT: '' });
    expect(response.status).toBe(503);
    expect((await response.json()).ok).toBe(false);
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
