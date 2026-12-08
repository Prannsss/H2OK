// Cloudflare Worker entry: a cron job that notifies about order events, plus a tiny health endpoint.
// Images under /email/ are served by the static assets binding before this code runs.

import { parseServiceAccount, TokenProvider } from './auth.js';
import { BrevoMailer } from './brevo.js';
import { FcmSender } from './fcm.js';
import { FirestoreClient } from './firestore.js';
import { OrderProcessor } from './processor.js';

/** The free plan allows 50 outgoing requests per invocation; keep a little spare. */
export const SUBREQUEST_LIMIT = 48;

/** Wraps fetch so a run can see how many outgoing requests it has left, and never exceeds the limit. */
export function withBudget(fetchFn, limit = SUBREQUEST_LIMIT) {
  let used = 0;
  const budgeted = (...args) => {
    if (used >= limit) return Promise.reject(new Error('Subrequest limit reached for this run'));
    used += 1;
    return fetchFn(...args);
  };
  budgeted.remaining = () => limit - used;
  return budgeted;
}

// Access token cache that survives between runs while the isolate stays warm.
let cachedProvider = null;
let cachedSecret = '';

function tokenProviderFor(env, fetchFn) {
  if (!cachedProvider || cachedSecret !== env.FIREBASE_SERVICE_ACCOUNT) {
    cachedProvider = new TokenProvider(parseServiceAccount(env.FIREBASE_SERVICE_ACCOUNT), fetchFn);
    cachedSecret = env.FIREBASE_SERVICE_ACCOUNT;
  }
  const provider = cachedProvider;
  // Always call through the current (budgeted) fetch.
  provider.fetchFn = fetchFn;
  return provider;
}

/** Builds the processor from the Worker environment. Exported for tests. */
export function createProcessor(env, fetchFn, nowMs = () => Date.now(), log = console.log) {
  const provider = tokenProviderFor(env, fetchFn);
  const projectId = provider.account.project_id;
  return new OrderProcessor({
    fs: new FirestoreClient(projectId, provider, fetchFn),
    fcm: new FcmSender(projectId, provider, fetchFn),
    mailer: new BrevoMailer(env.BREVO_API_KEY, env.BREVO_SENDER_EMAIL, env.BREVO_SENDER_NAME || 'H2OK', fetchFn),
    publicBaseUrl: env.PUBLIC_BASE_URL || '',
    nowMs,
    log,
    budget: typeof fetchFn.remaining === 'function' ? fetchFn : null,
  });
}

/** Most log lines kept with the last run's record. */
const MAX_NOTES = 10;

/** Saves the run's outcome for /health. Never fails the run; uses its own small request budget. */
async function recordLastRun(env, { ok, summary, notes }) {
  try {
    const fetchFn = withBudget(fetch.bind(globalThis), 3);
    const provider = tokenProviderFor(env, fetchFn);
    const client = new FirestoreClient(provider.account.project_id, provider, fetchFn);
    await client.setLastRun({ at: new Date().toISOString(), ok, summary, notes });
  } catch (error) {
    console.error(`could not record the run: ${error.message}`);
  }
}

async function health(env) {
  try {
    const fetchFn = withBudget(fetch.bind(globalThis));
    const provider = tokenProviderFor(env, fetchFn);
    const client = new FirestoreClient(provider.account.project_id, provider, fetchFn);
    const cursor = await client.getCursor();
    const lastRun = await client.getLastRun();
    return Response.json({ ok: true, cursor: cursor ? cursor.eventAt : null, lastRun });
  } catch (error) {
    return Response.json({ ok: false, error: error.message }, { status: 503 });
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === 'GET' && url.pathname === '/health') {
      return health(env);
    }
    return new Response('Not found', { status: 404 });
  },

  async scheduled(event, env) {
    const fetchFn = withBudget(fetch.bind(globalThis));
    const notes = [];
    const log = (line) => {
      console.log(line);
      if (notes.length < MAX_NOTES) notes.push(String(line).slice(0, 300));
    };
    let ok = true;
    let summaryText = '';
    try {
      const summary = await createProcessor(env, fetchFn, () => Date.now(), log).run();
      summaryText = JSON.stringify(summary);
      console.log(summaryText);
    } catch (error) {
      // Message only: the error text never contains secrets, tokens or addresses.
      ok = false;
      log(`push run failed: ${error.message}`);
    }
    await recordLastRun(env, { ok, summary: summaryText, notes });
  },
};
