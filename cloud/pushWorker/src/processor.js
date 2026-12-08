// One scheduled run: read new order events after the cursor, send pushes and emails, move the cursor.

import { allowsEmail, allowsPush, buildPushData, decideEvents, EmailType } from './events.js';
import { deliveredEmail, onTheWayEmail } from './emailTemplates.js';
import { ORDER_PAGE_SIZE } from './firestore.js';

/** Orders whose latest event is older than this are not announced any more (a late push is just noise). */
export const MAX_EVENT_AGE_MS = 15 * 60 * 1000;
/** Most pages of 100 orders handled in one run. */
export const MAX_PAGES = 5;
/** Subrequests an order may still need; below this the run stops and the next run continues. */
export const MIN_BUDGET_PER_ORDER = 12;

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function isoOf(ms) {
  return new Date(ms).toISOString();
}

function noop() {}

export class OrderProcessor {
  /**
   * @param deps { fs, fcm, mailer, publicBaseUrl, nowMs, log, budget }
   *   fs: FirestoreClient, fcm: FcmSender, mailer: BrevoMailer,
   *   budget: optional { remaining(): number } for the free plan's subrequest limit.
   */
  constructor(deps) {
    this.fs = deps.fs;
    this.fcm = deps.fcm;
    this.mailer = deps.mailer;
    this.imageUrl = deps.publicBaseUrl ? `${deps.publicBaseUrl.replace(/\/+$/, '')}/email/track.png` : '';
    this.nowMs = deps.nowMs || (() => Date.now());
    this.log = deps.log || noop;
    this.budget = deps.budget || null;
    this.ownersCache = null;
    this.handled = new Set();
  }

  /** Runs once. Returns a small summary (counts only, nothing secret). */
  async run() {
    const summary = { firstRun: false, orders: 0, pushes: 0, emails: 0, deadTokens: 0, stoppedEarly: false };
    this.ownersCache = null;
    const start = await this.fs.getCursor();
    if (!start) {
      // First run: start from now so old orders are never announced.
      await this.fs.setCursor({ eventAt: isoOf(this.nowMs()), orderId: '' }, isoOf(this.nowMs()));
      summary.firstRun = true;
      return summary;
    }
    let cursor = start;
    for (let page = 0; page < MAX_PAGES; page++) {
      const orders = await this.fs.queryOrdersAfter(cursor, ORDER_PAGE_SIZE);
      let advanced = false;
      for (const doc of orders) {
        if (this.budget && this.budget.remaining() < MIN_BUDGET_PER_ORDER) {
          summary.stoppedEarly = true;
          break;
        }
        const outcome = await this.processOrder(doc, summary);
        if (outcome === 'retry') {
          summary.stoppedEarly = true;
          break;
        }
        summary.orders += 1;
        if (doc.data.eventAt) {
          cursor = { eventAt: doc.data.eventAt, orderId: doc.id };
          advanced = true;
        }
      }
      if (advanced) {
        await this.fs.setCursor(cursor, isoOf(this.nowMs()));
      }
      if (summary.stoppedEarly || orders.length < ORDER_PAGE_SIZE) break;
    }
    return summary;
  }

  /** Returns 'done' or 'retry' (a temporary failure: leave the cursor before this order). */
  async processOrder(doc, summary) {
    const eventAt = doc.data.eventAt;
    const key = `${doc.id}|${eventAt}`;
    if (this.handled.has(key)) return 'done';
    this.handled.add(key);
    const age = this.nowMs() - Date.parse(eventAt);
    if (!Number.isFinite(age) || age > MAX_EVENT_AGE_MS) {
      this.log(`order ${doc.id}: skipped, event too old`);
      return 'done';
    }

    const decision = decideEvents(doc.id, doc.data);
    this.log(`order ${doc.id}: ${decision.status || '?'}, ${decision.pushes.length} push, ${decision.emails.length} email`);
    if (decision.pushes.length === 0 && decision.emails.length === 0) return 'done';

    try {
      const sent = await this.fs.getSent(doc.id);
      if (sent && (sent.eventAt === eventAt || sent.status === decision.status)) {
        this.log(`order ${doc.id}: already announced`);
        return 'done';
      }

      let transient = false;
      for (const push of decision.pushes) {
        const result = await this.sendPush(doc, decision, push, summary);
        transient = transient || result;
      }
      for (const type of decision.emails) {
        const result = await this.sendEmail(doc, decision, type, summary);
        transient = transient || result;
      }
      if (transient) return 'retry';
      await this.fs.putSent(doc.id, decision.status, eventAt, isoOf(this.nowMs()));
      return 'done';
    } catch (error) {
      this.log(`order ${doc.id}: ${error.message}`);
      return 'retry';
    }
  }

  async ownerRecipients() {
    if (!this.ownersCache) this.ownersCache = await this.fs.listOwners();
    return this.ownersCache.map((owner) => ({ uid: owner.id, prefs: owner.data.notificationPrefs }));
  }

  /** Returns true when a temporary failure happened. */
  async sendPush(doc, decision, push, summary) {
    let recipients;
    if (push.audience === 'owner') {
      recipients = await this.ownerRecipients();
    } else {
      const buyerUid = doc.data.buyerUid;
      const user = await this.fs.getUser(buyerUid);
      recipients = [{ uid: buyerUid, prefs: user ? user.data.notificationPrefs : undefined }];
    }
    const data = buildPushData(doc.id, decision, push, doc.data);
    let transient = false;
    for (const recipient of recipients) {
      if (!allowsPush(recipient.prefs, push.kind)) {
        this.log(`order ${doc.id}: push off in ${push.audience} settings`);
        continue;
      }
      const devices = await this.fs.listDevices(recipient.uid);
      if (devices.length === 0) this.log(`order ${doc.id}: ${push.audience} has no registered phone`);
      for (const device of devices) {
        const token = device.data.token;
        if (typeof token !== 'string' || !token) continue;
        const result = await this.fcm.send(token, data);
        if (result.ok) {
          summary.pushes += 1;
        } else if (result.dead) {
          await this.fs.deleteDevice(recipient.uid, device.id);
          summary.deadTokens += 1;
        } else {
          this.log(`push for order ${doc.id} failed with HTTP ${result.status}`);
          transient = transient || result.transient;
        }
      }
    }
    return transient;
  }

  /** Returns true when a temporary failure happened. */
  async sendEmail(doc, decision, type, summary) {
    if (!this.mailer.configured) {
      this.log('email skipped: BREVO_API_KEY or BREVO_SENDER_EMAIL is not set');
      return false;
    }
    const user = await this.fs.getUser(doc.data.buyerUid);
    if (!user) {
      this.log(`order ${doc.id}: email skipped, buyer profile not found`);
      return false;
    }
    const address = typeof user.data.email === 'string' ? user.data.email.trim() : '';
    if (!EMAIL_PATTERN.test(address)) {
      this.log(`order ${doc.id}: email skipped, buyer has no valid email address`);
      return false;
    }
    if (!allowsEmail(user.data.notificationPrefs, type)) {
      this.log(`order ${doc.id}: email ${type} off in buyer settings`);
      return false;
    }
    const fullName = user.data.fullName || '';
    const content =
      type === EmailType.ON_THE_WAY
        ? onTheWayEmail({ fullName, orderNumber: decision.orderNumber, imageUrl: this.imageUrl })
        : deliveredEmail({ fullName, orderNumber: decision.orderNumber, order: doc.data });
    const result = await this.mailer.send({ toEmail: address, toName: fullName, ...content });
    if (result.ok) {
      summary.emails += 1;
      return false;
    }
    this.log(`email for order ${doc.id} failed with HTTP ${result.status}`);
    return result.transient;
  }
}
