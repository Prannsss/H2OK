// Google OAuth for a service account: sign a JWT with WebCrypto (RS256) and exchange it for an access token.

export const SCOPES = [
  'https://www.googleapis.com/auth/datastore',
  'https://www.googleapis.com/auth/firebase.messaging',
];
const DEFAULT_TOKEN_URI = 'https://oauth2.googleapis.com/token';
const JWT_LIFETIME_SECONDS = 3600;
const REFRESH_MARGIN_SECONDS = 120;

function base64Url(bytes) {
  let binary = '';
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function textBase64Url(text) {
  return base64Url(new TextEncoder().encode(text));
}

function pemToDer(pem) {
  const body = pem.replace(/-----[A-Z ]+-----/g, '').replace(/\s+/g, '');
  const binary = atob(body);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

/** Parses the FIREBASE_SERVICE_ACCOUNT secret. Throws a clear error that never includes the secret. */
export function parseServiceAccount(raw) {
  if (!raw) throw new Error('FIREBASE_SERVICE_ACCOUNT is not set');
  let account;
  try {
    account = JSON.parse(raw);
  } catch {
    throw new Error('FIREBASE_SERVICE_ACCOUNT is not valid JSON');
  }
  for (const key of ['project_id', 'client_email', 'private_key']) {
    if (!account[key]) throw new Error(`FIREBASE_SERVICE_ACCOUNT is missing "${key}"`);
  }
  return account;
}

/** Builds the signed JWT assertion (header.payload.signature). */
export async function buildJwt(account, nowSeconds) {
  const header = { alg: 'RS256', typ: 'JWT' };
  const claims = {
    iss: account.client_email,
    scope: SCOPES.join(' '),
    aud: account.token_uri || DEFAULT_TOKEN_URI,
    iat: nowSeconds,
    exp: nowSeconds + JWT_LIFETIME_SECONDS,
  };
  const unsigned = `${textBase64Url(JSON.stringify(header))}.${textBase64Url(JSON.stringify(claims))}`;
  const key = await crypto.subtle.importKey(
    'pkcs8',
    pemToDer(account.private_key),
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
    false,
    ['sign'],
  );
  const signature = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, new TextEncoder().encode(unsigned));
  return `${unsigned}.${base64Url(new Uint8Array(signature))}`;
}

/** Hands out access tokens, caching one in memory until shortly before it expires. */
export class TokenProvider {
  constructor(account, fetchFn, nowMs = () => Date.now()) {
    this.account = account;
    this.fetchFn = fetchFn;
    this.nowMs = nowMs;
    this.token = null;
    this.expiresAtMs = 0;
  }

  async getToken() {
    const now = this.nowMs();
    if (this.token && now < this.expiresAtMs - REFRESH_MARGIN_SECONDS * 1000) {
      return this.token;
    }
    const assertion = await buildJwt(this.account, Math.floor(now / 1000));
    const response = await this.fetchFn(this.account.token_uri || DEFAULT_TOKEN_URI, {
      method: 'POST',
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
        assertion,
      }).toString(),
    });
    if (!response.ok) {
      throw new Error(`Google token request failed with HTTP ${response.status}`);
    }
    const json = await response.json();
    if (!json.access_token) throw new Error('Google token response had no access_token');
    this.token = json.access_token;
    this.expiresAtMs = now + (Number(json.expires_in) || JWT_LIFETIME_SECONDS) * 1000;
    return this.token;
  }
}
