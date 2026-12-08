// Firebase Cloud Messaging HTTP v1: data-only messages with high Android priority.

/** Builds the request body for one device token. Data values must all be strings. */
export function buildFcmMessage(token, data) {
  const strings = {};
  for (const [key, value] of Object.entries(data)) strings[key] = String(value ?? '');
  return {
    message: {
      token,
      data: strings,
      android: { priority: 'HIGH' },
    },
  };
}

/** True when FCM says the token is dead and the device document should be deleted. */
export function isDeadToken(status, errorBody) {
  const error = (errorBody && errorBody.error) || {};
  const details = Array.isArray(error.details) ? error.details : [];
  if (details.some((d) => d && d.errorCode === 'UNREGISTERED')) return true;
  if (status === 404 && error.status === 'NOT_FOUND') return true;
  if (status === 400 && error.status === 'INVALID_ARGUMENT') {
    const violations = details.flatMap((d) => (d && Array.isArray(d.fieldViolations) ? d.fieldViolations : []));
    if (violations.some((v) => typeof v.field === 'string' && v.field.includes('token'))) return true;
    return typeof error.message === 'string' && /registration token/i.test(error.message);
  }
  return false;
}

export class FcmSender {
  constructor(projectId, tokenProvider, fetchFn) {
    this.url = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/messages:send`;
    this.tokenProvider = tokenProvider;
    this.fetchFn = fetchFn;
  }

  /**
   * Sends one message. Returns { ok: true }, { dead: true } when the token must be deleted,
   * or { ok: false, transient } for other failures (transient = worth retrying on the next run).
   */
  async send(token, data) {
    const accessToken = await this.tokenProvider.getToken();
    const response = await this.fetchFn(this.url, {
      method: 'POST',
      headers: { authorization: `Bearer ${accessToken}`, 'content-type': 'application/json' },
      body: JSON.stringify(buildFcmMessage(token, data)),
    });
    if (response.ok) return { ok: true };
    let body = null;
    try {
      body = await response.json();
    } catch {
      body = null;
    }
    if (isDeadToken(response.status, body)) return { ok: false, dead: true };
    return { ok: false, dead: false, status: response.status, transient: response.status >= 500 || response.status === 429 };
  }
}
