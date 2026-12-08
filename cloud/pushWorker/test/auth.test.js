import { describe, expect, it } from 'vitest';
import { buildJwt, parseServiceAccount, SCOPES, TokenProvider } from '../src/auth.js';
import { jsonResponse, mockFetch, throwawayKey } from './helpers.js';

function decodePart(part) {
  const padded = part.replace(/-/g, '+').replace(/_/g, '/');
  return JSON.parse(atob(padded));
}

async function account() {
  const { pem, publicKey } = await throwawayKey();
  return {
    publicKey,
    account: { project_id: 'h2ok-test', client_email: 'worker@h2ok-test.iam.gserviceaccount.com', private_key: pem },
  };
}

describe('service account JWT', () => {
  it('builds a verifiable RS256 JWT with both scopes', async () => {
    const { account: acc, publicKey } = await account();
    const jwt = await buildJwt(acc, 1_800_000_000);
    const [h, p, s] = jwt.split('.');
    expect(decodePart(h)).toEqual({ alg: 'RS256', typ: 'JWT' });
    const claims = decodePart(p);
    expect(claims.iss).toBe(acc.client_email);
    expect(claims.scope).toBe(SCOPES.join(' '));
    expect(claims.scope).toContain('datastore');
    expect(claims.scope).toContain('firebase.messaging');
    expect(claims.aud).toBe('https://oauth2.googleapis.com/token');
    expect(claims.exp - claims.iat).toBe(3600);
    const sig = Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));
    const ok = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', publicKey, sig, new TextEncoder().encode(`${h}.${p}`));
    expect(ok).toBe(true);
  });

  it('rejects a bad secret without echoing it', () => {
    expect(() => parseServiceAccount('')).toThrow('not set');
    expect(() => parseServiceAccount('{nope')).toThrow('not valid JSON');
    expect(() => parseServiceAccount('{"project_id":"x"}')).toThrow('client_email');
    try {
      parseServiceAccount('{secret-text');
    } catch (error) {
      expect(error.message).not.toContain('secret-text');
    }
  });

  it('caches the access token until shortly before it expires', async () => {
    const { account: acc } = await account();
    let now = 1_000_000;
    const fetchFn = mockFetch(() => jsonResponse({ access_token: `tok-${now}`, expires_in: 3600 }));
    const provider = new TokenProvider(acc, fetchFn, () => now);
    const first = await provider.getToken();
    now += 30 * 60 * 1000;
    expect(await provider.getToken()).toBe(first);
    expect(fetchFn.calls).toHaveLength(1);
    expect(fetchFn.calls[0].url).toBe('https://oauth2.googleapis.com/token');
    now += 29 * 60 * 1000 + 1000; // inside the 2 minute refresh margin
    expect(await provider.getToken()).not.toBe(first);
    expect(fetchFn.calls).toHaveLength(2);
  });

  it('fails clearly when Google refuses', async () => {
    const { account: acc } = await account();
    const provider = new TokenProvider(acc, mockFetch(() => jsonResponse({}, 401)));
    await expect(provider.getToken()).rejects.toThrow('HTTP 401');
  });
});
