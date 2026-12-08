// Brevo transactional email API v3.

const BREVO_URL = 'https://api.brevo.com/v3/smtp/email';
const DEFAULT_SENDER_NAME = 'H2OK';

/** Request body for one email. */
export function buildBrevoPayload({ senderEmail, senderName, toEmail, toName, subject, html, text }) {
  const to = { email: toEmail };
  if (toName) to.name = toName;
  return {
    sender: { email: senderEmail, name: senderName || DEFAULT_SENDER_NAME },
    to: [to],
    subject,
    htmlContent: html,
    textContent: text,
  };
}

export class BrevoMailer {
  constructor(apiKey, senderEmail, senderName, fetchFn) {
    this.apiKey = apiKey;
    this.senderEmail = senderEmail;
    this.senderName = senderName;
    this.fetchFn = fetchFn;
  }

  /** True when the API key and the sender address are both set. */
  get configured() {
    return Boolean(this.apiKey && this.senderEmail);
  }

  /** Sends one email. Returns { ok: true } or { ok: false, transient, status }. */
  async send({ toEmail, toName, subject, html, text }) {
    const response = await this.fetchFn(BREVO_URL, {
      method: 'POST',
      headers: { 'api-key': this.apiKey, 'content-type': 'application/json', accept: 'application/json' },
      body: JSON.stringify(
        buildBrevoPayload({ senderEmail: this.senderEmail, senderName: this.senderName, toEmail, toName, subject, html, text }),
      ),
    });
    if (response.ok) return { ok: true };
    return { ok: false, status: response.status, transient: response.status >= 500 || response.status === 429 };
  }
}
