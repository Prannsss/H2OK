const assert = require('assert');
const fs = require('fs');
const path = require('path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const {
  doc, getDoc, setDoc, updateDoc, deleteDoc, getDocs, collection, serverTimestamp, setLogLevel,
  addDoc, increment, writeBatch, query, where, orderBy, deleteField,
} = require('firebase/firestore');

const PROJECT = 'demo-h2ok';
const OWNER_EMAIL = 'boss@example.com';
let env;
setLogLevel('silent');

const ctxFor = (uid, email) =>
  env.authenticatedContext(uid, { email, email_verified: true });
const buyer = (uid = 'b1') => ctxFor(uid, `${uid}@example.com`).firestore();
const owner = () => ctxFor('o1', 'Boss@Example.com').firestore(); // mixed case on purpose
const anon = () => env.unauthenticatedContext().firestore();

const settings = (over = {}) => ({
  name: 'H2OK', phone: '+63 995 395 2134',
  hours: { mon: { open: '08:00', close: '17:00' } },
  openOverride: 'NONE', overrideDate: null, slots: [{ start: '08:00', end: '10:00' }, { start: '10:00', end: '12:00' }],
  deliveryFee: 1000, fetchFee: 1000, deposit: 15000, defaultCreditLimit: 50000,
  reminderTime: '19:00', ...over,
});
const userDoc = (uid, over = {}) => ({
  role: 'buyer', fullName: 'Juan Dela Cruz', mobile: '+639171234567',
  email: `${uid}@example.com`, onboardingComplete: false, privacyConsentAt: null,
  createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...over,
});
const customerDoc = (uid, over = {}) => ({
  uid, name: 'Juan', mobile: '+639171234567', address: '1 Main St', landmark: '',
  creditEnabled: false, creditLimit: 50000, balance: 0, gallonsHeld: 0,
  totalSpent: 0, orderCount: 0, createdAt: serverTimestamp(), ...over,
});
const addressDoc = (over = {}) => ({
  line: '12 Rizal St', barangay: 'Poblacion', city: 'Manila', landmark: '',
  isDefault: true, createdAt: serverTimestamp(), ...over,
});

async function seed(fn) {
  await env.withSecurityRulesDisabled(async (c) => fn(c.firestore()));
}
async function seedOwnerList() {
  await seed((db) => setDoc(doc(db, 'owners', OWNER_EMAIL), { name: 'Boss' }));
}

// Stage 7: a customer change written the way the app writes it. A balance change brings a credit
// ledger entry, a gallons / deposit change brings a container ledger entry, and the customer
// names both new entries in lastLedgerId / lastContainerId. `amount` is the signed balance change
// (type defaults to charge when above 0, payment when below 0); `gallons` and `deposit` are signed.
function moveBatch(db, cid, {
  amount, type, credit = {}, gallons, deposit = 0, container = {}, patch = {}, extra,
} = {}) {
  const b = writeBatch(db);
  const fields = { ...patch };
  if (amount !== undefined) {
    const kind = type || (amount > 0 ? 'charge' : 'payment');
    const entry = {
      customerId: cid, type: kind, amount, at: new Date(),
      ...(kind === 'payment' ? { paymentMethod: 'cash' } : {}),
      ...(kind === 'adjust' ? { adjustReason: 'correction', note: 'Fixed a wrong entry' } : {}),
      ...credit,
    };
    const led = doc(collection(db, 'creditLedger'));
    b.set(led, Object.fromEntries(Object.entries(entry).filter(([, v]) => v !== undefined)));
    fields.balance = increment(amount);
    fields.lastLedgerId = led.id;
  }
  if (gallons !== undefined) {
    const entry = {
      customerId: cid, type: gallons > 0 ? 'lend' : 'return', qty: Math.abs(gallons),
      deposit: Math.abs(deposit), at: new Date(), ...container,
    };
    const cl = doc(collection(db, 'containerLedger'));
    b.set(cl, entry);
    fields.gallonsHeld = increment(gallons);
    if (deposit !== 0) fields.depositHeld = increment(deposit);
    fields.lastContainerId = cl.id;
  }
  if (extra) extra(b);
  b.update(doc(db, 'customers', cid), fields);
  return b;
}

describe('H2OK Firestore rules v9', () => {
  before(async () => {
    env = await initializeTestEnvironment({
      projectId: PROJECT,
      firestore: { rules: fs.readFileSync(path.join(__dirname, '..', 'firestore.rules'), 'utf8') },
    });
  });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => { await env.clearFirestore(); });

  describe('owners', () => {
    beforeEach(seedOwnerList);
    it('signed-in user can get their own owners entry', async () => {
      await assertSucceeds(getDoc(doc(owner(), 'owners', OWNER_EMAIL)));
    });
    it('user can get own (non-existent) entry, to learn they are not an owner', async () => {
      await assertSucceeds(getDoc(doc(buyer('b1'), 'owners', 'b1@example.com')));
    });
    it("buyer cannot get another person's owners entry", async () => {
      await assertFails(getDoc(doc(buyer('b1'), 'owners', OWNER_EMAIL)));
    });
    it('list on owners is denied, even for the owner', async () => {
      await assertFails(getDocs(collection(owner(), 'owners')));
    });
    it('buyer cannot write owners', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'owners', 'b1@example.com'), { name: 'x' }));
    });
    it('owner cannot write owners from the app', async () => {
      await assertFails(setDoc(doc(owner(), 'owners', 'new@example.com'), { name: 'x' }));
      await assertFails(deleteDoc(doc(owner(), 'owners', OWNER_EMAIL)));
    });
    it('unverified email does not match', async () => {
      const db = env.authenticatedContext('x', { email: OWNER_EMAIL, email_verified: false }).firestore();
      await assertFails(getDoc(doc(db, 'owners', OWNER_EMAIL)));
    });
    it('unauthenticated denied', async () => {
      await assertFails(getDoc(doc(anon(), 'owners', OWNER_EMAIL)));
    });
  });

  describe('users', () => {
    it('buyer can create own users doc with role buyer', async () => {
      await assertSucceeds(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1')));
    });
    it('mobile may be null', async () => {
      await assertSucceeds(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { mobile: null })));
    });
    it('buyer cannot create users doc with role owner', async () => {
      await seedOwnerList();
      const db = ctxFor('b1', 'b1@example.com').firestore();
      await assertFails(setDoc(doc(db, 'users', 'b1'), userDoc('b1', { role: 'owner' })));
    });
    it('listed owner can create users doc with role owner', async () => {
      await seedOwnerList();
      await assertSucceeds(setDoc(doc(owner(), 'users', 'o1'),
        userDoc('o1', { role: 'owner', email: 'boss@example.com' })));
    });
    it('cannot create a doc for another uid', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b2'), userDoc('b2')));
    });
    it('email must equal the token email', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { email: 'evil@example.com' })));
    });
    it('invalid role value rejected', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { role: 'admin' })));
    });
    it('unknown fields rejected', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { isAdmin: true })));
    });
    it('fullName must be a string of at most 100 chars', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { fullName: 'x'.repeat(101) })));
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { fullName: 42 })));
      await assertSucceeds(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { fullName: 'x'.repeat(100) })));
    });
    it('mobile format enforced (+639XXXXXXXXX)', async () => {
      for (const bad of ['09171234567', '+63917123456', '+6391712345678', '+639abcdefghi', 12345]) {
        await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { mobile: bad })));
      }
    });
    it('onboardingComplete must be a bool', async () => {
      await assertFails(setDoc(doc(buyer('b1'), 'users', 'b1'), userDoc('b1', { onboardingComplete: 'yes' })));
    });
    it('self can read own doc', async () => {
      await seed((db) => setDoc(doc(db, 'users', 'b1'), { ...userDoc('b1'), createdAt: new Date(), updatedAt: new Date() }));
      await assertSucceeds(getDoc(doc(buyer('b1'), 'users', 'b1')));
    });
    it('buyer cannot read another user', async () => {
      await seed((db) => setDoc(doc(db, 'users', 'b2'), { ...userDoc('b2'), createdAt: new Date(), updatedAt: new Date() }));
      await assertFails(getDoc(doc(buyer('b1'), 'users', 'b2')));
    });
    it('owner can read any users doc', async () => {
      await seedOwnerList();
      await seed((db) => setDoc(doc(db, 'users', 'b2'), { ...userDoc('b2'), createdAt: new Date(), updatedAt: new Date() }));
      await assertSucceeds(getDoc(doc(owner(), 'users', 'b2')));
    });
    it('owner cannot write another users doc', async () => {
      await seedOwnerList();
      await seed((db) => setDoc(doc(db, 'users', 'b2'), { ...userDoc('b2'), createdAt: new Date(), updatedAt: new Date() }));
      await assertFails(updateDoc(doc(owner(), 'users', 'b2'), { fullName: 'Hacked' }));
    });
    describe('updates', () => {
      beforeEach(async () => {
        await seedOwnerList();
        await seed(async (db) => {
          await setDoc(doc(db, 'users', 'b1'), { ...userDoc('b1'), createdAt: new Date(), updatedAt: new Date() });
          await setDoc(doc(db, 'users', 'o1'), {
            ...userDoc('o1', { role: 'owner', email: 'boss@example.com' }), createdAt: new Date(), updatedAt: new Date(),
          });
        });
      });
      it('self can update profile fields', async () => {
        await assertSucceeds(updateDoc(doc(buyer('b1'), 'users', 'b1'),
          { fullName: 'New Name', onboardingComplete: true, privacyConsentAt: serverTimestamp() }));
      });
      it('role can never change (buyer to owner, even a listed owner)', async () => {
        await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { role: 'owner' }));
        const db = ctxFor('b1', OWNER_EMAIL).firestore(); // listed owner email on a buyer doc
        await assertFails(updateDoc(doc(db, 'users', 'b1'), { role: 'owner', email: OWNER_EMAIL }));
      });
      it('role can never change (owner to buyer)', async () => {
        await assertFails(updateDoc(doc(owner(), 'users', 'o1'), { role: 'buyer' }));
      });
      it('update with a bad mobile or unknown field is rejected', async () => {
        await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { mobile: '0917' }));
        await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { extra: 1 }));
      });
      it("cannot update another user's doc", async () => {
        await assertFails(updateDoc(doc(buyer('b2'), 'users', 'b1'), { fullName: 'x' }));
      });
      it('self can delete own doc; others cannot', async () => {
        await assertFails(deleteDoc(doc(buyer('b2'), 'users', 'b1')));
        await assertSucceeds(deleteDoc(doc(buyer('b1'), 'users', 'b1')));
      });
    });
    it('unauthenticated denied', async () => {
      await assertFails(getDoc(doc(anon(), 'users', 'b1')));
      await assertFails(setDoc(doc(anon(), 'users', 'b1'), userDoc('b1')));
    });
  });

  describe('users/{uid}/addresses', () => {
    const addr = (db, uid = 'b1', id = 'a1') => doc(db, 'users', uid, 'addresses', id);
    it('self can create, read, update, delete an address', async () => {
      const db = buyer('b1');
      await assertSucceeds(setDoc(addr(db), addressDoc()));
      await assertSucceeds(getDoc(addr(db)));
      await assertSucceeds(updateDoc(addr(db), { line: '99 New St', isDefault: false }));
      await assertSucceeds(deleteDoc(addr(db)));
    });
    it('another user cannot read or write', async () => {
      await seed((db) => setDoc(addr(db), { ...addressDoc(), createdAt: new Date() }));
      await assertFails(getDoc(addr(buyer('b2'))));
      await assertFails(setDoc(addr(buyer('b2')), addressDoc()));
      await assertFails(deleteDoc(addr(buyer('b2'))));
    });
    it('owner cannot read a buyer address', async () => {
      await seedOwnerList();
      await seed((db) => setDoc(addr(db), { ...addressDoc(), createdAt: new Date() }));
      await assertFails(getDoc(addr(owner())));
    });
    it('length and type limits enforced', async () => {
      const db = buyer('b1');
      await assertFails(setDoc(addr(db), addressDoc({ line: 'x'.repeat(201) })));
      await assertFails(setDoc(addr(db), addressDoc({ barangay: 'x'.repeat(101) })));
      await assertFails(setDoc(addr(db), addressDoc({ city: 'x'.repeat(101) })));
      await assertFails(setDoc(addr(db), addressDoc({ landmark: 'x'.repeat(201) })));
      await assertFails(setDoc(addr(db), addressDoc({ isDefault: 'yes' })));
    });
    it('empty line/barangay/city rejected, empty landmark allowed', async () => {
      const db = buyer('b1');
      await assertFails(setDoc(addr(db), addressDoc({ line: '' })));
      await assertFails(setDoc(addr(db), addressDoc({ barangay: '' })));
      await assertFails(setDoc(addr(db), addressDoc({ city: '' })));
      await assertSucceeds(setDoc(addr(db), addressDoc({ landmark: '' })));
    });
    it('unknown fields rejected', async () => {
      await assertFails(setDoc(addr(buyer('b1')), addressDoc({ extra: 1 })));
    });
    it('unauthenticated denied', async () => {
      await assertFails(getDoc(addr(anon())));
      await assertFails(setDoc(addr(anon()), addressDoc()));
    });
  });

  describe('customers', () => {
    const cust = (db, id = 'b1') => doc(db, 'customers', id);
    describe('buyer create', () => {
      it('can create own customer with safe defaults (50000 when settings missing)', async () => {
        await assertSucceeds(setDoc(cust(buyer('b1')), customerDoc('b1')));
      });
      it('creditLimit must equal station defaultCreditLimit when settings exist', async () => {
        await seed((db) => setDoc(doc(db, 'station', 'settings'), settings({ defaultCreditLimit: 80000 })));
        await assertFails(setDoc(cust(buyer('b1')), customerDoc('b1', { creditLimit: 50000 })));
        await assertSucceeds(setDoc(cust(buyer('b1')), customerDoc('b1', { creditLimit: 80000 })));
      });
      it('creditLimit other than the default is rejected', async () => {
        await assertFails(setDoc(cust(buyer('b1')), customerDoc('b1', { creditLimit: 999999 })));
      });
      it('cannot create for another uid', async () => {
        await assertFails(setDoc(cust(buyer('b1'), 'b2'), customerDoc('b2')));
      });
      it('uid field must match', async () => {
        await assertFails(setDoc(cust(buyer('b1')), customerDoc('b2')));
      });
      it('cannot set creditEnabled true', async () => {
        await assertFails(setDoc(cust(buyer('b1')), customerDoc('b1', { creditEnabled: true })));
      });
      it('cannot set balance, gallonsHeld, totalSpent or orderCount nonzero', async () => {
        for (const f of ['balance', 'gallonsHeld', 'totalSpent', 'orderCount']) {
          await assertFails(setDoc(cust(buyer('b1')), customerDoc('b1', { [f]: 5 })));
        }
      });
      it('unknown fields rejected', async () => {
        await assertFails(setDoc(cust(buyer('b1')), customerDoc('b1', { vip: true })));
      });
    });
    describe('existing customer', () => {
      beforeEach(async () => {
        await seedOwnerList();
        await seed(async (db) => {
          await setDoc(cust(db), { ...customerDoc('b1'), createdAt: new Date() });
          await setDoc(cust(db, 'b2'), { ...customerDoc('b2'), createdAt: new Date() });
        });
      });
      it('buyer can read own customer, not another', async () => {
        await assertSucceeds(getDoc(cust(buyer('b1'))));
        await assertFails(getDoc(cust(buyer('b1'), 'b2')));
      });
      it('buyer cannot list customers', async () => {
        await assertFails(getDocs(collection(buyer('b1'), 'customers')));
      });
      it('buyer can update name, mobile, address, landmark', async () => {
        await assertSucceeds(updateDoc(cust(buyer('b1')),
          { name: 'Juan P.', mobile: '+639181112222', address: '5 New Rd', landmark: 'Blue gate' }));
      });
      it('buyer cannot update balance, credit fields, counters, or uid', async () => {
        for (const patch of [
          { balance: 100 }, { balance: -5000 }, { creditEnabled: true }, { creditLimit: 999999 },
          { gallonsHeld: 3 }, { totalSpent: 10 }, { orderCount: 1 }, { uid: 'b2' },
        ]) {
          await assertFails(updateDoc(cust(buyer('b1')), patch));
        }
      });
      it('buyer cannot mix an allowed and a forbidden field', async () => {
        await assertFails(updateDoc(cust(buyer('b1')), { name: 'ok', balance: 1 }));
      });
      it("buyer cannot update another buyer's customer", async () => {
        await assertFails(updateDoc(cust(buyer('b1'), 'b2'), { name: 'x' }));
      });
      it('owner can read and write any customer, including credit fields', async () => {
        await assertSucceeds(getDoc(cust(owner(), 'b2')));
        await assertSucceeds(getDocs(collection(owner(), 'customers')));
        await assertSucceeds(updateDoc(cust(owner(), 'b2'), { creditEnabled: true, creditLimit: 80000 }));
        // Stage 7: balance and gallons move only with their ledger entries.
        await assertSucceeds(moveBatch(owner(), 'b2', {
          amount: 2500, type: 'adjust', gallons: 2, deposit: 30000, patch: { creditEnabled: true },
        }).commit());
        await assertSucceeds(setDoc(cust(owner(), 'b3'), customerDoc('b3', { creditEnabled: true, creditLimit: 12345 })));
      });
      it('buyer can delete own customer; others cannot; owner can', async () => {
        await assertFails(deleteDoc(cust(buyer('b1'), 'b2')));
        await assertSucceeds(deleteDoc(cust(buyer('b1'))));
        await assertSucceeds(deleteDoc(cust(owner(), 'b2')));
      });
      it('unauthenticated denied', async () => {
        await assertFails(getDoc(cust(anon())));
        await assertFails(updateDoc(cust(anon()), { name: 'x' }));
        await assertFails(deleteDoc(cust(anon())));
      });
    });
  });

  describe('station/settings', () => {
    const ref = (db) => doc(db, 'station', 'settings');
    beforeEach(async () => {
      await seedOwnerList();
      await seed((db) => setDoc(ref(db), settings()));
    });
    it('any signed-in user can read', async () => {
      await assertSucceeds(getDoc(ref(buyer('b1'))));
    });
    it('unauthenticated cannot read', async () => {
      await assertFails(getDoc(ref(anon())));
    });
    it('buyer cannot write', async () => {
      await assertFails(setDoc(ref(buyer('b1')), settings()));
      await assertFails(updateDoc(ref(buyer('b1')), { deliveryFee: 0 }));
      await assertFails(deleteDoc(ref(buyer('b1'))));
    });
    it('unauthenticated cannot write', async () => {
      await assertFails(setDoc(ref(anon()), settings()));
    });
    it('owner can write valid settings', async () => {
      await assertSucceeds(setDoc(ref(owner()), settings({ deliveryFee: 1500, openOverride: 'CLOSED_TODAY', overrideDate: '2026-12-01' })));
      await assertSucceeds(updateDoc(ref(owner()), { deposit: 20000 }));
    });
    it('owner writes are validated (negative fee, non-int, bad enum, bad time)', async () => {
      await assertFails(setDoc(ref(owner()), settings({ deliveryFee: -1 })));
      await assertFails(setDoc(ref(owner()), settings({ fetchFee: 10.5 })));
      await assertFails(setDoc(ref(owner()), settings({ openOverride: 'MAYBE' })));
      await assertFails(setDoc(ref(owner()), settings({ reminderTime: '7pm' })));
      await assertFails(setDoc(ref(owner()), settings({ slots: 'all day' })));
    });
    it('owner can create settings when missing (first sign-in seeding)', async () => {
      await seed((db) => deleteDoc(ref(db)));
      await assertSucceeds(setDoc(ref(owner()), settings()));
    });
  });

  describe('catalog (Stage 2)', () => {
    const size = (over = {}) => ({
      name: 'Round 5-gallon', shortName: 'Round 5-gal', litersMilli: 18900, icon: 'round5',
      sortOrder: 0, active: true, ...over,
    });
    const type = (over = {}) => ({ name: 'Purified', sortOrder: 0, active: true, ...over });
    const price = (over = {}) => ({
      sizeId: 'round5', waterTypeId: 'purified', price: 3000, active: true,
      recipe: { caps: 1000, water_purified: 18900 }, ...over,
    });
    const addon = (over = {}) => ({
      name: 'Cap', price: 500, active: true, sortOrder: 1, recipe: { caps: 1000 }, ...over,
    });
    beforeEach(async () => {
      await seedOwnerList();
      await seed(async (db) => {
        await setDoc(doc(db, 'containerSizes', 'round5'), size());
        await setDoc(doc(db, 'waterTypes', 'purified'), type());
        await setDoc(doc(db, 'refillPrices', 'round5_purified'), price());
        await setDoc(doc(db, 'addonProducts', 'cap'), addon());
      });
    });
    it('buyer can read prices and the rest of the catalog', async () => {
      const db = buyer('b1');
      await assertSucceeds(getDoc(doc(db, 'refillPrices', 'round5_purified')));
      await assertSucceeds(getDocs(collection(db, 'containerSizes')));
      await assertSucceeds(getDocs(collection(db, 'waterTypes')));
      await assertSucceeds(getDocs(collection(db, 'addonProducts')));
    });
    it('unauthenticated cannot read the catalog', async () => {
      await assertFails(getDoc(doc(anon(), 'refillPrices', 'round5_purified')));
    });
    it('buyer cannot write any catalog collection', async () => {
      const db = buyer('b1');
      await assertFails(setDoc(doc(db, 'refillPrices', 'round5_purified'), price({ price: 1 })));
      await assertFails(updateDoc(doc(db, 'refillPrices', 'round5_purified'), { price: 1 }));
      await assertFails(setDoc(doc(db, 'containerSizes', 'x'), size()));
      await assertFails(setDoc(doc(db, 'waterTypes', 'x'), type()));
      await assertFails(setDoc(doc(db, 'addonProducts', 'x'), addon()));
      await assertFails(deleteDoc(doc(db, 'refillPrices', 'round5_purified')));
    });
    it('owner can write valid catalog documents', async () => {
      const db = owner();
      await assertSucceeds(setDoc(doc(db, 'containerSizes', 'jug4'), size({ name: '4 L jug', shortName: '4 L', litersMilli: 4000 })));
      await assertSucceeds(setDoc(doc(db, 'waterTypes', 'mineral'), type({ name: 'Mineral', sortOrder: 1 })));
      await assertSucceeds(setDoc(doc(db, 'refillPrices', 'round5_purified'), price({ price: 3200 })));
      await assertSucceeds(setDoc(doc(db, 'addonProducts', 'seal'), addon({ name: 'Seal' })));
      await assertSucceeds(updateDoc(doc(db, 'containerSizes', 'round5'), { sortOrder: 3 }));
    });
    it('refillPrices doc id must equal sizeId_waterTypeId', async () => {
      await assertFails(setDoc(doc(owner(), 'refillPrices', 'wrong'), price()));
      await assertFails(setDoc(doc(owner(), 'refillPrices', 'round5_mineral'), price()));
    });
    it('owner writes are validated (name, price, types)', async () => {
      const db = owner();
      await assertFails(setDoc(doc(db, 'containerSizes', 'x'), size({ name: '' })));
      await assertFails(setDoc(doc(db, 'containerSizes', 'x'), size({ name: 'x'.repeat(41) })));
      await assertFails(setDoc(doc(db, 'containerSizes', 'x'), size({ litersMilli: 0 })));
      await assertFails(setDoc(doc(db, 'containerSizes', 'x'), size({ extra: 1 })));
      await assertFails(setDoc(doc(db, 'waterTypes', 'x'), type({ active: 'yes' })));
      await assertFails(setDoc(doc(db, 'waterTypes', 'x'), type({ sortOrder: 1.5 })));
      await assertFails(setDoc(doc(db, 'refillPrices', 'round5_purified'), price({ price: -1 })));
      await assertFails(setDoc(doc(db, 'refillPrices', 'round5_purified'), price({ price: 30.5 })));
      await assertFails(setDoc(doc(db, 'refillPrices', 'round5_purified'), price({ recipe: 'none' })));
      await assertFails(setDoc(doc(db, 'addonProducts', 'x'), addon({ price: -5 })));
      await assertFails(setDoc(doc(db, 'addonProducts', 'x'), addon({ name: 7 })));
    });
  });

  describe('inventory and stockMovements (Stage 2)', () => {
    const item = (over = {}) => ({
      name: 'Caps', unit: 'pieces', onHandMilli: 0, reorderLevelMilli: 0, ...over,
    });
    const mv = (over = {}) => ({
      itemId: 'caps', type: 'in', qtyMilli: 100000, at: serverTimestamp(), ...over,
    });
    beforeEach(async () => {
      await seedOwnerList();
      await seed((db) => setDoc(doc(db, 'inventory', 'caps'), item()));
    });
    it('buyer cannot read or write inventory', async () => {
      await assertFails(getDoc(doc(buyer('b1'), 'inventory', 'caps')));
      await assertFails(getDocs(collection(buyer('b1'), 'inventory')));
      await assertFails(setDoc(doc(buyer('b1'), 'inventory', 'caps'), item()));
    });
    it('owner can read and write inventory', async () => {
      await assertSucceeds(getDoc(doc(owner(), 'inventory', 'caps')));
      await assertSucceeds(setDoc(doc(owner(), 'inventory', 'seals'), { name: 'Seals', unit: 'pieces', reorderLevelMilli: 5000 }));
      await assertSucceeds(updateDoc(doc(owner(), 'inventory', 'caps'), { onHandMilli: increment(5000) }));
    });
    it('inventory writes are validated', async () => {
      await assertFails(setDoc(doc(owner(), 'inventory', 'x'), item({ unit: 'gallons' })));
      await assertFails(setDoc(doc(owner(), 'inventory', 'x'), item({ name: '' })));
      await assertFails(setDoc(doc(owner(), 'inventory', 'x'), item({ reorderLevelMilli: -1 })));
    });
    it('buyer cannot read or create stock movements', async () => {
      await assertFails(addDoc(collection(buyer('b1'), 'stockMovements'), mv()));
      await seed((db) => setDoc(doc(db, 'stockMovements', 'm1'), { ...mv(), at: new Date() }));
      await assertFails(getDoc(doc(buyer('b1'), 'stockMovements', 'm1')));
    });
    it('owner stock in succeeds (with and without cost)', async () => {
      await assertSucceeds(addDoc(collection(owner(), 'stockMovements'), mv()));
      await assertSucceeds(addDoc(collection(owner(), 'stockMovements'), mv({ cost: 2500, note: 'Delivery' })));
    });
    it('owner stock in must be positive', async () => {
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ qtyMilli: -1000 })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ qtyMilli: 0 })));
    });
    it('owner adjust with a valid reason succeeds, positive or negative', async () => {
      await assertSucceeds(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'adjust', qtyMilli: -3000, reason: 'damaged' })));
      await assertSucceeds(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'adjust', qtyMilli: 2000, reason: 'count_correction' })));
    });
    it('owner adjust without a reason or with a bad reason is denied', async () => {
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'adjust', qtyMilli: -3000 })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'adjust', qtyMilli: -3000, reason: 'stolen' })));
    });
    it('movement qty must be a non-zero int; unknown types are refused', async () => {
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'adjust', qtyMilli: 0, reason: 'lost' })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ qtyMilli: 10.5 })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'refund', qtyMilli: -1000 })));
      await assertSucceeds(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'sale', qtyMilli: -1000 })));
      await assertSucceeds(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'void_reversal' })));
    });
    it('owner cannot update or delete a movement', async () => {
      await seed((db) => setDoc(doc(db, 'stockMovements', 'm1'), { ...mv(), at: new Date() }));
      await assertFails(updateDoc(doc(owner(), 'stockMovements', 'm1'), { qtyMilli: 5 }));
      await assertFails(deleteDoc(doc(owner(), 'stockMovements', 'm1')));
      await assertSucceeds(getDoc(doc(owner(), 'stockMovements', 'm1')));
    });
    it('movement plus on-hand increment works as one batch', async () => {
      const db = owner();
      const batch = writeBatch(db);
      batch.set(doc(collection(db, 'stockMovements')), mv({ cost: 100 }));
      batch.update(doc(db, 'inventory', 'caps'), { onHandMilli: increment(100000), lastStockInAt: serverTimestamp() });
      await assertSucceeds(batch.commit());
    });
  });

  describe('station/catalogSeed (Stage 2)', () => {
    const ref = (db) => doc(db, 'station', 'catalogSeed');
    beforeEach(seedOwnerList);
    it('owner can create the marker; any signed-in user can read it', async () => {
      await assertSucceeds(setDoc(ref(owner()), { seededAt: serverTimestamp() }));
      await assertSucceeds(getDoc(ref(buyer('b1'))));
    });
    it('buyer cannot create the marker', async () => {
      await assertFails(setDoc(ref(buyer('b1')), { seededAt: serverTimestamp() }));
    });
    it('marker cannot be updated or deleted', async () => {
      await seed((db) => setDoc(ref(db), { seededAt: new Date() }));
      await assertFails(updateDoc(ref(owner()), { seededAt: serverTimestamp() }));
      await assertFails(deleteDoc(ref(owner())));
    });
  });

  describe('counter sales (Stage 3)', () => {
    const ord = (db, id) => doc(db, 'orders', id);
    const line = (over = {}) => ({
      kind: 'refill', refId: 's1_t1', name: 'Round 18.9 L', qty: 2, unitPrice: 2500, ...over,
    });
    const cap = (over = {}) => line({ kind: 'addon', refId: 'cap', name: 'Cap', qty: 1, unitPrice: 1500, ...over });
    const sale = (over = {}) => ({
      number: 'WR-0001', numberPending: false, channel: 'walk_in', fulfilment: 'pickup',
      status: 'COMPLETED', paymentStatus: 'PAID', paymentMethod: 'CASH', isDemoPayment: false,
      lines: [line(), cap()], subtotal: 6500, total: 6500, cashReceived: 10000, change: 3500,
      createdAt: serverTimestamp(), eventAt: serverTimestamp(), statusHistory: [{ status: 'COMPLETED', at: new Date() }],
      stockUsed: { water: 37800 }, ...over,
    });
    const utang = (over = {}) => sale({
      paymentStatus: 'ON_CREDIT', paymentMethod: 'UTANG', customerId: 'c1', customerName: 'Aling Nena',
      cashReceived: undefined, change: undefined, ...over,
    });
    const clean = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));
    const saleMovement = (over = {}) => ({
      itemId: 'water', type: 'sale', qtyMilli: -37800, note: 'Counter sale', at: serverTimestamp(), ...over,
    });
    const credit = (over = {}) => ({
      customerId: 'c1', type: 'charge', amount: 6500, orderId: 'o1', at: serverTimestamp(), ...over,
    });
    const nena = (over = {}) => ({
      name: 'Aling Nena', mobile: '+639171234567', address: '', landmark: '', creditEnabled: true,
      creditLimit: 50000, balance: 0, gallonsHeld: 0, totalSpent: 0, orderCount: 0,
      createdAt: new Date(), ...over,
    });

    beforeEach(async () => {
      await seedOwnerList();
      await seed(async (db) => {
        await setDoc(doc(db, 'inventory', 'water'), { name: 'Water', unit: 'liters', onHandMilli: 500000 });
        await setDoc(doc(db, 'customers', 'c1'), nena());
        await setDoc(doc(db, 'customers', 'c2'), nena({ name: 'No Credit', creditEnabled: false }));
        await setDoc(doc(db, 'customers', 'c3'), nena({ name: 'Near Limit', balance: 45000 }));
      });
    });

    // A full cash sale batch, the way FirestoreOrderRepository writes it.
    const cashBatch = (db, over = {}, id = 'o1') => {
      const b = writeBatch(db);
      b.set(ord(db, id), clean(sale(over)));
      b.set(doc(collection(db, 'stockMovements')), saleMovement());
      b.update(doc(db, 'inventory', 'water'), { onHandMilli: increment(-37800) });
      return b;
    };
    // An utang sale batch: order, ledger charge, and the customer's balance and totals.
    const utangBatch = (db, { customer = 'c1', total = 6500, bump = total, over = {} } = {}) => {
      const b = writeBatch(db);
      b.set(ord(db, 'o1'), clean(utang({
        customerId: customer, subtotal: total, total,
        lines: [line({ qty: 1, unitPrice: total })], ...over,
      })));
      const led = doc(collection(db, 'creditLedger'));
      b.set(led, credit({ customerId: customer, amount: total }));
      b.update(doc(db, 'customers', customer), {
        balance: increment(bump), lastLedgerId: led.id, totalSpent: increment(total), orderCount: increment(1),
      });
      return b;
    };

    describe('walk-in sale create', () => {
      it('owner records a cash sale with its stock movement and inventory change', async () => {
        await assertSucceeds(cashBatch(owner()).commit());
      });
      it('buyers and anonymous users cannot create walk-in orders', async () => {
        await assertFails(setDoc(ord(buyer('b1'), 'o1'), clean(sale())));
        await assertFails(setDoc(ord(anon(), 'o1'), clean(sale())));
      });
      it('owner records a demo GCash sale with its reference', async () => {
        await assertSucceeds(setDoc(ord(owner(), 'o1'), clean(sale({
          paymentMethod: 'GCASH', isDemoPayment: true, paymentRef: 'GC-DEMO-4F7K2Q',
          cashReceived: undefined, change: undefined,
        }))));
      });
      it('a demo payment needs a reference and cash must not have one', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({
          paymentMethod: 'MAYA', isDemoPayment: true, cashReceived: undefined, change: undefined,
        }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ paymentRef: 'GC-DEMO-AAAAAA' }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ isDemoPayment: true }))));
      });
      it('an offline sale with an OFF- number must say numberPending', async () => {
        await assertSucceeds(setDoc(ord(owner(), 'o1'), clean(sale({ number: 'OFF-4F7K2Q', numberPending: true }))));
        await assertFails(setDoc(ord(owner(), 'o2'), clean(sale({ number: 'OFF-4F7K2Q', numberPending: false }))));
        await assertFails(setDoc(ord(owner(), 'o3'), clean(sale({ number: 'WR-0002', numberPending: true }))));
        await assertFails(setDoc(ord(owner(), 'o4'), clean(sale({ number: 'whatever' }))));
      });
      it('only COMPLETED walk-in pickup orders with PAID or ON_CREDIT are allowed', async () => {
        for (const over of [
          { channel: 'app' }, { channel: 'schedule' }, { fulfilment: 'delivery' }, { status: 'PENDING' },
          { status: 'VOIDED' }, { paymentStatus: 'UNPAID' }, { paymentMethod: 'CHEQUE' },
          { paymentStatus: 'ON_CREDIT' }, // cash cannot be on credit
        ]) {
          await assertFails(setDoc(ord(owner(), 'o1'), clean(sale(over))));
        }
      });
      it('subtotal must equal the sum of qty * unitPrice (enforced in rules)', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ subtotal: 6000, total: 6000, cashReceived: 6000, change: 0 }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ subtotal: 7000, total: 7000, cashReceived: 7000, change: 0 }))));
      });
      it('total must equal subtotal and be above zero', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ total: 6000, cashReceived: 6000, change: 0 }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({
          lines: [line({ unitPrice: 0 })], subtotal: 0, total: 0, cashReceived: 0, change: 0,
        }))));
      });
      it('a sale of 6 lines passes the line-sum check, 7 lines are refused', async () => {
        const many = (n) => Array.from({ length: n }, (_, i) => line({ refId: `p${i}`, qty: 1, unitPrice: 100 }));
        await assertSucceeds(setDoc(ord(owner(), 'o1'), clean(sale({
          lines: many(6), subtotal: 600, total: 600, cashReceived: 600, change: 0,
        }))));
        await assertFails(setDoc(ord(owner(), 'o2'), clean(sale({
          lines: many(7), subtotal: 700, total: 700, cashReceived: 700, change: 0,
        }))));
      });
      it('line shape is validated', async () => {
        for (const bad of [
          line({ qty: 0 }), line({ qty: 1.5 }), line({ unitPrice: -1 }), line({ kind: 'service' }),
          { ...line(), extra: 1 }, { ...line(), qty: '2' },
        ]) {
          await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({
            lines: [bad], subtotal: 5000, total: 5000, cashReceived: 5000, change: 0,
          }))));
        }
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ lines: [], subtotal: 0, total: 0 }))));
      });
      it('cash received minus change must equal the total, change is not negative', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ cashReceived: 10000, change: 3000 }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ cashReceived: 5000, change: -1500 }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ cashReceived: 10000, change: undefined }))));
        await assertSucceeds(setDoc(ord(owner(), 'o1'), clean(sale({ cashReceived: 6500, change: 0 }))));
      });
      it('unknown fields and a wrong status history are refused', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ vip: true }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ statusHistory: [] }))));
        await assertFails(setDoc(ord(owner(), 'o1'), clean(sale({ statusHistory: [{ status: 'PENDING', at: new Date() }] }))));
      });
      it('orders cannot be deleted', async () => {
        await seed((db) => setDoc(ord(db, 'o1'), clean(sale({ createdAt: new Date() }))));
        await assertFails(deleteDoc(ord(owner(), 'o1')));
      });
      it('customer totals move with the sale in one batch', async () => {
        const db = owner();
        const b = writeBatch(db);
        b.set(ord(db, 'o1'), clean(sale({ customerId: 'c2', customerName: 'No Credit' })));
        b.update(doc(db, 'customers', 'c2'), { totalSpent: increment(6500), orderCount: increment(1) });
        await assertSucceeds(b.commit());
      });
    });

    describe('reading orders', () => {
      beforeEach(async () => {
        await seed((db) => setDoc(ord(db, 'o1'), clean(sale({ createdAt: new Date() }))));
      });
      it('owner can get and list; buyers cannot read other orders', async () => {
        await assertSucceeds(getDoc(ord(owner(), 'o1')));
        await assertSucceeds(getDocs(collection(owner(), 'orders')));
        await assertFails(getDoc(ord(buyer('b1'), 'o1')));
        await assertFails(getDocs(collection(buyer('b1'), 'orders')));
        await assertFails(getDoc(ord(anon(), 'o1')));
      });
      it('a buyer can read an order that carries their own buyerUid', async () => {
        await seed((db) => setDoc(ord(db, 'o9'), { buyerUid: 'b1', channel: 'app' }));
        await assertSucceeds(getDoc(ord(buyer('b1'), 'o9')));
        await assertFails(getDoc(ord(buyer('b2'), 'o9')));
      });
    });

    describe('utang and the credit limit (acceptance criterion 7)', () => {
      it('an utang sale within the limit passes with its ledger entry and balance change', async () => {
        await assertSucceeds(utangBatch(owner()).commit());
      });
      it('an utang sale that would go over the limit is refused even when written directly', async () => {
        await assertFails(utangBatch(owner(), { customer: 'c3' }).commit()); // 45000 + 6500 > 50000
      });
      it('a sale that lands exactly on the limit is allowed', async () => {
        await assertSucceeds(utangBatch(owner(), { customer: 'c3', total: 5000 }).commit());
      });
      it('an utang sale for a customer with credit off is refused', async () => {
        await assertFails(utangBatch(owner(), { customer: 'c2' }).commit());
      });
      it('an utang order that does not raise the balance by its total is refused', async () => {
        await assertFails(utangBatch(owner(), { bump: 0 }).commit());
        await assertFails(utangBatch(owner(), { bump: 100 }).commit());
        // Skipping the customer write altogether is refused too.
        const db = owner();
        const b = writeBatch(db);
        b.set(ord(db, 'o1'), clean(utang()));
        await assertFails(b.commit());
      });
      it('an utang sale with the maximum number of lines and a customer still passes', async () => {
        const many = Array.from({ length: 6 }, (_, i) => line({ refId: `p${i}`, qty: 1, unitPrice: 100 }));
        await assertSucceeds(utangBatch(owner(), { total: 600, over: { lines: many } }).commit());
      });
      it('an utang order must name a customer', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), clean(utang({ customerId: undefined }))));
      });
      it('a ledger charge over the limit is refused on its own', async () => {
        const db = owner();
        const b = writeBatch(db);
        const led = doc(collection(db, 'creditLedger'));
        b.set(led, credit({ customerId: 'c3', amount: 6500 }));
        b.update(doc(db, 'customers', 'c3'), { balance: increment(6500), lastLedgerId: led.id });
        await assertFails(b.commit());
      });
      it('writing a customer balance over the limit or with credit off is refused', async () => {
        // (Stage 7: a charge entry now comes with every balance change.)
        await assertFails(moveBatch(owner(), 'c3', { amount: 5001 }).commit());
        await assertFails(moveBatch(owner(), 'c2', { amount: 100 }).commit());
        await assertSucceeds(moveBatch(owner(), 'c3', { amount: 5000 }).commit());
      });
      it('payments and lowering a balance are allowed even above the limit', async () => {
        await seed((db) => setDoc(doc(db, 'customers', 'c4'), nena({ balance: 60000, creditLimit: 50000 })));
        await assertSucceeds(moveBatch(owner(), 'c4', { amount: -20000 }).commit());
      });
      it('lowering the credit limit below the balance does not trap the customer', async () => {
        await assertSucceeds(updateDoc(doc(owner(), 'customers', 'c3'), { creditLimit: 10000 }));
      });
      it('customer totals cannot go negative and unknown fields are refused', async () => {
        await assertFails(updateDoc(doc(owner(), 'customers', 'c1'), { totalSpent: -1 }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'c1'), { orderCount: -1 }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'c1'), { vip: true }));
      });
      it('owner can add a customer with zero totals; nonzero start values are refused', async () => {
        await assertSucceeds(setDoc(doc(owner(), 'customers', 'new1'), {
          name: 'Kuya Ben', mobile: '+639181112222', address: '', landmark: '', creditEnabled: true,
          creditLimit: 50000, balance: 0, gallonsHeld: 0, totalSpent: 0, orderCount: 0, createdAt: serverTimestamp(),
        }));
        await assertFails(setDoc(doc(owner(), 'customers', 'new2'), nena({ balance: 100 })));
        await assertFails(setDoc(doc(owner(), 'customers', 'new3'), nena({ creditLimit: -5 })));
        await assertFails(setDoc(doc(owner(), 'customers', 'new4'), nena({ name: '' })));
      });
      it('buyers cannot read other customers or the credit ledger', async () => {
        await assertFails(getDoc(doc(buyer('b1'), 'customers', 'c1')));
        await assertFails(getDocs(collection(buyer('b1'), 'creditLedger')));
        await assertFails(addDoc(collection(buyer('b1'), 'creditLedger'), credit()));
      });
    });

    describe('creditLedger', () => {
      it('owner can add payments and adjustments and read them', async () => {
        // (Stage 7: every entry comes with the customer's balance change, see moveBatch.)
        await assertSucceeds(moveBatch(owner(), 'c3', { amount: -2000 }).commit());
        await assertSucceeds(moveBatch(owner(), 'c3', {
          amount: -6500, type: 'adjust', credit: { orderId: 'o1', note: 'Void WR-0001', adjustReason: undefined },
        }).commit());
        await assertSucceeds(getDocs(collection(owner(), 'creditLedger')));
      });
      it('entry shape is validated', async () => {
        for (const bad of [
          credit({ type: 'payment', amount: 2000 }), credit({ type: 'refund' }), credit({ amount: 0 }),
          credit({ type: 'adjust', amount: -500 }), credit({ type: 'adjust', amount: -500, note: '' }),
          credit({ amount: 6500.5 }), { ...credit(), extra: 1 },
        ]) {
          await assertFails(addDoc(collection(owner(), 'creditLedger'), bad));
        }
      });
      it('entries cannot be changed or deleted', async () => {
        await seed((db) => setDoc(doc(db, 'creditLedger', 'l1'), credit({ at: new Date() })));
        await assertFails(updateDoc(doc(owner(), 'creditLedger', 'l1'), { amount: 1 }));
        await assertFails(deleteDoc(doc(owner(), 'creditLedger', 'l1')));
      });
    });

    describe('void', () => {
      const voidPatch = (over = {}) => ({
        status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: new Date(), eventAt: serverTimestamp(),
        statusHistory: [{ status: 'COMPLETED', at: new Date() }, { status: 'VOIDED', at: new Date() }], ...over,
      });
      beforeEach(async () => {
        await seed(async (db) => {
          await setDoc(ord(db, 'o1'), clean(sale({ createdAt: new Date() })));
          await setDoc(doc(db, 'customers', 'c1'), nena({ balance: 6500, totalSpent: 6500, orderCount: 1 }));
          await setDoc(ord(db, 'u1'), clean(utang({ createdAt: new Date() })));
        });
      });

      it('owner voids a completed sale in one batch with its stock reversal', async () => {
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), voidPatch());
        b.set(doc(collection(db, 'stockMovements')), {
          itemId: 'water', type: 'void_reversal', qtyMilli: 37800, note: 'Void WR-0001', at: serverTimestamp(),
        });
        b.update(doc(db, 'inventory', 'water'), { onHandMilli: increment(37800) });
        await assertSucceeds(b.commit());
      });
      it('every reason works; OTHER needs a note', async () => {
        for (const r of ['WRONG_ITEM', 'WRONG_AMOUNT', 'CUSTOMER_RETURNED']) {
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), voidPatch({ voidReason: r })));
          await seed((db) => setDoc(ord(db, 'o1'), clean(sale({ createdAt: new Date() }))));
        }
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ voidReason: 'OTHER', voidNote: '' })));
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), voidPatch({ voidReason: 'OTHER', voidNote: 'Spilled' })));
      });
      it('a void without a reason, with a bad reason, or without the time is refused', async () => {
        const { voidReason, ...noReason } = voidPatch();
        await assertFails(updateDoc(ord(owner(), 'o1'), noReason));
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ voidReason: '' })));
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ voidReason: 'BORED' })));
        const { voidedAt, ...noTime } = voidPatch();
        await assertFails(updateDoc(ord(owner(), 'o1'), noTime));
      });
      it('the void must add exactly one VOIDED history entry', async () => {
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ statusHistory: [{ status: 'COMPLETED', at: new Date() }] })));
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({
          statusHistory: [{ status: 'COMPLETED', at: new Date() }, { status: 'PENDING', at: new Date() }],
        })));
      });
      it('nothing else on a completed order can change', async () => {
        for (const patch of [
          { total: 1, subtotal: 1 }, { paymentMethod: 'GCASH' }, { lines: [] }, { customerId: 'c2' },
          { status: 'CANCELLED' }, { status: 'PENDING' }, { channel: 'app' }, { createdAt: new Date() },
        ]) {
          await assertFails(updateDoc(ord(owner(), 'o1'), patch));
        }
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ total: 1 })));
      });
      it('a voided order cannot be changed or voided again; buyers cannot void', async () => {
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), voidPatch()));
        await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ voidReason: 'OTHER', voidNote: 'x' })));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'COMPLETED' }));
        await assertFails(updateDoc(ord(buyer('b1'), 'u1'), voidPatch()));
      });
      it('voiding an utang sale must take its total off the balance in the same batch', async () => {
        const db = owner();
        const bad = writeBatch(db);
        bad.update(ord(db, 'u1'), voidPatch());
        await assertFails(bad.commit());
        const good = writeBatch(db);
        good.update(ord(db, 'u1'), voidPatch());
        const led = doc(collection(db, 'creditLedger'));
        good.set(led, credit({ type: 'adjust', amount: -6500, note: 'Void WR-0001' }));
        good.update(doc(db, 'customers', 'c1'), {
          balance: increment(-6500), lastLedgerId: led.id, totalSpent: increment(-6500), orderCount: increment(-1),
        });
        await assertSucceeds(good.commit());
      });
    });

    describe('pending order numbers', () => {
      beforeEach(async () => {
        await seed(async (db) => {
          await setDoc(ord(db, 'p1'), clean(sale({ number: 'OFF-4F7K2Q', numberPending: true, createdAt: new Date() })));
          await setDoc(ord(db, 'o1'), clean(sale({ createdAt: new Date() })));
        });
      });
      it('owner can replace a pending number with a real one', async () => {
        await assertSucceeds(updateDoc(ord(owner(), 'p1'), { number: 'WR-0007', numberPending: false }));
      });
      it('owner can query pending orders by createdAt', async () => {
        await assertSucceeds(getDocs(query(collection(owner(), 'orders'),
          where('numberPending', '==', true), orderBy('createdAt'))));
      });
      it('only a pending order may be renumbered, only to a WR- number, and nothing else changes', async () => {
        await assertFails(updateDoc(ord(owner(), 'o1'), { number: 'WR-0009', numberPending: false }));
        await assertFails(updateDoc(ord(owner(), 'p1'), { number: 'OFF-ZZZZZZ', numberPending: false }));
        await assertFails(updateDoc(ord(owner(), 'p1'), { number: 'WR-0007', numberPending: true }));
        await assertFails(updateDoc(ord(owner(), 'p1'), { number: 'WR-0007', numberPending: false, total: 1 }));
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), { number: 'WR-0007', numberPending: false }));
      });
    });

    describe('stock movement types', () => {
      const mvs = () => collection(owner(), 'stockMovements');
      it('sale movements are negative and void_reversal movements are positive', async () => {
        await assertSucceeds(addDoc(mvs(), saleMovement()));
        await assertSucceeds(addDoc(mvs(), saleMovement({ type: 'void_reversal', qtyMilli: 37800 })));
        await assertFails(addDoc(mvs(), saleMovement({ qtyMilli: 37800 })));
        await assertFails(addDoc(mvs(), saleMovement({ qtyMilli: 0 })));
        await assertFails(addDoc(mvs(), saleMovement({ type: 'void_reversal', qtyMilli: -1000 })));
      });
      it('sale movements carry no reason or cost, and buyers cannot write them', async () => {
        await assertFails(addDoc(mvs(), saleMovement({ reason: 'damaged' })));
        await assertFails(addDoc(mvs(), saleMovement({ cost: 100 })));
        await assertFails(addDoc(collection(buyer('b1'), 'stockMovements'), saleMovement()));
      });
      it('adjust still needs a reason', async () => {
        await assertFails(addDoc(mvs(), saleMovement({ type: 'adjust', qtyMilli: -1000 })));
        await assertSucceeds(addDoc(mvs(), saleMovement({ type: 'adjust', qtyMilli: -1000, reason: 'damaged' })));
      });
    });

    describe('station/counters', () => {
      const counters = (db) => doc(db, 'station', 'counters');
      it('owner can create it already advanced to 2, or seed it at 1', async () => {
        await assertSucceeds(setDoc(counters(owner()), { nextOrderNumber: 2 }));
        await seed((db) => deleteDoc(counters(db)));
        await assertSucceeds(setDoc(counters(owner()), { nextOrderNumber: 1 }));
      });
      it('creating it at any other value is refused', async () => {
        await assertFails(setDoc(counters(owner()), { nextOrderNumber: 3 }));
        await assertFails(setDoc(counters(owner()), { nextOrderNumber: 0 }));
        await assertFails(setDoc(counters(owner()), { nextOrderNumber: '2' }));
        await assertFails(setDoc(counters(owner()), { nextOrderNumber: 2, extra: 1 }));
      });
      it('it may only go up by exactly 1', async () => {
        await seed((db) => setDoc(counters(db), { nextOrderNumber: 42 }));
        await assertSucceeds(updateDoc(counters(owner()), { nextOrderNumber: 43 }));
        await assertFails(updateDoc(counters(owner()), { nextOrderNumber: 45 })); // skip
        await assertFails(updateDoc(counters(owner()), { nextOrderNumber: 43 })); // repeat
        await assertFails(updateDoc(counters(owner()), { nextOrderNumber: 1 })); // back
        await assertFails(updateDoc(counters(owner()), { nextOrderNumber: increment(2) }));
      });
      it('buyers can read it (Stage 4, for the order transaction) but not change it alone, and nobody can delete it', async () => {
        await seed((db) => setDoc(counters(db), { nextOrderNumber: 5 }));
        await assertSucceeds(getDoc(counters(buyer('b1'))));
        await assertFails(getDoc(counters(anon())));
        await assertFails(updateDoc(counters(buyer('b1')), { nextOrderNumber: 6 }));
        await assertSucceeds(getDoc(counters(owner())));
        await assertFails(deleteDoc(counters(owner())));
      });
      it('a number-taking sale can run as one batch with the order carrying the taken number', async () => {
        await seed((db) => setDoc(counters(db), { nextOrderNumber: 7 }));
        const db = owner();
        const b = writeBatch(db);
        b.update(counters(db), { nextOrderNumber: 8 });
        b.set(ord(db, 'o1'), clean(sale({ number: 'WR-0007' })));
        await assertSucceeds(b.commit());
      });
    });
  });

  describe('buyer app orders (Stage 4)', () => {
    const ord = (db, id) => doc(db, 'orders', id);
    const counters = (db) => doc(db, 'station', 'counters');
    const FUTURE = new Date(Date.now() + 24 * 3600 * 1000);
    const FUTURE_END = new Date(Date.now() + 26 * 3600 * 1000);
    const refill = (qty = 3) => ({ kind: 'refill', refId: 's1_t1', name: 'Round 5 gal Purified', qty, unitPrice: 4000 });
    const addon = () => ({ kind: 'addon', refId: 'cap', name: 'Cap', qty: 1, unitPrice: 1500 });
    const address = (over = {}) => ({ line: '12 Rizal St', barangay: 'San Jose', city: 'Antipolo', landmark: 'Blue gate', ...over });

    // A valid cash PICKUP order of 3 containers (12000), buyer b1, taking number 7 of the counter.
    const appOrder = (over = {}) => ({
      number: 'WR-0007', numberPending: false, channel: 'app', fulfilment: 'pickup',
      status: 'PENDING', paymentStatus: 'UNPAID', paymentMethod: 'CASH', isDemoPayment: false,
      lines: [refill(3)], subtotal: 12000, total: 12000,
      customerId: 'b1', customerName: 'Maria', buyerUid: 'b1',
      deliveryFee: 0, fetchFee: 0, deposit: 0, borrowedGallons: 0,
      createdAt: new Date(), eventAt: serverTimestamp(), statusHistory: [{ status: 'PENDING', at: new Date() }],
      stockUsed: {}, ...over,
    });
    // Delivery of 3 containers: fee 3 x 1000, address and a future slot. Total 15000.
    const delivery = (over = {}) => appOrder({
      fulfilment: 'delivery', deliveryFee: 3000, total: 15000,
      address: address(), slotStart: FUTURE, slotEnd: FUTURE_END, ...over,
    });
    const fetch = (over = {}) => appOrder({
      fulfilment: 'fetch_refill', fetchFee: 3000, total: 15000,
      address: address(), slotStart: FUTURE, slotEnd: FUTURE_END, ...over,
    });
    const clean = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));

    // The transaction the app runs: read the counter, create the order, advance the counter.
    async function place(db, order, { id = 'o1', next = 8, last = id, create = false } = {}) {
      const b = writeBatch(db);
      b.set(ord(db, id), clean(order));
      if (create) {
        b.set(counters(db), { nextOrderNumber: next, lastOrderId: last });
      } else {
        b.update(counters(db), { nextOrderNumber: next, lastOrderId: last });
      }
      return b.commit();
    }

    beforeEach(async () => {
      await seedOwnerList();
      await seed(async (db) => {
        await setDoc(doc(db, 'station', 'settings'), settings());
        await setDoc(counters(db), { nextOrderNumber: 7 });
        await setDoc(doc(db, 'customers', 'b1'), customerDoc('b1', { creditEnabled: true, creditLimit: 50000, balance: 30000, createdAt: new Date() }));
        await setDoc(doc(db, 'customers', 'b2'), customerDoc('b2', { createdAt: new Date() }));
      });
    });

    describe('create', () => {
      it('pickup, cash', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder()));
      });
      it('delivery with address and a future slot', async () => {
        await assertSucceeds(place(buyer('b1'), delivery()));
      });
      it('fetch and refill with address and a future slot', async () => {
        await assertSucceeds(place(buyer('b1'), fetch()));
      });
      it('pickup may carry a future slot', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({ slotStart: FUTURE, slotEnd: FUTURE_END })));
      });
      it('with a borrowed gallon: deposit is borrowedGallons x station deposit', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({ borrowedGallons: 1, deposit: 15000, total: 27000 })));
        await assertFails(place(buyer('b1'), appOrder({ borrowedGallons: 1, deposit: 1, total: 12001 }), { id: 'o2' }));
        await assertFails(place(buyer('b1'), appOrder({ borrowedGallons: 4, deposit: 60000, total: 72000 }), { id: 'o3' }));
      });
      it('with add-on lines (add-ons bring no containers)', async () => {
        await assertSucceeds(place(buyer('b1'), delivery({ lines: [refill(3), addon()], subtotal: 13500, total: 16500 })));
      });
      // Stage 6 (decision D1): a demo e-wallet payment is held as PROCESSING when the order is
      // placed (these two tests used to create it PAID).
      it('demo GCash, held as PROCESSING with a demo reference', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({
          paymentMethod: 'GCASH', paymentStatus: 'PROCESSING', isDemoPayment: true, paymentRef: 'GC-DEMO-4F7K2Q',
        })));
      });
      it('demo Maya, held as PROCESSING with a demo reference', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({
          paymentMethod: 'MAYA', paymentStatus: 'PROCESSING', isDemoPayment: true, paymentRef: 'MY-DEMO-4F7K2Q',
        })));
      });
      it('a new demo e-wallet order can no longer be created PAID, UNPAID or REFUNDED', async () => {
        for (const paymentStatus of ['PAID', 'UNPAID', 'REFUNDED', 'ON_CREDIT']) {
          await assertFails(place(buyer('b1'), appOrder({
            paymentMethod: 'GCASH', paymentStatus, isDemoPayment: true, paymentRef: 'GC-DEMO-4F7K2Q',
          })));
        }
      });
      it('PROCESSING is only for GCash and Maya: cash and utang stay UNPAID', async () => {
        await assertFails(place(buyer('b1'), appOrder({ paymentStatus: 'PROCESSING' })));
        await assertFails(place(buyer('b1'), appOrder({ paymentMethod: 'UTANG', paymentStatus: 'PROCESSING' })));
      });
      it('a one-off order cannot take a scheduled order id', async () => {
        await assertFails(place(buyer('b1'), appOrder(), { id: 'sched_abc_20261201' }));
      });
      it('utang within the limit (balance 300 + 120 <= 500)', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({ paymentMethod: 'UTANG' })));
      });
      it('the first order ever creates the counter at 2 with WR-0001', async () => {
        await seed((db) => deleteDoc(counters(db)));
        await assertSucceeds(place(buyer('b1'), appOrder({ number: 'WR-0001' }), { next: 2, create: true }));
      });

      it('for someone else is refused (buyerUid or customerId)', async () => {
        await assertFails(place(buyer('b2'), appOrder()));
        await assertFails(place(buyer('b1'), appOrder({ buyerUid: 'b2' })));
        await assertFails(place(buyer('b1'), appOrder({ customerId: 'b2' })));
      });
      it('anonymous users cannot order', async () => {
        await assertFails(place(anon(), appOrder()));
      });
      it('wrong total is refused', async () => {
        await assertFails(place(buyer('b1'), appOrder({ total: 1 })));
        await assertFails(place(buyer('b1'), delivery({ total: 12000 })));
        await assertFails(place(buyer('b1'), appOrder({ subtotal: 100, total: 100 })));
      });
      it('fees must match the station fees and fulfilment', async () => {
        await assertFails(place(buyer('b1'), delivery({ deliveryFee: 1000, total: 13000 })));
        await assertFails(place(buyer('b1'), delivery({ deliveryFee: 0, total: 12000 })));
        await assertFails(place(buyer('b1'), appOrder({ deliveryFee: 3000, total: 15000 })));
        await assertFails(place(buyer('b1'), delivery({ fetchFee: 3000, total: 18000 })));
        await assertFails(place(buyer('b1'), fetch({ deliveryFee: 3000, total: 18000 })));
      });
      it('utang over the limit is refused (balance 300 + 120 + deposit > 500)', async () => {
        await assertFails(place(buyer('b1'), appOrder({
          paymentMethod: 'UTANG', lines: [refill(6)], subtotal: 24000, total: 24000,
        })));
      });
      it('utang with credit off is refused', async () => {
        await assertFails(place(buyer('b2'), appOrder({
          customerId: 'b2', buyerUid: 'b2', paymentMethod: 'UTANG',
        })));
      });
      it('counter not incremented is refused', async () => {
        const db = buyer('b1');
        const b = writeBatch(db);
        b.set(ord(db, 'o1'), clean(appOrder()));
        await assertFails(b.commit());
        const b2 = writeBatch(db);
        b2.set(ord(db, 'o1'), clean(appOrder()));
        b2.update(counters(db), { nextOrderNumber: 7, lastOrderId: 'o1' });
        await assertFails(b2.commit());
      });
      it('counter jump by 2 is refused', async () => {
        await assertFails(place(buyer('b1'), appOrder(), { next: 9 }));
      });
      it('an order number that is not the counter value used is refused', async () => {
        await assertFails(place(buyer('b1'), appOrder({ number: 'WR-0008' })));
        await assertFails(place(buyer('b1'), appOrder({ number: 'WR-0006' })));
        await assertFails(place(buyer('b1'), appOrder({ number: 'OFF-4F7K2Q', numberPending: true })));
      });
      it('lastOrderId must name the order created in the same commit', async () => {
        await assertFails(place(buyer('b1'), appOrder(), { last: 'someOtherOrder' }));
      });
      it('a buyer cannot move the counter without creating their own order', async () => {
        await assertFails(updateDoc(counters(buyer('b1')), { nextOrderNumber: 8, lastOrderId: 'o1' }));
        await seed((db) => setDoc(ord(db, 'o5'), clean(appOrder({ buyerUid: 'b2', customerId: 'b2', number: 'WR-0005' }))));
        // pointing at an order that already exists (or someone else's) does not count
        await assertFails(updateDoc(counters(buyer('b1')), { nextOrderNumber: 8, lastOrderId: 'o5' }));
      });
      it('a buyer cannot take a number for another buyer\'s order', async () => {
        const db = buyer('b1');
        const b = writeBatch(db);
        b.set(ord(db, 'o1'), clean(appOrder({ buyerUid: 'b2', customerId: 'b2' })));
        b.update(counters(db), { nextOrderNumber: 8, lastOrderId: 'o1' });
        await assertFails(b.commit());
      });
      it('wrong channel, status, history, pending number flag are refused', async () => {
        await assertFails(place(buyer('b1'), appOrder({ channel: 'walk_in' })));
        await assertFails(place(buyer('b1'), appOrder({ status: 'COMPLETED' })));
        await assertFails(place(buyer('b1'), appOrder({ status: 'ACCEPTED' })));
        await assertFails(place(buyer('b1'), appOrder({ statusHistory: [] })));
        await assertFails(place(buyer('b1'), appOrder({
          statusHistory: [{ status: 'PENDING', at: new Date() }, { status: 'ACCEPTED', at: new Date() }],
        })));
        await assertFails(place(buyer('b1'), appOrder({ statusHistory: [{ status: 'ACCEPTED', at: new Date() }] })));
        await assertFails(place(buyer('b1'), appOrder({ numberPending: true })));
        await assertFails(place(buyer('b1'), appOrder({ fulfilment: 'drone' })));
      });
      it('payment rules: unpaid cash/utang only, paid only with demo GCash/Maya and a reference', async () => {
        await assertFails(place(buyer('b1'), appOrder({ paymentStatus: 'PAID' })));
        await assertFails(place(buyer('b1'), appOrder({ paymentStatus: 'ON_CREDIT', paymentMethod: 'UTANG' })));
        await assertFails(place(buyer('b1'), appOrder({
          paymentMethod: 'GCASH', paymentStatus: 'PAID', isDemoPayment: true,
        })));
        await assertFails(place(buyer('b1'), appOrder({
          paymentMethod: 'GCASH', paymentStatus: 'PAID', isDemoPayment: true, paymentRef: 'MY-DEMO-4F7K2Q',
        })));
        await assertFails(place(buyer('b1'), appOrder({
          paymentMethod: 'MAYA', paymentStatus: 'PAID', isDemoPayment: true, paymentRef: 'real-ref',
        })));
        await assertFails(place(buyer('b1'), appOrder({
          paymentMethod: 'GCASH', paymentStatus: 'UNPAID', isDemoPayment: true, paymentRef: 'GC-DEMO-4F7K2Q',
        })));
        await assertFails(place(buyer('b1'), appOrder({ cashReceived: 20000, change: 8000 })));
      });
      it('delivery and fetch need an address and a slot; slot must be in the future and ordered', async () => {
        await assertFails(place(buyer('b1'), delivery({ address: undefined })));
        await assertFails(place(buyer('b1'), delivery({ slotStart: undefined, slotEnd: undefined })));
        await assertFails(place(buyer('b1'), delivery({ address: address({ line: '' }) })));
        await assertFails(place(buyer('b1'), delivery({ slotStart: new Date(Date.now() - 3600 * 1000), slotEnd: FUTURE })));
        await assertFails(place(buyer('b1'), delivery({ slotStart: FUTURE_END, slotEnd: FUTURE })));
        await assertFails(place(buyer('b1'), delivery({ slotStart: FUTURE, slotEnd: undefined })));
        await assertFails(place(buyer('b1'), fetch({ address: undefined })));
        await assertFails(place(buyer('b1'), appOrder({ address: address() })));
      });
      it('lines: at least 1 and at most 6, whole numbers, not negative', async () => {
        await assertFails(place(buyer('b1'), appOrder({ lines: [], subtotal: 0, total: 0 })));
        const seven = Array.from({ length: 7 }, () => refill(1));
        await assertFails(place(buyer('b1'), appOrder({ lines: seven, subtotal: 28000, total: 28000 })));
        const six = Array.from({ length: 6 }, () => refill(1));
        await assertSucceeds(place(buyer('b1'), appOrder({ lines: six, subtotal: 24000, total: 24000 })));
        await assertFails(place(buyer('b1'), appOrder({
          lines: [{ ...refill(1), unitPrice: -4000 }], subtotal: -4000, total: -4000,
        })));
        await assertFails(place(buyer('b1'), appOrder({ lines: [{ ...refill(1), qty: 1.5 }], subtotal: 6000, total: 6000 })));
      });
      it('worst case for the 1000-expression budget: 6 lines, delivery, borrowed gallon', async () => {
        const lines = Array.from({ length: 6 }, () => refill(1));
        await assertSucceeds(place(buyer('b1'), delivery({
          lines, subtotal: 24000, deliveryFee: 6000, borrowedGallons: 1, deposit: 15000, total: 45000,
        })));
      });
      it('worst case with utang and fetch & refill: 6 lines, borrowed gallon, credit check', async () => {
        await seed((db) => setDoc(doc(db, 'customers', 'b1'),
          customerDoc('b1', { creditEnabled: true, creditLimit: 100000, balance: 0, createdAt: new Date() })));
        const lines = Array.from({ length: 6 }, () => refill(1));
        await assertSucceeds(place(buyer('b1'), fetch({
          lines, subtotal: 24000, fetchFee: 6000, borrowedGallons: 1, deposit: 15000, total: 45000,
          paymentMethod: 'UTANG',
        })));
      });
      it('the owner cannot pre-set lastOrderId to skip the checks on a later buyer order', async () => {
        await assertFails(updateDoc(counters(owner()), { nextOrderNumber: 8, lastOrderId: 'o1' }));
        await assertSucceeds(updateDoc(counters(owner()), { nextOrderNumber: 8 }));
      });
      it('an order created without moving the counter is refused even if lastOrderId already names it', async () => {
        await seed((db) => setDoc(counters(db), { nextOrderNumber: 8, lastOrderId: 'o1' }));
        await assertFails(setDoc(ord(buyer('b1'), 'o1'), clean(appOrder({ number: 'WR-0007' }))));
      });
      it('unknown fields and cancelledAt on create are refused', async () => {
        await assertFails(place(buyer('b1'), appOrder({ isAdmin: true })));
        await assertFails(place(buyer('b1'), appOrder({ cancelledAt: new Date() })));
        await assertFails(place(buyer('b1'), appOrder({ stockUsed: { water: 1000 } })));
      });
      it('the owner cannot create app orders through the buyer path', async () => {
        await assertFails(place(owner(), appOrder()));
      });
    });

    describe('second order in a row', () => {
      it('numbers follow the counter: 7 then 8', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder(), { id: 'o1', next: 8 }));
        await assertSucceeds(place(buyer('b2'), appOrder({ number: 'WR-0008', buyerUid: 'b2', customerId: 'b2' }), { id: 'o2', next: 9 }));
      });
      it('counter values above 9999 keep working (WR-12345)', async () => {
        await seed((db) => setDoc(counters(db), { nextOrderNumber: 12345 }));
        await assertSucceeds(place(buyer('b1'), appOrder({ number: 'WR-12345' }), { next: 12346 }));
      });
      it('the owner can still take numbers for walk-ins after a buyer order', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder()));
        await assertSucceeds(updateDoc(counters(owner()), { nextOrderNumber: 9 }));
      });
    });

    describe('cancel', () => {
      const pending = (over = {}) => clean(appOrder({ createdAt: new Date(), statusHistory: [{ status: 'PENDING', at: T0 }], ...over }));
      const T0 = new Date(Date.now() - 60000);
      const history = [{ status: 'PENDING', at: T0 }];
      beforeEach(async () => {
        await seed(async (db) => {
          await setDoc(ord(db, 'p1'), pending());
          await setDoc(ord(db, 'p2'), pending({ buyerUid: 'b2', customerId: 'b2', number: 'WR-0002' }));
          await setDoc(ord(db, 'a1'), pending({
            status: 'ACCEPTED',
            statusHistory: [{ status: 'PENDING', at: T0 }, { status: 'ACCEPTED', at: new Date() }],
          }));
        });
      });
      const cancel = (db, id = 'p1', over = {}) => updateDoc(ord(db, id), {
        status: 'CANCELLED', cancelledAt: new Date(), eventAt: serverTimestamp(),
        statusHistory: [...history, { status: 'CANCELLED', at: new Date() }], ...over,
      });
      it('the buyer cancels their own PENDING order', async () => {
        await assertSucceeds(cancel(buyer('b1')));
      });
      it('cancel after ACCEPTED is refused', async () => {
        await assertFails(cancel(buyer('b1'), 'a1', {
          statusHistory: [{ status: 'PENDING', at: T0 }, { status: 'ACCEPTED', at: new Date() }, { status: 'CANCELLED', at: new Date() }],
        }));
      });
      it("cancelling someone else's order is refused", async () => {
        await assertFails(cancel(buyer('b1'), 'p2'));
        await assertFails(cancel(anon(), 'p1'));
      });
      it('only status, cancelledAt and statusHistory may change', async () => {
        await assertFails(cancel(buyer('b1'), 'p1', { total: 1 }));
        await assertFails(cancel(buyer('b1'), 'p1', { paymentStatus: 'PAID' }));
        await assertFails(cancel(buyer('b1'), 'p1', { buyerUid: 'b2' }));
      });
      it('the status must be CANCELLED, with exactly one new history entry and a cancel time', async () => {
        await assertFails(cancel(buyer('b1'), 'p1', { status: 'ACCEPTED' }));
        await assertFails(cancel(buyer('b1'), 'p1', { status: 'COMPLETED' }));
        await assertFails(cancel(buyer('b1'), 'p1', { statusHistory: history }));
        await assertFails(cancel(buyer('b1'), 'p1', {
          statusHistory: [...history, { status: 'CANCELLED', at: new Date() }, { status: 'CANCELLED', at: new Date() }],
        }));
        await assertFails(cancel(buyer('b1'), 'p1', { statusHistory: [{ status: 'CANCELLED', at: new Date() }] }));
        await assertFails(cancel(buyer('b1'), 'p1', { cancelledAt: 'now' }));
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), { status: 'CANCELLED', statusHistory: [...history, { status: 'CANCELLED', at: new Date() }] }));
      });
      it('a cancelled order cannot be changed again, and orders are never deleted', async () => {
        await assertSucceeds(cancel(buyer('b1')));
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), { status: 'PENDING' }));
        await assertFails(deleteDoc(ord(buyer('b1'), 'p1')));
      });
      it('the buyer cannot void or renumber an order', async () => {
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), { numberPending: false, number: 'WR-0099' }));
      });
    });

    describe('reading', () => {
      beforeEach(async () => {
        await seed(async (db) => {
          await setDoc(ord(db, 'm1'), clean(appOrder({ createdAt: new Date() })));
          await setDoc(ord(db, 'm2'), clean(appOrder({ createdAt: new Date(), number: 'WR-0006' })));
          await setDoc(ord(db, 'x1'), clean(appOrder({ buyerUid: 'b2', customerId: 'b2', createdAt: new Date(), number: 'WR-0005' })));
          await setDoc(ord(db, 'w1'), {
            channel: 'walk_in', number: 'WR-0001', status: 'COMPLETED', createdAt: new Date(),
          });
        });
      });
      it('a buyer reads their own order', async () => {
        await assertSucceeds(getDoc(ord(buyer('b1'), 'm1')));
      });
      it("a buyer cannot read another buyer's order or a walk-in", async () => {
        await assertFails(getDoc(ord(buyer('b1'), 'x1')));
        await assertFails(getDoc(ord(buyer('b1'), 'w1')));
      });
      it('a list filtered by buyerUid (newest first) works', async () => {
        const snap = await assertSucceeds(getDocs(query(collection(buyer('b1'), 'orders'),
          where('buyerUid', '==', 'b1'), orderBy('createdAt', 'desc'))));
        if (snap.size !== 2) throw new Error(`expected 2 own orders, got ${snap.size}`);
      });
      it('a list without the buyerUid filter, or with someone else\'s, is refused', async () => {
        await assertFails(getDocs(collection(buyer('b1'), 'orders')));
        await assertFails(getDocs(query(collection(buyer('b1'), 'orders'), orderBy('createdAt', 'desc'))));
        await assertFails(getDocs(query(collection(buyer('b1'), 'orders'), where('buyerUid', '==', 'b2'))));
        await assertFails(getDocs(query(collection(buyer('b1'), 'orders'), where('channel', '==', 'app'))));
      });
      it('the owner reads and lists everything', async () => {
        await assertSucceeds(getDoc(ord(owner(), 'x1')));
        await assertSucceeds(getDocs(collection(owner(), 'orders')));
      });
      it('a buyer reads their own customer record (credit check) but not others, and not inventory', async () => {
        await seed((db) => setDoc(doc(db, 'inventory', 'water'), { name: 'Water', unit: 'liters' }));
        await assertSucceeds(getDoc(doc(buyer('b1'), 'customers', 'b1')));
        await assertFails(getDoc(doc(buyer('b1'), 'customers', 'b2')));
        await assertFails(getDocs(collection(buyer('b1'), 'customers')));
        await assertFails(getDoc(doc(buyer('b1'), 'inventory', 'water')));
        await assertFails(getDocs(collection(buyer('b1'), 'inventory')));
      });
    });

    describe('delivery slots in station/settings', () => {
      const ref = (db) => doc(db, 'station', 'settings');
      it('the owner can save a valid slot list, including an empty one', async () => {
        await assertSucceeds(updateDoc(ref(owner()), { slots: [
          { start: '08:00', end: '10:00' }, { start: '13:00', end: '15:00' }] }));
        await assertSucceeds(updateDoc(ref(owner()), { slots: [] }));
      });
      it('a buyer cannot change the slots', async () => {
        await assertFails(updateDoc(ref(buyer('b1')), { slots: [{ start: '08:00', end: '10:00' }] }));
      });
      it('bad slot shapes are refused', async () => {
        for (const bad of [
          [{ start: '10:00', end: '08:00' }],
          [{ start: '08:00', end: '08:00' }],
          [{ start: '8:00', end: '10:00' }],
          [{ start: '08:00' }],
          [{ start: '08:00', end: '10:00', extra: 1 }],
          [{ start: 480, end: 600 }],
          ['08:00-10:00'],
          Array.from({ length: 13 }, () => ({ start: '08:00', end: '09:00' })),
          'all day',
        ]) {
          await assertFails(updateDoc(ref(owner()), { slots: bad }));
        }
      });
    });
  });


  describe('owner order handling (Stage 5)', () => {
    const ord = (db, id) => doc(db, 'orders', id);
    const note = (db, uid, id) => doc(db, 'users', uid, 'notifications', id);
    const T = (n) => new Date(1760000000000 + n * 60000);
    const clean = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));
    const PATH = {
      delivery: ['PENDING', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY', 'COMPLETED'],
      fetch_refill: ['PENDING', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY', 'COMPLETED'],
      pickup: ['PENDING', 'ACCEPTED', 'PREPARING', 'READY_FOR_PICKUP', 'COMPLETED'],
    };
    // The history an order has when it has reached `status` along its path.
    const history = (fulfilment, status) => PATH[fulfilment]
      .slice(0, PATH[fulfilment].indexOf(status) + 1).map((s, i) => ({ status: s, at: T(i) }));
    const orderDoc = (fulfilment, status, over = {}) => clean({
      number: 'WR-0007', numberPending: false, channel: 'app', fulfilment, status,
      paymentStatus: 'UNPAID', paymentMethod: 'CASH', isDemoPayment: false,
      lines: [{ kind: 'refill', refId: 's1_t1', name: 'Round 5 gal', qty: 3, unitPrice: 4000 }],
      subtotal: 12000, total: 12000, customerId: 'b1', customerName: 'Maria', buyerUid: 'b1',
      deliveryFee: 0, fetchFee: 0, deposit: 0, borrowedGallons: 0,
      createdAt: T(0), statusHistory: history(fulfilment, status), stockUsed: {}, ...over,
    });
    const put = (id, fulfilment, status, over = {}) =>
      seed((db) => setDoc(ord(db, id), orderDoc(fulfilment, status, over)));
    // The fields an owner step writes: the new status and one more history entry.
    const stepPatch = (fulfilment, from, to, over = {}) => ({
      status: to, eventAt: serverTimestamp(), statusHistory: [...history(fulfilment, from), { status: to, at: new Date() }], ...over,
    });
    const notice = (over = {}) => ({
      title: 'Order accepted', body: 'WR-0007 is accepted.', orderId: 'o1', read: false,
      createdAt: new Date(), ...over,
    });
    const nena = (over = {}) => ({
      name: 'Maria', mobile: '+639171234567', address: '', landmark: '', creditEnabled: true,
      creditLimit: 50000, balance: 30000, gallonsHeld: 0, totalSpent: 0, orderCount: 0,
      createdAt: new Date(), ...over,
    });

    beforeEach(async () => {
      await seedOwnerList();
      await seed(async (db) => {
        await setDoc(doc(db, 'customers', 'b1'), nena());
        await setDoc(doc(db, 'customers', 'b2'), nena({ name: 'Other', creditEnabled: false, balance: 0 }));
        await setDoc(doc(db, 'inventory', 'water'), { name: 'Water', unit: 'liters', onHandMilli: 500000 });
      });
    });

    describe('status steps', () => {
      for (const fulfilment of ['delivery', 'fetch_refill', 'pickup']) {
        it(`every allowed step for ${fulfilment}`, async () => {
          const path = PATH[fulfilment];
          for (let i = 0; i < 3; i += 1) {
            await put('o1', fulfilment, path[i]);
            await assertSucceeds(updateDoc(ord(owner(), 'o1'), stepPatch(fulfilment, path[i], path[i + 1])));
          }
        });
      }
      it('the owner steps with the notification in the same batch', async () => {
        await put('o1', 'delivery', 'PENDING');
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), stepPatch('delivery', 'PENDING', 'ACCEPTED'));
        b.set(note(db, 'b1', 'n1'), notice());
        await assertSucceeds(b.commit());
      });
      it('a buyer cannot accept or move an order', async () => {
        await put('o1', 'delivery', 'PENDING');
        await assertFails(updateDoc(ord(buyer('b1'), 'o1'), stepPatch('delivery', 'PENDING', 'ACCEPTED')));
        await put('o1', 'delivery', 'ACCEPTED');
        await assertFails(updateDoc(ord(buyer('b1'), 'o1'), stepPatch('delivery', 'ACCEPTED', 'PREPARING')));
        await assertFails(updateDoc(ord(anon(), 'o1'), stepPatch('delivery', 'ACCEPTED', 'PREPARING')));
      });
      it('the owner cannot skip PREPARING', async () => {
        await put('o1', 'delivery', 'PENDING');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PENDING', 'PREPARING')));
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PENDING', 'OUT_FOR_DELIVERY')));
        await put('o1', 'delivery', 'ACCEPTED');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'ACCEPTED', 'OUT_FOR_DELIVERY')));
        await put('o1', 'pickup', 'ACCEPTED');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('pickup', 'ACCEPTED', 'READY_FOR_PICKUP')));
      });
      it('a pickup order cannot go out for delivery, a delivery cannot be ready for pickup', async () => {
        await put('o1', 'pickup', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('pickup', 'PREPARING', 'OUT_FOR_DELIVERY')));
        await put('o1', 'delivery', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'READY_FOR_PICKUP')));
        await put('o1', 'fetch_refill', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('fetch_refill', 'PREPARING', 'READY_FOR_PICKUP')));
      });
      it('no step backwards, sideways or out of a final status', async () => {
        await put('o1', 'delivery', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'ACCEPTED')));
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'PENDING')));
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'CANCELLED')));
        await put('o1', 'delivery', 'PENDING', { status: 'CANCELLED', statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'CANCELLED', at: T(1) }] });
        await assertFails(updateDoc(ord(owner(), 'o1'), {
          status: 'ACCEPTED', statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'CANCELLED', at: T(1) }, { status: 'ACCEPTED', at: new Date() }],
        }));
      });
      it('each step appends exactly one history entry with the new status', async () => {
        await put('o1', 'delivery', 'PENDING');
        const h = history('delivery', 'PENDING');
        const at = new Date();
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: h }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [...h, { status: 'ACCEPTED', at }, { status: 'ACCEPTED', at }] }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [...h, { status: 'PREPARING', at }] }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [{ status: 'ACCEPTED', at }] }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [{ status: 'PENDING', at: T(9) }, { status: 'ACCEPTED', at }] }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [...h, { status: 'ACCEPTED', at: 'now' }] }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [...h, { status: 'ACCEPTED', at, by: 'me' }] }));
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', eventAt: serverTimestamp(), statusHistory: [...h, { status: 'ACCEPTED', at }] }));
      });
      it('a step cannot change anything else', async () => {
        for (const extra of [{ total: 1 }, { paymentStatus: 'PAID' }, { buyerUid: 'b2' }, { lines: [] },
          { declineReason: 'OTHER' }, { number: 'WR-0099' }, { voidReason: 'OTHER' }, { stockUsed: { water: 1 } }]) {
          await put('o1', 'delivery', 'PENDING');
          await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PENDING', 'ACCEPTED', extra)));
        }
      });
      it('a rider note may be set only when going out for delivery', async () => {
        await put('o1', 'delivery', 'PREPARING');
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'OUT_FOR_DELIVERY', { riderNote: 'Kuya Jun, blue motorbike' })));
        await put('o1', 'delivery', 'ACCEPTED');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'ACCEPTED', 'PREPARING', { riderNote: 'x' })));
        await put('o1', 'delivery', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'OUT_FOR_DELIVERY', { riderNote: 'x'.repeat(121) })));
        await assertFails(updateDoc(ord(owner(), 'o1'), stepPatch('delivery', 'PREPARING', 'OUT_FOR_DELIVERY', { riderNote: 5 })));
      });
      it('walk-in sales are not stepped', async () => {
        await seed((db) => setDoc(ord(db, 'w1'), orderDoc('pickup', 'PENDING', { channel: 'walk_in' })));
        await assertFails(updateDoc(ord(owner(), 'w1'), stepPatch('pickup', 'PENDING', 'ACCEPTED')));
      });
    });

    describe('decline', () => {
      const decline = (over = {}) => ({
        ...stepPatch('delivery', 'PENDING', 'DECLINED'), declineReason: 'OUT_OF_STOCK', ...over,
      });
      beforeEach(() => put('o1', 'delivery', 'PENDING'));
      it('every reason works', async () => {
        for (const r of ['OUT_OF_STOCK', 'NO_RIDER', 'OUTSIDE_AREA', 'STATION_CLOSED']) {
          await put('o1', 'delivery', 'PENDING');
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), decline({ declineReason: r })));
        }
        await put('o1', 'delivery', 'PENDING');
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), decline({ declineReason: 'NO_RIDER', declineNote: 'All out today' })));
      });
      it('OTHER needs a note', async () => {
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ declineReason: 'OTHER' })));
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ declineReason: 'OTHER', declineNote: '' })));
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), decline({ declineReason: 'OTHER', declineNote: 'Water supply cut' })));
      });
      it('a decline without or with a bad reason or note is refused', async () => {
        const { declineReason, ...none } = decline();
        await assertFails(updateDoc(ord(owner(), 'o1'), none));
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ declineReason: 'BORED' })));
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ declineNote: 'x'.repeat(201) })));
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ declineNote: 7 })));
      });
      it('only a PENDING order can be declined, and only by the owner', async () => {
        await put('o1', 'delivery', 'ACCEPTED');
        await assertFails(updateDoc(ord(owner(), 'o1'), {
          ...stepPatch('delivery', 'ACCEPTED', 'DECLINED'), declineReason: 'OUT_OF_STOCK',
        }));
        await put('o1', 'delivery', 'PENDING');
        await assertFails(updateDoc(ord(buyer('b1'), 'o1'), decline()));
      });
      it('the decline needs exactly one DECLINED history entry and changes nothing else', async () => {
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ statusHistory: history('delivery', 'PENDING') })));
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ total: 1 })));
        await assertFails(updateDoc(ord(owner(), 'o1'), decline({ paymentStatus: 'PAID' })));
      });
      it('a decline can carry the buyer notification', async () => {
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), decline());
        b.set(note(db, 'b1', 'n1'), notice({ title: 'Order declined' }));
        await assertSucceeds(b.commit());
      });
    });

    describe('rider note', () => {
      it('is set on an ACCEPTED, PREPARING or OUT_FOR_DELIVERY delivery order, status untouched', async () => {
        for (const s of ['ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY']) {
          await put('o1', 'delivery', s);
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), { riderNote: 'Kuya Jun, blue motorbike' }));
        }
        await put('o1', 'fetch_refill', 'PREPARING');
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), { riderNote: 'Ate Lyn' }));
      });
      it('can be cleared', async () => {
        await put('o1', 'delivery', 'PREPARING', { riderNote: 'Kuya Jun' });
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), { riderNote: deleteField() }));
      });
      it('is refused for pickup, PENDING, COMPLETED, too long, and for buyers', async () => {
        await put('o1', 'pickup', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x' }));
        await put('o1', 'delivery', 'PENDING');
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x' }));
        await put('o1', 'delivery', 'COMPLETED', { paymentStatus: 'PAID' });
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x' }));
        await put('o1', 'delivery', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x'.repeat(121) }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: '' }));
        await assertFails(updateDoc(ord(buyer('b1'), 'o1'), { riderNote: 'x' }));
      });
      it('changes nothing else: no status, no history', async () => {
        await put('o1', 'delivery', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x', status: 'OUT_FOR_DELIVERY' }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x', total: 1 }));
        await assertFails(updateDoc(ord(owner(), 'o1'), { riderNote: 'x', paymentStatus: 'PAID' }));
      });
    });

    describe('complete', () => {
      const done = (fulfilment, over = {}) => ({
        ...stepPatch(fulfilment, fulfilment === 'pickup' ? 'READY_FOR_PICKUP' : 'OUT_FOR_DELIVERY', 'COMPLETED'),
        paymentStatus: 'PAID', paymentMethod: 'CASH', stockUsed: { water: 56700 }, ...over,
      });
      const ready = (fulfilment) => (fulfilment === 'pickup' ? 'READY_FOR_PICKUP' : 'OUT_FOR_DELIVERY');

      it('a cash order completes as PAID for every fulfilment', async () => {
        for (const f of ['delivery', 'fetch_refill', 'pickup']) {
          await put('o1', f, ready(f));
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), done(f)));
        }
      });
      it('a cash order with cash received and change', async () => {
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY');
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), done('delivery', { cashReceived: 20000, change: 8000 })));
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY');
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { cashReceived: 20000, change: 7000 })));
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { cashReceived: 20000 })));
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { cashReceived: 12000, change: -0.5 })));
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { cashReceived: 10000, change: -2000 })));
      });
      it('completing UNPAID is refused', async () => {
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY');
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { paymentStatus: 'UNPAID' })));
        const { paymentStatus, paymentMethod, ...bare } = done('delivery');
        await assertFails(updateDoc(ord(owner(), 'o1'), bare));
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { paymentStatus: 'REFUNDED' })));
      });
      it('only from the handover status, with one COMPLETED history entry, by the owner', async () => {
        await put('o1', 'delivery', 'PREPARING');
        await assertFails(updateDoc(ord(owner(), 'o1'), { ...done('delivery'), statusHistory: [...history('delivery', 'PREPARING'), { status: 'COMPLETED', at: new Date() }] }));
        await put('o1', 'pickup', 'OUT_FOR_DELIVERY', { statusHistory: [...history('pickup', 'PREPARING'), { status: 'OUT_FOR_DELIVERY', at: T(3) }] });
        await assertFails(updateDoc(ord(owner(), 'o1'), done('pickup')));
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY');
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { statusHistory: history('delivery', 'OUT_FOR_DELIVERY') })));
        await assertFails(updateDoc(ord(buyer('b1'), 'o1'), done('delivery')));
      });
      it('completion cannot change the total, lines, buyer or the method on a demo order', async () => {
        for (const extra of [{ total: 1 }, { subtotal: 1 }, { buyerUid: 'b2' }, { lines: [] }, { deposit: 1 }]) {
          await put('o1', 'delivery', 'OUT_FOR_DELIVERY');
          await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', extra)));
        }
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY', {
          paymentStatus: 'PAID', paymentMethod: 'GCASH', isDemoPayment: true, paymentRef: 'GC-DEMO-ABCD',
        });
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { paymentMethod: 'CASH' })));
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { paymentMethod: 'GCASH', paymentStatus: 'ON_CREDIT' })));
        await assertFails(updateDoc(ord(owner(), 'o1'), done('delivery', { paymentMethod: 'GCASH', paymentStatus: 'UNPAID' })));
      });
      it('a demo e-wallet order stays PAID', async () => {
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY', {
          paymentStatus: 'PAID', paymentMethod: 'MAYA', isDemoPayment: true, paymentRef: 'MY-DEMO-ABCD',
        });
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), {
          ...stepPatch('delivery', 'OUT_FOR_DELIVERY', 'COMPLETED'), stockUsed: { water: 56700 },
        }));
      });

      describe('utang', () => {
        beforeEach(() => put('o1', 'delivery', 'OUT_FOR_DELIVERY', { paymentMethod: 'UTANG' }));
        const credit = (over = {}) => ({
          customerId: 'b1', type: 'charge', amount: 12000, orderId: 'o1', at: new Date(), ...over,
        });
        const utangBatch = (db, { bump = 12000, patch = {}, withLedger = true } = {}) => {
          const b = writeBatch(db);
          b.update(ord(db, 'o1'), done('delivery', { paymentStatus: 'ON_CREDIT', paymentMethod: 'UTANG', ...patch }));
          const led = doc(collection(db, 'creditLedger'));
          if (withLedger) b.set(led, credit());
          b.update(doc(db, 'customers', 'b1'), {
            balance: increment(bump), lastLedgerId: led.id, totalSpent: increment(12000), orderCount: increment(1),
          });
          return b;
        };
        it('charges the balance within the limit', async () => {
          await assertSucceeds(utangBatch(owner()).commit());
        });
        it('exactly at the limit is fine', async () => {
          await seed((db) => setDoc(doc(db, 'customers', 'b1'), nena({ balance: 38000 })));
          await assertSucceeds(utangBatch(owner()).commit());
        });
        it('over the limit is refused', async () => {
          await seed((db) => setDoc(doc(db, 'customers', 'b1'), nena({ balance: 38001 })));
          await assertFails(utangBatch(owner()).commit());
        });
        it('credit switched off is refused', async () => {
          await seed((db) => setDoc(doc(db, 'customers', 'b1'), nena({ creditEnabled: false, balance: 0 })));
          await assertFails(utangBatch(owner()).commit());
        });
        it('the balance must rise by exactly the total in the same batch', async () => {
          await assertFails(utangBatch(owner(), { bump: 11999 }).commit());
          await assertFails(utangBatch(owner(), { bump: 0 }).commit());
          const db = owner();
          const alone = writeBatch(db);
          alone.update(ord(db, 'o1'), done('delivery', { paymentStatus: 'ON_CREDIT', paymentMethod: 'UTANG' }));
          await assertFails(alone.commit());
        });
        it('ON_CREDIT with cash fields, or on a PAID demo order, is refused', async () => {
          await assertFails(utangBatch(owner(), { patch: { cashReceived: 12000, change: 0 } }).commit());
          await assertFails(utangBatch(owner(), { patch: { paymentMethod: 'CASH' } }).commit());
        });
        it('utang for an order whose customer record is missing is refused', async () => {
          await put('o1', 'delivery', 'OUT_FOR_DELIVERY', { customerId: 'ghost' });
          await assertFails(utangBatch(owner()).commit());
        });
      });

      it('the full completion batch: order, stock, inventory, container lend and customer totals', async () => {
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY', { borrowedGallons: 1, deposit: 15000, total: 27000 });
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), done('delivery'));
        b.set(doc(collection(db, 'stockMovements')), { itemId: 'water', type: 'sale', qtyMilli: -56700, note: 'Order WR-0007', at: new Date() });
        b.update(doc(db, 'inventory', 'water'), { onHandMilli: increment(-56700) });
        const lendRef = doc(collection(db, 'containerLedger'));
        b.set(lendRef, { customerId: 'b1', type: 'lend', qty: 1, deposit: 15000, orderId: 'o1', at: new Date() });
        b.update(doc(db, 'customers', 'b1'), {
          gallonsHeld: increment(1), depositHeld: increment(15000), lastContainerId: lendRef.id,
          totalSpent: increment(27000), orderCount: increment(1),
        });
        b.set(note(db, 'b1', 'n1'), notice({ title: 'Order delivered' }));
        await assertSucceeds(b.commit());
      });
    });

    describe('void an app order', () => {
      const voidPatch = (over = {}) => ({
        status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: new Date(), eventAt: serverTimestamp(),
        statusHistory: [...history('delivery', 'COMPLETED'), { status: 'VOIDED', at: new Date() }], ...over,
      });
      it('the owner voids a completed cash app order with the gallon return and a notification', async () => {
        await put('o1', 'delivery', 'COMPLETED', { paymentStatus: 'PAID', borrowedGallons: 1, deposit: 15000, total: 27000 });
        await seed((db) => setDoc(doc(db, 'customers', 'b1'), nena({ gallonsHeld: 1, depositHeld: 15000, totalSpent: 27000, orderCount: 1 })));
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), voidPatch());
        const backRef = doc(collection(db, 'containerLedger'));
        b.set(backRef, { customerId: 'b1', type: 'return', qty: 1, deposit: 15000, orderId: 'o1', at: new Date() });
        b.update(doc(db, 'customers', 'b1'), {
          gallonsHeld: increment(-1), depositHeld: increment(-15000), lastContainerId: backRef.id,
          totalSpent: increment(-27000), orderCount: increment(-1),
        });
        b.set(note(db, 'b1', 'n1'), notice({ title: 'Order voided' }));
        await assertSucceeds(b.commit());
      });
      it('an utang app order must take its total off the balance in the same batch', async () => {
        await put('o1', 'delivery', 'COMPLETED', { paymentStatus: 'ON_CREDIT', paymentMethod: 'UTANG' });
        const db = owner();
        const bad = writeBatch(db);
        bad.update(ord(db, 'o1'), voidPatch());
        await assertFails(bad.commit());
        const good = writeBatch(db);
        good.update(ord(db, 'o1'), voidPatch());
        const led = doc(collection(db, 'creditLedger'));
        good.set(led, { customerId: 'b1', type: 'adjust', amount: -12000, orderId: 'o1', note: 'Void WR-0007', at: new Date() });
        good.update(doc(db, 'customers', 'b1'), { balance: increment(-12000), lastLedgerId: led.id });
        await assertSucceeds(good.commit());
      });
      it('buyers cannot void, and only a completed order can be voided', async () => {
        await put('o1', 'delivery', 'COMPLETED', { paymentStatus: 'PAID' });
        await assertFails(updateDoc(ord(buyer('b1'), 'o1'), voidPatch()));
        await put('o1', 'delivery', 'OUT_FOR_DELIVERY');
        await assertFails(updateDoc(ord(owner(), 'o1'), {
          ...voidPatch(), statusHistory: [...history('delivery', 'OUT_FOR_DELIVERY'), { status: 'VOIDED', at: new Date() }],
        }));
      });
    });

    describe('users/{uid}/notifications', () => {
      beforeEach(async () => {
        await put('o1', 'delivery', 'PENDING');
        await put('o2', 'delivery', 'PENDING', { buyerUid: 'b2', customerId: 'b2', number: 'WR-0008' });
        await seed(async (db) => {
          await setDoc(note(db, 'b1', 'n1'), notice({ createdAt: T(5) }));
          await setDoc(note(db, 'b2', 'n9'), notice({ orderId: 'o2', createdAt: T(5) }));
        });
      });
      const accept = (db, id = 'o1') => stepPatch('delivery', 'PENDING', 'ACCEPTED');
      const withNotice = async (uid, data, orderId = 'o1') => {
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, orderId), accept());
        b.set(note(db, uid, 'new1'), data);
        return b.commit();
      };

      it('the owner creates it with the status change of that buyer\'s order', async () => {
        await assertSucceeds(withNotice('b1', notice()));
      });
      it('a notification for another buyer\'s order is refused', async () => {
        await assertFails(withNotice('b2', notice({ orderId: 'o1' })));
        await assertFails(withNotice('b1', notice({ orderId: 'o2' }), 'o1'));
      });
      it('a notification with no status change of the order in the same commit is refused', async () => {
        await assertFails(setDoc(note(owner(), 'b1', 'new1'), notice()));
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), { riderNote: 'x' }); // not a status change
        b.set(note(db, 'b1', 'new1'), notice());
        await assertFails(b.commit());
      });
      it('a notification for a missing order is refused', async () => {
        await assertFails(withNotice('b1', notice({ orderId: 'nope' })));
      });
      it('shape: unread, known keys, title and time required', async () => {
        await assertFails(withNotice('b1', notice({ read: true })));
        await assertFails(withNotice('b1', notice({ extra: 1 })));
        await assertFails(withNotice('b1', notice({ title: '' })));
        await assertFails(withNotice('b1', notice({ title: 'x'.repeat(101) })));
        await assertFails(withNotice('b1', notice({ body: 5 })));
        await assertFails(withNotice('b1', notice({ createdAt: 'now' })));
        const { orderId, ...noOrder } = notice();
        await assertFails(withNotice('b1', noOrder));
      });
      it('a buyer cannot create notifications, not even their own', async () => {
        await assertFails(setDoc(note(buyer('b1'), 'b1', 'x'), notice()));
        const db = buyer('b1');
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), { status: 'CANCELLED', cancelledAt: new Date(), statusHistory: [...history('delivery', 'PENDING'), { status: 'CANCELLED', at: new Date() }] });
        b.set(note(db, 'b1', 'x'), notice());
        await assertFails(b.commit());
        await assertFails(setDoc(note(anon(), 'b1', 'x'), notice()));
      });
      it('a buyer reads their own notifications, not another buyer\'s, and the owner cannot list them', async () => {
        await assertSucceeds(getDoc(note(buyer('b1'), 'b1', 'n1')));
        await assertSucceeds(getDocs(query(collection(buyer('b1'), 'users', 'b1', 'notifications'), orderBy('createdAt', 'desc'))));
        await assertSucceeds(getDocs(query(collection(buyer('b1'), 'users', 'b1', 'notifications'), where('read', '==', false))));
        await assertFails(getDoc(note(buyer('b1'), 'b2', 'n9')));
        await assertFails(getDocs(collection(buyer('b1'), 'users', 'b2', 'notifications')));
        await assertFails(getDoc(note(anon(), 'b1', 'n1')));
        await assertFails(getDoc(note(owner(), 'b1', 'n1')));
      });
      it('a buyer marks their own notification as read', async () => {
        await assertSucceeds(updateDoc(note(buyer('b1'), 'b1', 'n1'), { read: true }));
      });
      it('a buyer marks all as read in one batch', async () => {
        await seed((db) => setDoc(note(db, 'b1', 'n2'), notice({ createdAt: T(6) })));
        const db = buyer('b1');
        const b = writeBatch(db);
        b.update(note(db, 'b1', 'n1'), { read: true });
        b.update(note(db, 'b1', 'n2'), { read: true });
        await assertSucceeds(b.commit());
      });
      it('marking someone else\'s notification is refused', async () => {
        await assertFails(updateDoc(note(buyer('b1'), 'b2', 'n9'), { read: true }));
        await assertFails(updateDoc(note(owner(), 'b1', 'n1'), { read: true }));
        await assertFails(updateDoc(note(anon(), 'b1', 'n1'), { read: true }));
      });
      it('a buyer cannot change anything but read false to true', async () => {
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n1'), { title: 'Free water' }));
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n1'), { body: 'x' }));
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n1'), { orderId: 'o2' }));
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n1'), { read: true, title: 'Free water' }));
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n1'), { read: 'yes' }));
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n1'), { createdAt: new Date() }));
        await seed((db) => setDoc(note(db, 'b1', 'n3'), notice({ read: true })));
        await assertFails(updateDoc(note(buyer('b1'), 'b1', 'n3'), { read: false }));
      });
      it('nobody deletes a notification', async () => {
        await assertFails(deleteDoc(note(buyer('b1'), 'b1', 'n1')));
        await assertFails(deleteDoc(note(owner(), 'b1', 'n1')));
      });
    });

    describe('containerLedger', () => {
      const entry = (over = {}) => ({
        customerId: 'b1', type: 'lend', qty: 1, deposit: 15000, orderId: 'o1', at: new Date(), ...over,
      });
      // (Stage 7: every entry is written with the customer's gallons change, see moveBatch.)
      const entryBatch = (db, over = {}) => {
        const e = entry(over);
        const b = writeBatch(db);
        const ref = doc(collection(db, 'containerLedger'));
        b.set(ref, e);
        b.update(doc(db, 'customers', 'b1'), {
          gallonsHeld: increment(e.type === 'return' ? -1 : 1),
          depositHeld: increment(e.type === 'return' ? -15000 : 15000), lastContainerId: ref.id,
        });
        return b;
      };
      beforeEach(() => seed((db) => setDoc(doc(db, 'customers', 'b1'),
        nena({ gallonsHeld: 2, depositHeld: 30000 }))));
      it('the owner creates lend and return entries', async () => {
        await assertSucceeds(entryBatch(owner()).commit());
        await assertSucceeds(entryBatch(owner(), { type: 'return' }).commit());
        const { deposit, orderId, ...bare } = entry();
        const db = owner();
        const b = writeBatch(db);
        const ref = doc(collection(db, 'containerLedger'));
        b.set(ref, bare);
        b.update(doc(db, 'customers', 'b1'), { gallonsHeld: increment(1), lastContainerId: ref.id });
        await assertSucceeds(b.commit());
      });
      it('quantity must be a whole number above zero', async () => {
        for (const qty of [0, -1, 1.5, '1']) {
          await assertFails(entryBatch(owner(), { qty }).commit());
        }
      });
      it('type, keys, deposit and time are checked', async () => {
        await assertFails(entryBatch(owner(), { type: 'sell' }).commit());
        await assertFails(entryBatch(owner(), { extra: 1 }).commit());
        await assertFails(entryBatch(owner(), { deposit: -1 }).commit());
        await assertFails(entryBatch(owner(), { customerId: '' }).commit());
        await assertFails(entryBatch(owner(), { at: 'now' }).commit());
      });
      it('buyers cannot write it; they read only their own; entries are never edited or deleted', async () => {
        await assertFails(addDoc(collection(buyer('b1'), 'containerLedger'), entry()));
        await assertFails(addDoc(collection(anon(), 'containerLedger'), entry()));
        await seed((db) => setDoc(doc(db, 'containerLedger', 'e1'), entry()));
        await assertSucceeds(getDoc(doc(buyer('b1'), 'containerLedger', 'e1')));
        await assertFails(getDoc(doc(buyer('b2'), 'containerLedger', 'e1')));
        await assertSucceeds(getDoc(doc(owner(), 'containerLedger', 'e1')));
        await assertFails(updateDoc(doc(owner(), 'containerLedger', 'e1'), { qty: 2 }));
        await assertFails(deleteDoc(doc(owner(), 'containerLedger', 'e1')));
      });
    });

    describe('customers.gallonsHeld', () => {
      it('goes up and back down, but never below zero', async () => {
        // (Stage 7: each change comes with its container ledger entry, see moveBatch.)
        await assertSucceeds(moveBatch(owner(), 'b1', { gallons: 2, deposit: 30000 }).commit());
        await assertSucceeds(moveBatch(owner(), 'b1', { gallons: -2, deposit: -30000 }).commit());
        await assertFails(moveBatch(owner(), 'b1', { gallons: -1, deposit: -15000 }).commit());
        await assertFails(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: -1 }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: 1.5 }));
      });
      it('a buyer still cannot change it', async () => {
        await assertFails(updateDoc(doc(buyer('b1'), 'customers', 'b1'), { gallonsHeld: 5 }));
      });
    });
  });

  describe('schedules and held demo payments (Stage 6)', () => {
    const sch = (db, id = 'sch1') => doc(db, 'schedules', id);
    const ord = (db, id) => doc(db, 'orders', id);
    const counters = (db) => doc(db, 'station', 'counters');
    const note = (db, uid, id) => doc(db, 'users', uid, 'notifications', id);
    const clean = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));

    // Station (Manila, UTC+8) calendar, counted from now: day(0) is today, day(1) tomorrow.
    const day = (offset) => {
      const d = new Date(Date.now() + 8 * 3600 * 1000 + offset * 24 * 3600 * 1000);
      const pad = (n) => String(n).padStart(2, '0');
      const y = d.getUTCFullYear();
      const m = d.getUTCMonth();
      const dd = d.getUTCDate();
      return {
        ymd: `${y}${pad(m + 1)}${pad(dd)}`,
        dashed: `${y}-${pad(m + 1)}-${pad(dd)}`,
        iso: ((d.getUTCDay() + 6) % 7) + 1, // 1 = Monday .. 7 = Sunday
        // a Manila wall-clock time on that date, as the instant it is
        at: (h, min = 0) => new Date(Date.UTC(y, m, dd, h - 8, min)),
      };
    };
    const TOMORROW = day(1);
    const ORDER_ID = `sched_sch1_${TOMORROW.ymd}`;

    const address = (over = {}) => ({ line: '12 Rizal St', barangay: 'San Jose', city: 'Antipolo', landmark: 'Blue gate', ...over });
    const item = (over = {}) => ({ kind: 'refill', refId: 's1_t1', qty: 3, ...over });
    const refill = (over = {}) => ({ kind: 'refill', refId: 's1_t1', name: 'Round 5 gal Purified', qty: 3, unitPrice: 4000, ...over });
    const addon = (over = {}) => ({ kind: 'addon', refId: 'cap', name: 'Cap', qty: 1, unitPrice: 1500, ...over });

    // A schedule of 3 containers, delivery, 08:00-10:00, every day of the week, cash.
    const scheduleDoc = (over = {}) => ({
      buyerUid: 'b1', customerId: 'b1', customerName: 'Maria',
      items: [item()], waterTypeId: 't1', fulfilment: 'delivery', address: address(),
      slot: { start: '08:00', end: '10:00' }, daysOfWeek: [1, 2, 3, 4, 5, 6, 7], intervalWeeks: 1,
      startDate: '2020-01-01', paymentMethod: 'CASH', active: true, skipDate: null,
      createdAt: new Date(), updatedAt: new Date(), ...over,
    });

    // The order the job makes for TOMORROW from scheduleDoc(): delivery of 3 containers, 3 x 1000 fee.
    const schedOrder = (over = {}) => ({
      number: 'WR-0007', numberPending: false, channel: 'schedule', scheduleId: 'sch1',
      fulfilment: 'delivery', status: 'PENDING', paymentStatus: 'UNPAID', paymentMethod: 'CASH',
      isDemoPayment: false, lines: [refill()], subtotal: 12000, total: 15000,
      customerId: 'b1', customerName: 'Maria', buyerUid: 'b1',
      deliveryFee: 3000, fetchFee: 0, deposit: 0, borrowedGallons: 0,
      createdAt: new Date(), eventAt: serverTimestamp(), statusHistory: [{ status: 'PENDING', at: new Date() }], stockUsed: {},
      address: address(), slotStart: TOMORROW.at(8), slotEnd: TOMORROW.at(10), ...over,
    });
    const gcash = { paymentMethod: 'GCASH', paymentStatus: 'PROCESSING', isDemoPayment: true, paymentRef: 'GC-DEMO-4F7K2Q' };
    const bookedNote = (id = ORDER_ID, over = {}) => ({
      title: 'Your Tuesday delivery is booked', body: 'Order WR-0007 is booked for Tuesday, 08:00-10:00.',
      orderId: id, read: false, createdAt: new Date(), ...over,
    });

    // The transaction the app runs: read the counter, create the order, advance the counter, and the
    // buyer's "booked" note, in one commit.
    async function create(db, order, { id = ORDER_ID, next = 8, withNote = true, noteUid = 'b1' } = {}) {
      const b = writeBatch(db);
      b.set(ord(db, id), clean(order));
      b.update(counters(db), { nextOrderNumber: next, lastOrderId: id });
      if (withNote) b.set(note(db, noteUid, 'n1'), bookedNote(id));
      return b.commit();
    }

    beforeEach(async () => {
      await seedOwnerList();
      await seed(async (db) => {
        await setDoc(doc(db, 'station', 'settings'), settings());
        await setDoc(counters(db), { nextOrderNumber: 7 });
        await setDoc(doc(db, 'customers', 'b1'), customerDoc('b1', { creditEnabled: true, creditLimit: 50000, balance: 30000, createdAt: new Date() }));
        await setDoc(doc(db, 'customers', 'b2'), customerDoc('b2', { createdAt: new Date() }));
      });
    });

    describe('schedules/{id}', () => {
      it('a buyer creates their own schedule', async () => {
        await assertSucceeds(setDoc(sch(buyer('b1')), scheduleDoc()));
      });
      it('every payment method, both fulfilments, every other week, a skip date and add-on only items', async () => {
        for (const paymentMethod of ['CASH', 'UTANG', 'GCASH', 'MAYA']) {
          await assertSucceeds(setDoc(sch(buyer('b1'), `p${paymentMethod}`), scheduleDoc({ paymentMethod })));
        }
        await assertSucceeds(setDoc(sch(buyer('b1'), 'f'), scheduleDoc({ fulfilment: 'fetch_refill', intervalWeeks: 2 })));
        await assertSucceeds(setDoc(sch(buyer('b1'), 's'), scheduleDoc({ skipDate: '2026-12-07' })));
        await assertSucceeds(setDoc(sch(buyer('b1'), 'a'), clean(scheduleDoc({ items: [{ kind: 'addon', refId: 'cap', qty: 2 }], waterTypeId: undefined }))));
      });
      it('six item lines are fine, seven are refused', async () => {
        const six = Array.from({ length: 6 }, (_, i) => item({ refId: `s${i}_t1` }));
        await assertSucceeds(setDoc(sch(buyer('b1')), scheduleDoc({ items: six })));
        await assertFails(setDoc(sch(buyer('b1'), 'x'), scheduleDoc({ items: [...six, item({ refId: 's9_t1' })] })));
      });
      it('only for yourself: buyerUid and customerId must be your uid', async () => {
        await assertFails(setDoc(sch(buyer('b1')), scheduleDoc({ buyerUid: 'b2' })));
        await assertFails(setDoc(sch(buyer('b1')), scheduleDoc({ customerId: 'b2' })));
        await assertFails(setDoc(sch(buyer('b2')), scheduleDoc()));
        await assertFails(setDoc(sch(anon()), scheduleDoc()));
      });
      it('the owner cannot create, edit or delete a schedule', async () => {
        await assertFails(setDoc(sch(owner()), scheduleDoc()));
        await seed((db) => setDoc(sch(db), scheduleDoc()));
        await assertFails(updateDoc(sch(owner()), { active: false }));
        await assertFails(deleteDoc(sch(owner())));
      });
      it('shape: fulfilment, interval, days, payment, items, slot, dates and keys', async () => {
        const bad = [
          { fulfilment: 'pickup' }, { fulfilment: 'drone' },
          { intervalWeeks: 0 }, { intervalWeeks: 3 }, { intervalWeeks: '1' },
          { daysOfWeek: [] }, { daysOfWeek: [0] }, { daysOfWeek: [8] }, { daysOfWeek: ['MONDAY'] },
          { daysOfWeek: [1, 2, 3, 4, 5, 6, 7, 1] }, { daysOfWeek: 1 },
          { paymentMethod: 'BARTER' }, { paymentMethod: 'cash' },
          { items: [] }, { items: 'three' }, { items: [item({ qty: 0 })] }, { items: [item({ qty: 1.5 })] },
          { items: [item({ kind: 'drink' })] }, { items: [item({ refId: '' })] }, { items: [item({ extra: 1 })] },
          { slot: { start: '10:00', end: '08:00' } }, { slot: { start: '08:00', end: '08:00' } },
          { slot: { start: '8:00', end: '10:00' } }, { slot: { start: '08:00' } },
          { slot: { start: '08:00', end: '10:00', extra: 1 } },
          { startDate: '2026-1-1' }, { startDate: 20261201 }, { startDate: '2026-13-01' },
          { skipDate: 'tomorrow' }, { skipDate: 5 },
          { active: 'yes' }, { address: address({ line: '' }) }, { address: undefined },
          { customerName: 'x'.repeat(101) }, { isAdmin: true }, { createdAt: 'now' }, { updatedAt: undefined },
        ];
        for (const over of bad) {
          try {
            await assertFails(setDoc(sch(buyer('b1')), clean(scheduleDoc(over))));
          } catch (e) {
            throw new Error(`accepted a bad schedule: ${JSON.stringify(over)}`);
          }
        }
      });
      it('reading: the buyer reads their own, not another buyer\'s; the owner reads all; anonymous nothing', async () => {
        await seed(async (db) => {
          await setDoc(sch(db, 's1'), scheduleDoc());
          await setDoc(sch(db, 's2'), scheduleDoc({ buyerUid: 'b2', customerId: 'b2' }));
        });
        await assertSucceeds(getDoc(sch(buyer('b1'), 's1')));
        await assertFails(getDoc(sch(buyer('b1'), 's2')));
        await assertSucceeds(getDoc(sch(owner(), 's1')));
        await assertSucceeds(getDoc(sch(owner(), 's2')));
        await assertFails(getDoc(sch(anon(), 's1')));
      });
      it('listing: own schedules newest first, all active ones for the owner, no unfiltered buyer list', async () => {
        await seed(async (db) => {
          await setDoc(sch(db, 's1'), scheduleDoc());
          await setDoc(sch(db, 's2'), scheduleDoc({ active: false }));
          await setDoc(sch(db, 's3'), scheduleDoc({ buyerUid: 'b2', customerId: 'b2' }));
        });
        const mine = await assertSucceeds(getDocs(query(collection(buyer('b1'), 'schedules'),
          where('buyerUid', '==', 'b1'), orderBy('createdAt', 'desc'))));
        if (mine.size !== 2) throw new Error(`expected 2 own schedules, got ${mine.size}`);
        const active = await assertSucceeds(getDocs(query(collection(owner(), 'schedules'), where('active', '==', true))));
        if (active.size !== 2) throw new Error(`expected 2 active schedules, got ${active.size}`);
        await assertSucceeds(getDocs(collection(owner(), 'schedules')));
        await assertFails(getDocs(collection(buyer('b1'), 'schedules')));
        await assertFails(getDocs(query(collection(buyer('b1'), 'schedules'), where('buyerUid', '==', 'b2'))));
        await assertFails(getDocs(query(collection(buyer('b1'), 'schedules'), where('active', '==', true))));
      });
      describe('edits', () => {
        beforeEach(() => seed(async (db) => {
          await setDoc(sch(db, 'mine'), scheduleDoc());
          await setDoc(sch(db, 'theirs'), scheduleDoc({ buyerUid: 'b2', customerId: 'b2' }));
        }));
        it('the buyer pauses, resumes, skips and un-skips their own', async () => {
          await assertSucceeds(updateDoc(sch(buyer('b1'), 'mine'), { active: false, updatedAt: new Date() }));
          await assertSucceeds(updateDoc(sch(buyer('b1'), 'mine'), { active: true, updatedAt: new Date() }));
          await assertSucceeds(updateDoc(sch(buyer('b1'), 'mine'), { skipDate: '2026-12-07', updatedAt: new Date() }));
          await assertSucceeds(updateDoc(sch(buyer('b1'), 'mine'), { skipDate: null, updatedAt: new Date() }));
        });
        it('the buyer replaces their own with new items, days and window', async () => {
          await assertSucceeds(setDoc(sch(buyer('b1'), 'mine'), scheduleDoc({
            createdAt: (await getDoc(sch(buyer('b1'), 'mine'))).data().createdAt,
            items: [item({ qty: 5 }), { kind: 'addon', refId: 'cap', qty: 2 }], daysOfWeek: [1, 4],
            slot: { start: '13:00', end: '15:00' }, intervalWeeks: 2,
          })));
        });
        it("another buyer's schedule cannot be edited, paused or deleted", async () => {
          await assertFails(updateDoc(sch(buyer('b1'), 'theirs'), { active: false }));
          await assertFails(deleteDoc(sch(buyer('b1'), 'theirs')));
          await assertFails(updateDoc(sch(anon(), 'mine'), { active: false }));
        });
        it('an edit cannot hand the schedule to someone else or change createdAt', async () => {
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { buyerUid: 'b2' }));
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { customerId: 'b2' }));
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { createdAt: new Date(0) }));
        });
        it('an edit that breaks the shape is refused', async () => {
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { daysOfWeek: [] }));
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { intervalWeeks: 5 }));
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { paymentMethod: 'BARTER' }));
          await assertFails(updateDoc(sch(buyer('b1'), 'mine'), { extra: 1 }));
        });
        it('the buyer deletes their own', async () => {
          await assertSucceeds(deleteDoc(sch(buyer('b1'), 'mine')));
        });
      });
    });

    describe('scheduled orders: create', () => {
      beforeEach(() => seed((db) => setDoc(sch(db), scheduleDoc())));

      it('the buyer creates tomorrow\'s order with its counter bump and booked note', async () => {
        await assertSucceeds(create(buyer('b1'), schedOrder()));
      });
      it('the owner creates it too, for the buyer, with the buyer\'s booked note', async () => {
        await assertSucceeds(create(owner(), schedOrder()));
      });
      it('with no booked note at all (the note is optional)', async () => {
        await assertSucceeds(create(buyer('b1'), schedOrder(), { withNote: false }));
      });
      it('fetch & refill with an add-on line', async () => {
        await seed(async (db) => {
          await setDoc(sch(db, 'sch1'), scheduleDoc({ fulfilment: 'fetch_refill', items: [item(), { kind: 'addon', refId: 'cap', qty: 1 }] }));
        });
        await assertSucceeds(create(buyer('b1'), schedOrder({
          fulfilment: 'fetch_refill', fetchFee: 3000, deliveryFee: 0, lines: [refill(), addon()], subtotal: 13500, total: 16500,
        })));
      });
      it('six lines, cash', async () => {
        await seed((db) => setDoc(sch(db, 'sch1'), scheduleDoc({ items: Array.from({ length: 6 }, (_, i) => item({ refId: `s${i}_t1`, qty: 1 })) })));
        const lines = Array.from({ length: 6 }, (_, i) => refill({ refId: `s${i}_t1`, qty: 1 }));
        await assertSucceeds(create(buyer('b1'), schedOrder({
          lines, subtotal: 24000, deliveryFee: 6000, total: 30000,
        })));
      });
      it('the very first order of the station creates the counter at 2 with WR-0001', async () => {
        await seed((db) => deleteDoc(counters(db)));
        const db = buyer('b1');
        const b = writeBatch(db);
        b.set(ord(db, ORDER_ID), schedOrder({ number: 'WR-0001' }));
        b.set(counters(db), { nextOrderNumber: 2, lastOrderId: ORDER_ID });
        await assertSucceeds(b.commit());
      });
      it('a UTANG schedule makes a UTANG order within the limit', async () => {
        await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: 'UTANG' })));
        await assertSucceeds(create(buyer('b1'), schedOrder({ paymentMethod: 'UTANG' }), { withNote: false }));
      });
      it('a UTANG schedule whose order falls back to CASH is accepted', async () => {
        await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: 'UTANG' })));
        await assertSucceeds(create(buyer('b1'), schedOrder({ paymentMethod: 'CASH' }), { withNote: false }));
      });
      it('utang over what is left of the limit is refused (balance 300 + 150 + more > 500)', async () => {
        await seed(async (db) => {
          await setDoc(sch(db), scheduleDoc({ paymentMethod: 'UTANG' }));
          await setDoc(doc(db, 'customers', 'b1'), customerDoc('b1', { creditEnabled: true, creditLimit: 40000, balance: 30000, createdAt: new Date() }));
        });
        await assertFails(create(buyer('b1'), schedOrder({ paymentMethod: 'UTANG' }), { withNote: false }));
        await assertFails(create(owner(), schedOrder({ paymentMethod: 'UTANG' }), { withNote: false, noteUid: 'b1' }));
      });
      it('utang with credit switched off is refused', async () => {
        await seed(async (db) => {
          await setDoc(sch(db, 'sch1'), scheduleDoc({ paymentMethod: 'UTANG', buyerUid: 'b2', customerId: 'b2' }));
        });
        await assertFails(create(buyer('b2'), schedOrder({ paymentMethod: 'UTANG', buyerUid: 'b2', customerId: 'b2' }), { withNote: false }));
      });

      describe('demo e-wallet payment (D1)', () => {
        for (const [method, ref] of [['GCASH', 'GC-DEMO-4F7K2Q'], ['MAYA', 'MY-DEMO-4F7K2Q']]) {
          it(`${method} schedule: the order is held as PROCESSING with a demo reference`, async () => {
            await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: method })));
            await assertSucceeds(create(buyer('b1'), schedOrder({
              paymentMethod: method, paymentStatus: 'PROCESSING', isDemoPayment: true, paymentRef: ref,
            })));
          });
          it(`${method} created by the owner is held as PROCESSING too`, async () => {
            await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: method })));
            await assertSucceeds(create(owner(), schedOrder({
              paymentMethod: method, paymentStatus: 'PROCESSING', isDemoPayment: true, paymentRef: ref,
            })));
          });
        }
        it('PAID, UNPAID or REFUNDED at create is refused for a demo order', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: 'GCASH' })));
          for (const paymentStatus of ['PAID', 'UNPAID', 'REFUNDED']) {
            await assertFails(create(buyer('b1'), schedOrder({ ...gcash, paymentStatus })));
          }
        });
        it('a missing, wrong-prefix or malformed demo reference is refused', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: 'GCASH' })));
          await assertFails(create(buyer('b1'), schedOrder({ ...gcash, paymentRef: undefined })));
          await assertFails(create(buyer('b1'), schedOrder({ ...gcash, paymentRef: 'MY-DEMO-4F7K2Q' })));
          await assertFails(create(buyer('b1'), schedOrder({ ...gcash, paymentRef: 'real-ref' })));
          await assertFails(create(buyer('b1'), schedOrder({ ...gcash, isDemoPayment: false })));
        });
        it('a cash order cannot claim PROCESSING', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ paymentStatus: 'PROCESSING' })));
        });
        it('the order\'s method must be the schedule\'s (no switching to an e-wallet or from one)', async () => {
          await assertFails(create(buyer('b1'), schedOrder(gcash)));
          await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: 'GCASH' })));
          await assertFails(create(buyer('b1'), schedOrder({ paymentMethod: 'CASH' })));
          await assertFails(create(buyer('b1'), schedOrder({ paymentMethod: 'UTANG' })));
        });
        it('only a UTANG schedule may fall back to CASH, not the other way round', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({ paymentMethod: 'CASH' })));
          await assertFails(create(buyer('b1'), schedOrder({ paymentMethod: 'UTANG' }), { withNote: false }));
        });
      });

      describe('the schedule it comes from', () => {
        it('a paused schedule is refused', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({ active: false })));
          await assertFails(create(buyer('b1'), schedOrder()));
          await assertFails(create(owner(), schedOrder()));
        });
        it('a missing schedule is refused', async () => {
          await seed((db) => deleteDoc(sch(db)));
          await assertFails(create(buyer('b1'), schedOrder()));
          await assertFails(create(owner(), schedOrder()));
        });
        it("another buyer's schedule is refused, for each of the two buyers", async () => {
          await seed((db) => setDoc(sch(db, 'sch1'), scheduleDoc({ buyerUid: 'b2', customerId: 'b2' })));
          await assertFails(create(buyer('b1'), schedOrder()));
          await assertFails(create(buyer('b2'), schedOrder()));
        });
        it('a buyer cannot create an order for another buyer, even for that buyer\'s own schedule', async () => {
          await assertFails(create(buyer('b2'), schedOrder({ buyerUid: 'b1' }), { withNote: false }));
        });
        it('the owner cannot attach an order to a schedule of another buyer than the order\'s buyer', async () => {
          await assertFails(create(owner(), schedOrder({ buyerUid: 'b2', customerId: 'b2' }), { withNote: false }));
        });
        it('anonymous users cannot create one', async () => {
          await assertFails(create(anon(), schedOrder(), { withNote: false }));
        });
        it('scheduleId must name the schedule in the order id', async () => {
          await seed((db) => setDoc(sch(db, 'other'), scheduleDoc()));
          await assertFails(create(buyer('b1'), schedOrder({ scheduleId: 'other' })));
          await assertFails(create(buyer('b1'), schedOrder(), { id: `sched_other_${TOMORROW.ymd}` }));
          await assertFails(create(buyer('b1'), schedOrder({ scheduleId: undefined }), { withNote: false }));
        });
      });

      describe('items, fulfilment, address and window must match the schedule', () => {
        it('different quantity, refId or kind is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ lines: [refill({ qty: 4 })], subtotal: 16000, deliveryFee: 4000, total: 20000 })));
          await assertFails(create(buyer('b1'), schedOrder({ lines: [refill({ qty: 2 })], subtotal: 8000, deliveryFee: 2000, total: 10000 })));
          await assertFails(create(buyer('b1'), schedOrder({ lines: [refill({ refId: 's2_t1' })] })));
          await assertFails(create(buyer('b1'), schedOrder({ lines: [{ ...refill(), kind: 'addon' }], deliveryFee: 0, total: 12000 })));
        });
        it('an extra or a missing line is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ lines: [refill(), addon()], subtotal: 13500, total: 16500 })));
          await seed((db) => setDoc(sch(db), scheduleDoc({ items: [item(), { kind: 'addon', refId: 'cap', qty: 1 }] })));
          await assertFails(create(buyer('b1'), schedOrder()));
          await assertFails(create(buyer('b1'), schedOrder({ lines: [addon(), refill()], subtotal: 13500, total: 16500 })));
        });
        it('a different fulfilment is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ fulfilment: 'fetch_refill', fetchFee: 3000, deliveryFee: 0 })));
          await assertFails(create(buyer('b1'), schedOrder({ fulfilment: 'pickup', address: undefined, deliveryFee: 0, total: 12000 })));
        });
        it('a different address is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ address: address({ line: '99 Other St' }) })));
          await assertFails(create(buyer('b1'), schedOrder({ address: address({ landmark: '' }) })));
          await assertFails(create(buyer('b1'), schedOrder({ address: undefined })));
        });
        it('a different time window is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ slotStart: TOMORROW.at(10), slotEnd: TOMORROW.at(12) })));
          await assertFails(create(buyer('b1'), schedOrder({ slotEnd: TOMORROW.at(11) })));
          await assertFails(create(buyer('b1'), schedOrder({ slotStart: TOMORROW.at(8, 30) })));
          await assertFails(create(buyer('b1'), schedOrder({ slotStart: undefined, slotEnd: undefined })));
          await assertFails(create(buyer('b1'), schedOrder({ slotStart: '08:00', slotEnd: '10:00' })));
        });
        it('the window must be on the date in the id', async () => {
          const next = day(2);
          await assertFails(create(buyer('b1'), schedOrder({ slotStart: next.at(8), slotEnd: next.at(10) })));
          await assertFails(create(buyer('b1'), schedOrder({ slotEnd: day(2).at(10) })));
        });
      });

      describe('the date in the id: today or tomorrow, a day the schedule delivers', () => {
        const forDay = (d, over = {}) => ({
          order: schedOrder({ slotStart: d.at(8), slotEnd: d.at(10), ...over }), id: `sched_sch1_${d.ymd}`,
        });
        it('the day after tomorrow is too far', async () => {
          const { order, id } = forDay(day(2));
          await assertFails(create(buyer('b1'), order, { id }));
          await assertFails(create(owner(), order, { id }));
        });
        it('far in the future is too far', async () => {
          const { order, id } = forDay(day(30));
          await assertFails(create(buyer('b1'), order, { id }));
        });
        it('yesterday and earlier are refused (and a window that has started)', async () => {
          const { order, id } = forDay(day(-1));
          await assertFails(create(buyer('b1'), order, { id }));
          await assertFails(create(buyer('b1'), schedOrder({ slotStart: new Date(Date.now() - 3600 * 1000), slotEnd: day(1).at(10) })));
        });
        it('an id with a date that is not the window\'s date is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder(), { id: `sched_sch1_${day(0).ymd}` }));
          await assertFails(create(buyer('b1'), schedOrder(), { id: `sched_sch1_${day(2).ymd}` }));
          await assertFails(create(buyer('b1'), schedOrder(), { id: 'sched_sch1_tomorrow' }));
          await assertFails(create(buyer('b1'), schedOrder(), { id: 'order1' }));
        });
        it('a weekday the schedule does not deliver on is refused', async () => {
          const other = [1, 2, 3, 4, 5, 6, 7].filter((n) => n !== TOMORROW.iso);
          await seed((db) => setDoc(sch(db), scheduleDoc({ daysOfWeek: other })));
          await assertFails(create(buyer('b1'), schedOrder()));
          await seed((db) => setDoc(sch(db), scheduleDoc({ daysOfWeek: [TOMORROW.iso] })));
          await assertSucceeds(create(buyer('b1'), schedOrder()));
        });
        it('the skipped date is refused, another skip date is not', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({ skipDate: TOMORROW.dashed })));
          await assertFails(create(buyer('b1'), schedOrder()));
          await assertFails(create(owner(), schedOrder()));
          await seed((db) => setDoc(sch(db), scheduleDoc({ skipDate: day(5).dashed })));
          await assertSucceeds(create(buyer('b1'), schedOrder()));
        });
        it('before the schedule\'s start date is refused', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({ startDate: day(2).dashed })));
          await assertFails(create(buyer('b1'), schedOrder()));
          await seed((db) => setDoc(sch(db), scheduleDoc({ startDate: TOMORROW.dashed })));
          await assertSucceeds(create(buyer('b1'), schedOrder()));
        });
      });

      describe('duplicates', () => {
        it('a second create of the same id is refused, by the buyer and by the owner', async () => {
          await assertSucceeds(create(buyer('b1'), schedOrder()));
          await assertFails(create(buyer('b1'), schedOrder({ number: 'WR-0008' }), { next: 9, withNote: false }));
          await assertFails(create(owner(), schedOrder({ number: 'WR-0008' }), { next: 9, withNote: false }));
        });
        it('the same, when the first one was created by the other phone', async () => {
          await assertSucceeds(create(owner(), schedOrder()));
          await assertFails(create(buyer('b1'), schedOrder({ number: 'WR-0008' }), { next: 9, withNote: false }));
        });
        it('an id that already exists as a cancelled order cannot be created again', async () => {
          await seed((db) => setDoc(ord(db, ORDER_ID), clean(schedOrder({
            status: 'CANCELLED', cancelledAt: new Date(),
            statusHistory: [{ status: 'PENDING', at: new Date() }, { status: 'CANCELLED', at: new Date() }],
          }))));
          await assertFails(create(buyer('b1'), schedOrder({ number: 'WR-0008' }), { next: 9, withNote: false }));
        });
      });

      describe('numbers, money and shape', () => {
        it('the counter must move by exactly one, and name the order', async () => {
          const db = buyer('b1');
          const noBump = writeBatch(db);
          noBump.set(ord(db, ORDER_ID), schedOrder());
          await assertFails(noBump.commit());
          await assertFails(create(buyer('b1'), schedOrder(), { next: 9 }));
          await assertFails(create(buyer('b1'), schedOrder({ number: 'WR-0008' })));
          await assertFails(create(buyer('b1'), schedOrder({ number: 'OFF-4F7K2Q', numberPending: true })));
          const wrongLast = writeBatch(db);
          wrongLast.set(ord(db, ORDER_ID), schedOrder());
          wrongLast.update(counters(db), { nextOrderNumber: 8, lastOrderId: 'somethingElse' });
          await assertFails(wrongLast.commit());
        });
        it('fees, subtotal and total must add up', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ total: 12000 })));
          await assertFails(create(buyer('b1'), schedOrder({ deliveryFee: 1000, total: 13000 })));
          await assertFails(create(buyer('b1'), schedOrder({ subtotal: 100, total: 3100 })));
          await assertFails(create(buyer('b1'), schedOrder({ fetchFee: 3000, total: 18000 })));
        });
        it('no deposit and no borrowed gallons on a schedule', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ borrowedGallons: 1, deposit: 15000, total: 30000 })));
          await assertFails(create(owner(), schedOrder({ borrowedGallons: 1, deposit: 15000, total: 30000 })));
        });
        it('status, history, number flag, keys and a one-off channel are refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder({ status: 'ACCEPTED' })));
          await assertFails(create(buyer('b1'), schedOrder({ statusHistory: [] })));
          await assertFails(create(buyer('b1'), schedOrder({ numberPending: true })));
          await assertFails(create(buyer('b1'), schedOrder({ isAdmin: true })));
          await assertFails(create(buyer('b1'), schedOrder({ cancelledAt: new Date() })));
          await assertFails(create(buyer('b1'), schedOrder({ stockUsed: { water: 1000 } })));
          await assertFails(create(buyer('b1'), schedOrder({ channel: 'app' })));
        });
        it('worst case for the 1000-expression budget: 6 lines, utang, owner as the creator', async () => {
          await seed(async (db) => {
            await setDoc(sch(db), scheduleDoc({ paymentMethod: 'UTANG', items: Array.from({ length: 6 }, (_, i) => item({ refId: `s${i}_t1`, qty: 1 })) }));
            await setDoc(doc(db, 'customers', 'b1'), customerDoc('b1', { creditEnabled: true, creditLimit: 100000, balance: 0, createdAt: new Date() }));
          });
          const lines = Array.from({ length: 6 }, (_, i) => refill({ refId: `s${i}_t1`, qty: 1 }));
          await assertSucceeds(create(owner(), schedOrder({
            paymentMethod: 'UTANG', lines, subtotal: 24000, deliveryFee: 6000, total: 30000,
          })));
        });
        it('worst case for the owner with a demo e-wallet: 6 lines, PROCESSING, fetch & refill', async () => {
          await seed((db) => setDoc(sch(db), scheduleDoc({
            paymentMethod: 'MAYA', fulfilment: 'fetch_refill',
            items: Array.from({ length: 6 }, (_, i) => item({ refId: `s${i}_t1`, qty: 1 })),
          })));
          const lines = Array.from({ length: 6 }, (_, i) => refill({ refId: `s${i}_t1`, qty: 1 }));
          await assertSucceeds(create(owner(), schedOrder({
            fulfilment: 'fetch_refill', fetchFee: 6000, deliveryFee: 0, lines, subtotal: 24000, total: 30000,
            paymentMethod: 'MAYA', paymentStatus: 'PROCESSING', isDemoPayment: true, paymentRef: 'MY-DEMO-ABCD12',
          })));
        });
        it('worst case for a buyer: 6 lines, utang', async () => {
          await seed(async (db) => {
            await setDoc(sch(db), scheduleDoc({ paymentMethod: 'UTANG', items: Array.from({ length: 6 }, (_, i) => item({ refId: `s${i}_t1`, qty: 1 })) }));
            await setDoc(doc(db, 'customers', 'b1'), customerDoc('b1', { creditEnabled: true, creditLimit: 100000, balance: 0, createdAt: new Date() }));
          });
          const lines = Array.from({ length: 6 }, (_, i) => refill({ refId: `s${i}_t1`, qty: 1 }));
          await assertSucceeds(create(buyer('b1'), schedOrder({
            paymentMethod: 'UTANG', lines, subtotal: 24000, deliveryFee: 6000, total: 30000,
          })));
        });
        it('a buyer cannot move the counter for a scheduled order of someone else', async () => {
          const db = buyer('b2');
          const b = writeBatch(db);
          b.set(ord(db, ORDER_ID), schedOrder());
          b.update(counters(db), { nextOrderNumber: 8, lastOrderId: ORDER_ID });
          await assertFails(b.commit());
        });
      });

      describe('the booked note', () => {
        it('the buyer writes it in the commit that creates the order', async () => {
          await assertSucceeds(create(buyer('b1'), schedOrder()));
        });
        it('the owner writes it in the commit that creates the order', async () => {
          await assertSucceeds(create(owner(), schedOrder()));
        });
        it('a note for another buyer\'s order, or for no new order, is refused', async () => {
          await assertFails(create(buyer('b1'), schedOrder(), { noteUid: 'b2' }));
          await seed((db) => setDoc(ord(db, ORDER_ID), clean(schedOrder())));
          await assertFails(setDoc(note(buyer('b1'), 'b1', 'n9'), bookedNote(ORDER_ID)));
          await assertFails(setDoc(note(owner(), 'b1', 'n9'), bookedNote(ORDER_ID)));
        });
        it('a note on a one-off order id is refused (that is the owner-status-change path only)', async () => {
          await assertFails(setDoc(note(buyer('b1'), 'b1', 'n9'), bookedNote('o1')));
        });
        it('the note must be unread with a title, a time and a short body', async () => {
          const db = buyer('b1');
          for (const over of [{ read: true }, { title: '' }, { body: 'x'.repeat(501) }, { createdAt: 'now' }, { extra: 1 }]) {
            const b = writeBatch(db);
            b.set(ord(db, ORDER_ID), schedOrder());
            b.update(counters(db), { nextOrderNumber: 8, lastOrderId: ORDER_ID });
            b.set(note(db, 'b1', 'n1'), bookedNote(ORDER_ID, over));
            await assertFails(b.commit());
          }
        });
      });
    });

    describe('skipped notes (users/{uid}/notifications/skip_*)', () => {
      const skipId = `skip_sch1_${TOMORROW.ymd}`;
      const skipNote = (over = {}) => clean({
        title: 'Your Tuesday delivery was skipped', body: 'We did not book Tuesday: the station is closed that day.',
        read: false, createdAt: new Date(), ...over,
      });
      it('the buyer writes their own, with no order', async () => {
        await assertSucceeds(setDoc(note(buyer('b1'), 'b1', skipId), skipNote()));
      });
      it('the owner writes one for a buyer', async () => {
        await assertSucceeds(setDoc(note(owner(), 'b1', skipId), skipNote()));
      });
      it('orderId may be an explicit null', async () => {
        await assertSucceeds(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ orderId: null })));
      });
      it('a buyer cannot write a note into another buyer\'s inbox', async () => {
        await assertFails(setDoc(note(buyer('b2'), 'b1', skipId), skipNote()));
        await assertFails(setDoc(note(anon(), 'b1', skipId), skipNote()));
      });
      it('only ids that start with skip_ are allowed without an order change', async () => {
        await assertFails(setDoc(note(buyer('b1'), 'b1', 'n1'), skipNote()));
        await assertFails(setDoc(note(buyer('b1'), 'b1', 'skip'), skipNote()));
        await assertFails(setDoc(note(owner(), 'b1', 'n1'), skipNote()));
      });
      it('a note that names an order, is read, is too long or has extra keys is refused', async () => {
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ orderId: 'o1' })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ read: true })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ title: '' })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ title: 'x'.repeat(201) })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ body: 'x'.repeat(201) })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ body: 5 })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ createdAt: 'now' })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ extra: 1 })));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ title: undefined })));
      });
      it('a skip note can be created once and then only marked read (a second create is an update)', async () => {
        await assertSucceeds(setDoc(note(buyer('b1'), 'b1', skipId), skipNote()));
        await assertFails(setDoc(note(buyer('b1'), 'b1', skipId), skipNote({ title: 'Changed' })));
        await assertSucceeds(updateDoc(note(buyer('b1'), 'b1', skipId), { read: true }));
        await assertFails(deleteDoc(note(buyer('b1'), 'b1', skipId)));
      });
    });

    describe('held demo payments: cancel, decline and complete', () => {
      const T = (n) => new Date(1760000000000 + n * 60000);
      const held = (over = {}) => clean(schedOrder({
        ...gcash, createdAt: T(0), statusHistory: [{ status: 'PENDING', at: T(0) }], ...over,
      }));
      const oneOff = (over = {}) => held({
        channel: 'app', scheduleId: undefined, ...over,
      });
      const cancelPatch = (over = {}) => ({
        status: 'CANCELLED', cancelledAt: new Date(), eventAt: serverTimestamp(),
        statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'CANCELLED', at: new Date() }], ...over,
      });
      const declinePatch = (over = {}) => ({
        status: 'DECLINED', declineReason: 'OUT_OF_STOCK', eventAt: serverTimestamp(),
        statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'DECLINED', at: new Date() }], ...over,
      });
      const kinds = [['one-off app order', oneOff], ['scheduled order', held]];

      for (const [label, make] of kinds) {
        describe(label, () => {
          beforeEach(() => seed(async (db) => {
            await setDoc(ord(db, 'h1'), make());
            await setDoc(ord(db, 'c1'), make({ paymentMethod: 'CASH', paymentStatus: 'UNPAID', isDemoPayment: false, paymentRef: undefined }));
            await setDoc(ord(db, 'l1'), make({ paymentStatus: 'PAID' })); // an older order, PAID when placed
          }));

          it('the buyer cancels it and the held payment flips PROCESSING -> REFUNDED', async () => {
            await assertSucceeds(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch({ paymentStatus: 'REFUNDED' })));
          });
          it('cancelling a held order without refunding it is refused', async () => {
            await assertFails(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch()));
            await assertFails(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch({ paymentStatus: 'PROCESSING' })));
          });
          it('any other payment change on a cancel is refused', async () => {
            for (const paymentStatus of ['PAID', 'UNPAID', 'ON_CREDIT']) {
              await assertFails(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch({ paymentStatus })));
            }
            await assertFails(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch({ paymentStatus: 'REFUNDED', paymentMethod: 'CASH' })));
            await assertFails(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch({ paymentStatus: 'REFUNDED', paymentRef: 'GC-DEMO-ZZZZ' })));
            await assertFails(updateDoc(ord(buyer('b1'), 'h1'), cancelPatch({ paymentStatus: 'REFUNDED', total: 1 })));
          });
          it('a cash order cannot be flipped to REFUNDED, and stays as it is on cancel', async () => {
            await assertFails(updateDoc(ord(buyer('b1'), 'c1'), cancelPatch({ paymentStatus: 'REFUNDED' })));
            await assertSucceeds(updateDoc(ord(buyer('b1'), 'c1'), cancelPatch()));
          });
          it('an older PAID demo order is cancelled as before, staying PAID', async () => {
            await assertSucceeds(updateDoc(ord(buyer('b1'), 'l1'), cancelPatch()));
            await seed((db) => setDoc(ord(db, 'l2'), make({ paymentStatus: 'PAID' })));
            await assertFails(updateDoc(ord(buyer('b1'), 'l2'), cancelPatch({ paymentStatus: 'REFUNDED' })));
          });
          it('another buyer cannot cancel it', async () => {
            await assertFails(updateDoc(ord(buyer('b2'), 'h1'), cancelPatch({ paymentStatus: 'REFUNDED' })));
          });
          it('the owner declines it and the held payment flips PROCESSING -> REFUNDED', async () => {
            await assertSucceeds(updateDoc(ord(owner(), 'h1'), declinePatch({ paymentStatus: 'REFUNDED' })));
          });
          it('declining a held order without refunding it, or with another payment, is refused', async () => {
            await assertFails(updateDoc(ord(owner(), 'h1'), declinePatch()));
            for (const paymentStatus of ['PAID', 'UNPAID', 'PROCESSING']) {
              await assertFails(updateDoc(ord(owner(), 'h1'), declinePatch({ paymentStatus })));
            }
            await assertFails(updateDoc(ord(owner(), 'c1'), declinePatch({ paymentStatus: 'REFUNDED' })));
            await assertSucceeds(updateDoc(ord(owner(), 'c1'), declinePatch()));
            await assertSucceeds(updateDoc(ord(owner(), 'l1'), declinePatch()));
          });
          it('a buyer cannot decline, and the owner\'s cancel is not a thing', async () => {
            await assertFails(updateDoc(ord(buyer('b1'), 'h1'), declinePatch({ paymentStatus: 'REFUNDED' })));
            await assertFails(updateDoc(ord(owner(), 'h1'), cancelPatch({ paymentStatus: 'REFUNDED' })));
          });
          it('the owner cannot refund a held payment on a step that is not a decline', async () => {
            await assertFails(updateDoc(ord(owner(), 'h1'), {
              status: 'ACCEPTED', paymentStatus: 'REFUNDED',
              statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'ACCEPTED', at: new Date() }],
            }));
          });
        });
      }

      describe('completion', () => {
        const out = (id, over = {}) => seed((db) => setDoc(ord(db, id), held({
          status: 'OUT_FOR_DELIVERY',
          statusHistory: ['PENDING', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY'].map((status, i) => ({ status, at: T(i) })),
          ...over,
        })));
        const doneAt = ['PENDING', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY'].map((status, i) => ({ status, at: T(i) }));
        const complete = (over = {}) => ({
          status: 'COMPLETED', eventAt: serverTimestamp(), statusHistory: [...doneAt, { status: 'COMPLETED', at: new Date() }],
          paymentStatus: 'PAID', stockUsed: {}, ...over,
        });
        beforeEach(() => seed((db) => setDoc(doc(db, 'inventory', 'water'), { name: 'Water', unit: 'liters', onHandMilli: 500000 })));

        it('the owner completes a held scheduled order: PROCESSING -> PAID', async () => {
          await out('s1');
          await assertSucceeds(updateDoc(ord(owner(), 's1'), complete()));
        });
        it('the owner completes a held one-off order: PROCESSING -> PAID', async () => {
          await out('s1', { channel: 'app', scheduleId: undefined });
          await assertSucceeds(updateDoc(ord(owner(), 's1'), complete()));
        });
        it('Maya too', async () => {
          await out('s1', { paymentMethod: 'MAYA', paymentRef: 'MY-DEMO-ABCD' });
          await assertSucceeds(updateDoc(ord(owner(), 's1'), complete()));
        });
        it('an older PAID demo order stays PAID on completion', async () => {
          await out('s1', { paymentStatus: 'PAID' });
          await assertSucceeds(updateDoc(ord(owner(), 's1'), complete()));
        });
        it('completing with the payment left PROCESSING, UNPAID, REFUNDED or ON_CREDIT is refused', async () => {
          await out('s1');
          for (const paymentStatus of ['PROCESSING', 'UNPAID', 'REFUNDED', 'ON_CREDIT']) {
            await assertFails(updateDoc(ord(owner(), 's1'), complete({ paymentStatus })));
          }
        });
        it('completing cannot change the method or the reference of a demo order', async () => {
          await out('s1');
          await assertFails(updateDoc(ord(owner(), 's1'), complete({ paymentMethod: 'CASH' })));
          await assertFails(updateDoc(ord(owner(), 's1'), complete({ paymentMethod: 'MAYA' })));
          await assertFails(updateDoc(ord(owner(), 's1'), complete({ paymentRef: 'GC-DEMO-ZZZZ' })));
          await assertFails(updateDoc(ord(owner(), 's1'), complete({ total: 1 })));
        });
        it('a buyer cannot complete it', async () => {
          await out('s1');
          await assertFails(updateDoc(ord(buyer('b1'), 's1'), complete()));
        });
        it('the owner moves a scheduled order along the same steps as an app order', async () => {
          await seed((db) => setDoc(ord(db, 's2'), held()));
          await assertSucceeds(updateDoc(ord(owner(), 's2'), {
            status: 'ACCEPTED', eventAt: serverTimestamp(), statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'ACCEPTED', at: new Date() }],
          }));
        });
        it('the owner voids a completed scheduled order', async () => {
          await seed((db) => setDoc(ord(db, 's3'), held({
            status: 'COMPLETED', paymentStatus: 'PAID',
            statusHistory: [...doneAt, { status: 'COMPLETED', at: T(5) }],
          })));
          await assertSucceeds(updateDoc(ord(owner(), 's3'), {
            status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: new Date(), eventAt: serverTimestamp(),
            statusHistory: [...doneAt, { status: 'COMPLETED', at: T(5) }, { status: 'VOIDED', at: new Date() }],
          }));
        });
      });
    });
  });

  describe('customers and credit (Stage 7)', () => {
    const cust = (db, id) => doc(db, 'customers', id);
    const MOVED = 'Moved from walk-in record';
    const walkIn = (over = {}) => ({
      name: 'Maria Dela Cruz', mobile: '+639171234567', address: '5 Mabini St', landmark: 'Blue gate',
      creditEnabled: true, creditLimit: 50000, balance: 30000, gallonsHeld: 2, depositHeld: 30000,
      totalSpent: 0, orderCount: 0, createdAt: new Date(), ...over,
    });
    const appBuyer = (uid, over = {}) => ({
      uid, name: 'Maria Dela Cruz', mobile: '+639171234567', address: '', landmark: '',
      creditEnabled: true, creditLimit: 50000, balance: 0, gallonsHeld: 0, depositHeld: 0,
      totalSpent: 0, orderCount: 0, createdAt: new Date(), ...over,
    });
    const newWalkIn = (over = {}) => ({
      name: 'Kuya Ben', mobile: '+639181112222', address: '', landmark: '', creditEnabled: true,
      creditLimit: 50000, balance: 0, gallonsHeld: 0, depositHeld: 0, totalSpent: 0, orderCount: 0,
      createdAt: serverTimestamp(), ...over,
    });

    beforeEach(async () => {
      await seedOwnerList();
      await seed(async (db) => {
        await setDoc(cust(db, 'w1'), walkIn());
        await setDoc(cust(db, 'w0'), walkIn({ name: 'Paid Up', balance: 0, gallonsHeld: 0, depositHeld: 0 }));
        await setDoc(cust(db, 'b1'), appBuyer('b1'));
        await setDoc(cust(db, 'b2'), appBuyer('b2', { name: 'Other Buyer' }));
      });
    });

    describe('walk-in customers', () => {
      it('the owner creates a walk-in with everything at zero', async () => {
        await assertSucceeds(setDoc(cust(owner(), 'n1'), newWalkIn()));
        // The mobile is optional.
        await assertSucceeds(setDoc(cust(owner(), 'n2'),
          Object.fromEntries(Object.entries(newWalkIn()).filter(([k]) => k !== 'mobile'))));
      });
      it('the name is 1 to 60 characters', async () => {
        await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ name: '' })));
        await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ name: 'x'.repeat(61) })));
        await assertSucceeds(setDoc(cust(owner(), 'n1'), newWalkIn({ name: 'x'.repeat(60) })));
      });
      it('a bad mobile is refused (+639 and nine digits only)', async () => {
        for (const bad of ['09171234567', '+63917123456', '+6391712345678', '+639abcdefghi', '', 9171234567]) {
          await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ mobile: bad })));
        }
      });
      it('balance, gallons, deposit, totals must start at zero', async () => {
        for (const f of ['balance', 'gallonsHeld', 'depositHeld', 'totalSpent', 'orderCount']) {
          await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ [f]: 100 })));
        }
      });
      it('a new record cannot start linked, closed, or pointing at a ledger entry', async () => {
        await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ linkedInto: 'b1' })));
        await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ utangClosedAt: new Date() })));
        await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ lastLedgerId: 'x' })));
        await assertFails(setDoc(cust(owner(), 'n1'), newWalkIn({ owingSince: new Date() })));
      });
      it('a buyer cannot create a walk-in record', async () => {
        await assertFails(setDoc(cust(buyer('b9'), 'n1'), newWalkIn()));
      });
      it('a buyer cannot create their own record with a bad mobile', async () => {
        await assertFails(setDoc(cust(buyer('b9'), 'b9'), {
          uid: 'b9', name: 'Juan', mobile: '09171234567', address: '', landmark: '', creditEnabled: false,
          creditLimit: 50000, balance: 0, gallonsHeld: 0, totalSpent: 0, orderCount: 0, createdAt: serverTimestamp(),
        }));
      });
    });

    describe('details', () => {
      it('the owner edits name, mobile, address, landmark and the credit settings', async () => {
        await assertSucceeds(updateDoc(cust(owner(), 'w1'), {
          name: 'Maria D. Cruz', mobile: '+639181112222', address: '9 Rizal Ave', landmark: 'Red roof',
          creditEnabled: false, creditLimit: 80000,
        }));
        await assertSucceeds(updateDoc(cust(owner(), 'w1'), { mobile: deleteField() }));
      });
      it('a bad mobile is refused on update', async () => {
        for (const bad of ['09171234567', '+63917', '+639abcdefghi']) {
          await assertFails(updateDoc(cust(owner(), 'w1'), { mobile: bad }));
        }
        await assertFails(updateDoc(cust(buyer('b1'), 'b1'), { mobile: '09171234567' }));
        await assertSucceeds(updateDoc(cust(buyer('b1'), 'b1'), { mobile: '+639181112222' }));
      });
      it('an older record with an odd mobile or long name still saves other changes', async () => {
        await seed((db) => setDoc(cust(db, 'old'), walkIn({
          name: 'N'.repeat(80), mobile: '0917 123 4567', balance: 0, gallonsHeld: 0, depositHeld: 0,
        })));
        await assertSucceeds(updateDoc(cust(owner(), 'old'), { address: '1 New Rd' }));
        await assertSucceeds(updateDoc(cust(buyer('b1'), 'b1'), { name: 'Maria' }));
        await seed((db) => setDoc(cust(db, 'b3'), appBuyer('b3', { mobile: '0917 123 4567' })));
        await assertSucceeds(updateDoc(cust(buyer('b3'), 'b3'), { address: '2 Old Rd' }));
      });
      it('the uid never changes and unknown fields are refused', async () => {
        await assertFails(updateDoc(cust(owner(), 'b1'), { uid: 'b2' }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { uid: 'w1' }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { vip: true }));
      });
      it('a buyer cannot touch credit, balance, gallons, deposit, closing or linking', async () => {
        for (const patch of [
          { creditEnabled: false }, { creditLimit: 1 }, { balance: 100 }, { gallonsHeld: 3 },
          { depositHeld: 15000 }, { utangClosedAt: new Date() }, { linkedInto: 'b2' }, { lastLedgerId: 'x' },
          { owingSince: new Date() },
        ]) {
          await assertFails(updateDoc(cust(buyer('b1'), 'b1'), patch));
        }
      });
    });

    describe('balance and the ledger', () => {
      it('a payment of 100 on a balance of 300 leaves 200, with its ledger entry', async () => {
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: -10000 }).commit());
        const snap = await assertSucceeds(getDoc(cust(owner(), 'w1')));
        assert.strictEqual(snap.data().balance, 20000);
        assert.ok(snap.data().lastLedgerId);
        const entry = await assertSucceeds(getDoc(doc(owner(), 'creditLedger', snap.data().lastLedgerId)));
        assert.strictEqual(entry.data().amount, -10000);
      });
      it('a payment can be exactly the whole balance', async () => {
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: -30000 }).commit());
      });
      it('a payment larger than the balance is refused', async () => {
        await assertFails(moveBatch(owner(), 'w1', { amount: -30001 }).commit());
      });
      it('a balance change without a ledger entry is refused', async () => {
        await assertFails(updateDoc(cust(owner(), 'w1'), { balance: 20000 }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { balance: increment(-100) }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { balance: 0, lastLedgerId: 'made-up' }));
      });
      it('a ledger amount that differs from the balance change is refused', async () => {
        const db = owner();
        const b = writeBatch(db);
        const led = doc(collection(db, 'creditLedger'));
        b.set(led, { customerId: 'w1', type: 'payment', paymentMethod: 'cash', amount: -10000, at: new Date() });
        b.update(cust(db, 'w1'), { balance: increment(-9000), lastLedgerId: led.id });
        await assertFails(b.commit());
      });
      it('a ledger entry for another customer, or an old one used again, is refused', async () => {
        const db = owner();
        const other = writeBatch(db);
        const led = doc(collection(db, 'creditLedger'));
        other.set(led, { customerId: 'b1', type: 'payment', paymentMethod: 'cash', amount: -10000, at: new Date() });
        other.update(cust(db, 'w1'), { balance: increment(-10000), lastLedgerId: led.id });
        await assertFails(other.commit());
        await seed((s) => setDoc(doc(s, 'creditLedger', 'old1'), {
          customerId: 'w1', type: 'payment', paymentMethod: 'cash', amount: -10000, at: new Date(),
        }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { balance: increment(-10000), lastLedgerId: 'old1' }));
      });
      it('a ledger entry with no matching balance change is refused', async () => {
        const db = owner();
        const orphan = writeBatch(db);
        orphan.set(doc(collection(db, 'creditLedger')), {
          customerId: 'w1', type: 'payment', paymentMethod: 'cash', amount: -10000, at: new Date(),
        });
        await assertFails(orphan.commit());
        const unnamed = writeBatch(db);
        unnamed.set(doc(collection(db, 'creditLedger')), {
          customerId: 'w1', type: 'payment', paymentMethod: 'cash', amount: -10000, at: new Date(),
        });
        unnamed.update(cust(db, 'w1'), { balance: increment(-10000) });
        await assertFails(unnamed.commit());
      });
      it('payment methods: cash, gcash and maya, with a demo reference only for the e-wallets', async () => {
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: -1000, credit: { paymentMethod: 'cash' } }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', {
          amount: -1000, credit: { paymentMethod: 'gcash', paymentRef: 'GC-DEMO-4F7K2Q' },
        }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', {
          amount: -1000, credit: { paymentMethod: 'maya', paymentRef: 'MY-DEMO-4F7K2Q' },
        }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: -1000, credit: { paymentMethod: undefined } }).commit());
        await assertFails(moveBatch(owner(), 'w1', { amount: -1000, credit: { paymentMethod: 'utang' } }).commit());
        await assertFails(moveBatch(owner(), 'w1', { amount: -1000, credit: { paymentMethod: 'cheque' } }).commit());
        await assertFails(moveBatch(owner(), 'w1', { amount: -1000, credit: { paymentRef: 'GC-DEMO-4F7K2Q' } }).commit());
      });
      it('an adjust needs a reason and a note (other needs a real note)', async () => {
        for (const reason of ['correction', 'forgiven', 'returned_item', 'other']) {
          await assertSucceeds(moveBatch(owner(), 'w1', {
            amount: -100, type: 'adjust', credit: { adjustReason: reason, note: 'Because' },
          }).commit());
        }
        await assertFails(moveBatch(owner(), 'w1', {
          amount: -100, type: 'adjust', credit: { adjustReason: undefined, note: 'No reason' },
        }).commit());
        await assertFails(moveBatch(owner(), 'w1', {
          amount: -100, type: 'adjust', credit: { adjustReason: 'other', note: '' },
        }).commit());
        await assertFails(moveBatch(owner(), 'w1', {
          amount: -100, type: 'adjust', credit: { adjustReason: 'other', note: undefined },
        }).commit());
        await assertFails(moveBatch(owner(), 'w1', {
          amount: -100, type: 'adjust', credit: { adjustReason: 'correction', note: undefined },
        }).commit());
        await assertFails(moveBatch(owner(), 'w1', {
          amount: -100, type: 'adjust', credit: { adjustReason: 'because I said so' },
        }).commit());
      });
      it('an adjust may go up, but not below zero (a void that reverses a sale may)', async () => {
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: 500, type: 'adjust' }).commit());
        await assertFails(moveBatch(owner(), 'w1', { amount: -30501, type: 'adjust' }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', {
          amount: -30501, type: 'adjust', credit: { adjustReason: undefined, orderId: 'o1', note: 'Void WR-0001' },
        }).commit());
      });
      it('charges keep the limit: over the limit or with credit off is refused (criterion 7)', async () => {
        await assertFails(moveBatch(owner(), 'w1', { amount: 20001 }).commit());
        await assertFails(moveBatch(owner(), 'w0', { amount: 50001 }).commit());
        await seed((db) => setDoc(cust(db, 'off'), walkIn({ creditEnabled: false, balance: 0, gallonsHeld: 0, depositHeld: 0 })));
        await assertFails(moveBatch(owner(), 'off', { amount: 100 }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: 20000 }).commit());
      });
      it('an entry shape is validated: types, signs, extra keys', async () => {
        for (const credit of [
          { type: 'payment', amount: 100 }, { type: 'refund' }, { extra: 1 }, { orderId: '' },
          { note: 'x'.repeat(201) }, { at: 'now' },
        ]) {
          await assertFails(moveBatch(owner(), 'w1', { amount: -100, credit }).commit());
        }
        await assertFails(moveBatch(owner(), 'w1', { amount: 100, credit: { paymentMethod: 'cash' } }).commit());
        await assertFails(moveBatch(owner(), 'w1', { amount: 100, credit: { adjustReason: 'correction' } }).commit());
      });
      it('a buyer cannot write ledger entries or move a balance', async () => {
        await assertFails(addDoc(collection(buyer('b1'), 'creditLedger'), {
          customerId: 'b1', type: 'payment', paymentMethod: 'cash', amount: -100, at: new Date(),
        }));
        await assertFails(moveBatch(buyer('b1'), 'b1', { amount: 100 }).commit());
        await assertFails(moveBatch(buyer('b1'), 'b1', { gallons: 1, deposit: 15000 }).commit());
      });
    });

    describe('closing an utang', () => {
      it('closing with a balance above zero is refused', async () => {
        await assertFails(updateDoc(cust(owner(), 'w1'), { utangClosedAt: serverTimestamp() }));
      });
      it('closing at zero is allowed; a charge then reopens it only by clearing the field', async () => {
        await assertSucceeds(updateDoc(cust(owner(), 'w0'), { utangClosedAt: serverTimestamp() }));
        await assertFails(moveBatch(owner(), 'w0', { amount: 1000 }).commit());
        await assertSucceeds(moveBatch(owner(), 'w0', {
          amount: 1000, patch: { utangClosedAt: deleteField(), owingSince: serverTimestamp() },
        }).commit());
      });
      it('closing in the same commit needs the balance to end at zero', async () => {
        await assertFails(moveBatch(owner(), 'w1', { amount: -100, patch: { utangClosedAt: serverTimestamp() } }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', { amount: -30000, patch: { utangClosedAt: serverTimestamp() } }).commit());
      });
    });

    describe('gallons and deposit', () => {
      it('lending adds the gallons and the deposit', async () => {
        await assertSucceeds(moveBatch(owner(), 'w0', { gallons: 2, deposit: 30000 }).commit());
        const data = (await assertSucceeds(getDoc(cust(owner(), 'w0')))).data();
        assert.strictEqual(data.gallonsHeld, 2);
        assert.strictEqual(data.depositHeld, 30000);
      });
      it('returning takes back gallons and deposit, a part at a time', async () => {
        await assertSucceeds(moveBatch(owner(), 'w1', { gallons: -1, deposit: -15000 }).commit());
        await assertSucceeds(moveBatch(owner(), 'w1', { gallons: -1, deposit: -15000 }).commit());
      });
      it('returning more gallons than held is refused', async () => {
        await assertFails(moveBatch(owner(), 'w1', { gallons: -3, deposit: -30000 }).commit());
        await assertFails(moveBatch(owner(), 'w1', { gallons: -2, deposit: -30001 }).commit());
      });
      it('a gallons or deposit change without a container entry is refused', async () => {
        await assertFails(updateDoc(cust(owner(), 'w1'), { gallonsHeld: 3 }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { depositHeld: 0 }));
        await assertFails(updateDoc(cust(owner(), 'w1'), { gallonsHeld: 1, lastContainerId: 'made-up' }));
      });
      it('the change must equal the entry (quantity and deposit)', async () => {
        const db = owner();
        const badQty = writeBatch(db);
        const a = doc(collection(db, 'containerLedger'));
        badQty.set(a, { customerId: 'w1', type: 'return', qty: 1, deposit: 15000, at: new Date() });
        badQty.update(cust(db, 'w1'), { gallonsHeld: increment(-2), depositHeld: increment(-15000), lastContainerId: a.id });
        await assertFails(badQty.commit());
        const badDeposit = writeBatch(db);
        const c = doc(collection(db, 'containerLedger'));
        badDeposit.set(c, { customerId: 'w1', type: 'return', qty: 1, deposit: 15000, at: new Date() });
        badDeposit.update(cust(db, 'w1'), { gallonsHeld: increment(-1), depositHeld: increment(-1), lastContainerId: c.id });
        await assertFails(badDeposit.commit());
        const wrongWay = writeBatch(db);
        const d = doc(collection(db, 'containerLedger'));
        wrongWay.set(d, { customerId: 'w1', type: 'lend', qty: 1, deposit: 15000, at: new Date() });
        wrongWay.update(cust(db, 'w1'), { gallonsHeld: increment(-1), depositHeld: increment(-15000), lastContainerId: d.id });
        await assertFails(wrongWay.commit());
      });
      it('a container entry with no gallons change is refused', async () => {
        const db = owner();
        const b = writeBatch(db);
        b.set(doc(collection(db, 'containerLedger')), { customerId: 'w1', type: 'lend', qty: 1, deposit: 15000, at: new Date() });
        await assertFails(b.commit());
      });
      it('a return refunded off the utang writes both entries in one commit', async () => {
        await assertSucceeds(moveBatch(owner(), 'w1', {
          amount: -15000, credit: { paymentMethod: undefined, note: 'Gallon deposit refunded' },
          gallons: -1, deposit: -15000,
        }).commit());
        const data = (await assertSucceeds(getDoc(cust(owner(), 'w1')))).data();
        assert.strictEqual(data.balance, 15000);
        assert.strictEqual(data.gallonsHeld, 1);
        assert.strictEqual(data.depositHeld, 15000);
      });
    });

    describe('counter sale that lends gallons', () => {
      const line = { kind: 'refill', refId: 's1_t1', name: 'Round 18.9 L', qty: 1, unitPrice: 2500 };
      const saleDoc = (over = {}) => Object.fromEntries(Object.entries({
        number: 'WR-0001', numberPending: false, channel: 'walk_in', fulfilment: 'pickup',
        status: 'COMPLETED', paymentStatus: 'ON_CREDIT', paymentMethod: 'UTANG', isDemoPayment: false,
        lines: [line], subtotal: 2500, total: 17500, deposit: 15000, borrowedGallons: 1,
        customerId: 'w1', customerName: 'Maria Dela Cruz', createdAt: serverTimestamp(), eventAt: serverTimestamp(),
        statusHistory: [{ status: 'COMPLETED', at: new Date() }], stockUsed: { water: 18900 }, ...over,
      }).filter(([, v]) => v !== undefined));
      const lendSale = (db, { order = {}, entry = {}, patch = {} } = {}) => {
        const b = writeBatch(db);
        b.set(doc(db, 'orders', 'o1'), saleDoc(order));
        const cl = doc(collection(db, 'containerLedger'));
        b.set(cl, { customerId: 'w1', type: 'lend', qty: 1, deposit: 15000, orderId: 'o1', at: new Date(), ...entry });
        const led = doc(collection(db, 'creditLedger'));
        b.set(led, { customerId: 'w1', type: 'charge', amount: 17500, orderId: 'o1', at: new Date() });
        b.update(cust(db, 'w1'), {
          balance: increment(17500), lastLedgerId: led.id, gallonsHeld: increment(1),
          depositHeld: increment(15000), lastContainerId: cl.id, totalSpent: increment(17500),
          orderCount: increment(1), ...patch,
        });
        return b;
      };
      beforeEach(() => seed((db) => setDoc(cust(db, 'w1'), walkIn({ balance: 0 }))));

      it('an utang sale with a borrowed gallon saves the order, both entries and the totals', async () => {
        await assertSucceeds(lendSale(owner()).commit());
        const data = (await assertSucceeds(getDoc(cust(owner(), 'w1')))).data();
        assert.strictEqual(data.balance, 17500);
        assert.strictEqual(data.gallonsHeld, 3);
        assert.strictEqual(data.depositHeld, 45000);
      });
      it('the order total must include the deposit', async () => {
        await assertFails(lendSale(owner(), { order: { total: 2500 } }).commit());
      });
      it('the order must name its own lend entry with the same gallons and deposit', async () => {
        await assertFails(lendSale(owner(), { entry: { orderId: 'o2' } }).commit());
        await assertFails(lendSale(owner(), { order: { borrowedGallons: 2 } }).commit());
        await assertFails(lendSale(owner(), { order: { deposit: 14000, total: 16500 } }).commit());
        await assertFails(lendSale(owner(), { entry: { type: 'return' } }).commit());
      });
      it('borrowed gallons and the deposit go together and need a customer', async () => {
        await assertFails(lendSale(owner(), { order: { deposit: undefined, total: 2500 } }).commit());
        await assertFails(lendSale(owner(), { order: { borrowedGallons: 0 } }).commit());
        const db = owner();
        await assertFails(setDoc(doc(db, 'orders', 'o9'), saleDoc({
          paymentStatus: 'PAID', paymentMethod: 'CASH', customerId: undefined, customerName: undefined,
        })));
      });
    });

    describe('linking a walk-in into an app buyer', () => {
      const linkBatch = (db, { walkInPatch = {}, buyerAmount = 30000, buyerNote = MOVED } = {}) => {
        const b = writeBatch(db);
        const wl = doc(collection(db, 'creditLedger'));
        b.set(wl, { customerId: 'w1', type: 'adjust', amount: -30000, note: MOVED, at: new Date() });
        const wc = doc(collection(db, 'containerLedger'));
        b.set(wc, { customerId: 'w1', type: 'return', qty: 2, deposit: 30000, at: new Date() });
        b.update(cust(db, 'w1'), {
          balance: increment(-30000), lastLedgerId: wl.id, gallonsHeld: increment(-2),
          depositHeld: increment(-30000), lastContainerId: wc.id, linkedInto: 'b1', ...walkInPatch,
        });
        const bl = doc(collection(db, 'creditLedger'));
        b.set(bl, { customerId: 'b1', type: 'adjust', amount: buyerAmount, note: buyerNote, at: new Date() });
        const bc = doc(collection(db, 'containerLedger'));
        b.set(bc, { customerId: 'b1', type: 'lend', qty: 2, deposit: 30000, at: new Date() });
        b.update(cust(db, 'b1'), {
          balance: increment(buyerAmount), lastLedgerId: bl.id, gallonsHeld: increment(2),
          depositHeld: increment(30000), lastContainerId: bc.id, owingSince: new Date(),
        });
        return b;
      };

      it('moves the utang, gallons and deposit to the buyer and marks the walk-in', async () => {
        await assertSucceeds(linkBatch(owner()).commit());
        const w = (await assertSucceeds(getDoc(cust(owner(), 'w1')))).data();
        const bb = (await assertSucceeds(getDoc(cust(owner(), 'b1')))).data();
        assert.strictEqual(w.balance, 0);
        assert.strictEqual(w.gallonsHeld, 0);
        assert.strictEqual(w.depositHeld, 0);
        assert.strictEqual(w.linkedInto, 'b1');
        assert.strictEqual(bb.balance, 30000);
        assert.strictEqual(bb.gallonsHeld, 2);
        assert.strictEqual(bb.depositHeld, 30000);
      });
      it('a walk-in with nothing owed links with just linkedInto', async () => {
        await assertSucceeds(updateDoc(cust(owner(), 'w0'), { linkedInto: 'b1' }));
      });
      it('linking without moving everything away is refused', async () => {
        await assertFails(updateDoc(cust(owner(), 'w1'), { linkedInto: 'b1' }));
        await assertFails(linkBatch(owner(), { walkInPatch: { gallonsHeld: increment(-1) } }).commit());
      });
      it('the buyer must receive exactly what the walk-in gave up, with the fixed note', async () => {
        await assertFails(linkBatch(owner(), { buyerAmount: 29000 }).commit());
        await assertFails(linkBatch(owner(), { buyerAmount: 31000 }).commit());
        await assertFails(linkBatch(owner(), { buyerNote: 'Because' }).commit());
      });
      it('linkedInto is set once, only to another existing record, and never on an app buyer', async () => {
        await assertSucceeds(updateDoc(cust(owner(), 'w0'), { linkedInto: 'b1' }));
        await assertFails(updateDoc(cust(owner(), 'w0'), { linkedInto: 'b2' }));
        await assertFails(updateDoc(cust(owner(), 'w0'), { linkedInto: deleteField() }));
        await seed((db) => setDoc(cust(db, 'w5'), walkIn({ balance: 0, gallonsHeld: 0, depositHeld: 0 })));
        await assertFails(updateDoc(cust(owner(), 'w5'), { linkedInto: 'w5' }));
        await assertFails(updateDoc(cust(owner(), 'w5'), { linkedInto: 'nobody' }));
        await assertFails(updateDoc(cust(owner(), 'b2'), { linkedInto: 'b1' }));
      });
      it('a buyer cannot link anything', async () => {
        await assertFails(updateDoc(cust(buyer('b1'), 'w0'), { linkedInto: 'b1' }));
      });
    });

    describe('who reads the ledgers', () => {
      beforeEach(() => seed(async (db) => {
        await setDoc(doc(db, 'creditLedger', 'l1'), {
          customerId: 'b1', type: 'payment', paymentMethod: 'cash', amount: -100, at: new Date(),
        });
        await setDoc(doc(db, 'creditLedger', 'l2'), {
          customerId: 'b2', type: 'payment', paymentMethod: 'cash', amount: -200, at: new Date(),
        });
        await setDoc(doc(db, 'containerLedger', 'e1'), { customerId: 'b1', type: 'lend', qty: 1, deposit: 15000, at: new Date() });
        await setDoc(doc(db, 'containerLedger', 'e2'), { customerId: 'b2', type: 'lend', qty: 1, deposit: 15000, at: new Date() });
      }));
      it('a buyer reads their own credit entries and container entries', async () => {
        await assertSucceeds(getDoc(doc(buyer('b1'), 'creditLedger', 'l1')));
        await assertSucceeds(getDoc(doc(buyer('b1'), 'containerLedger', 'e1')));
        await assertSucceeds(getDocs(query(collection(buyer('b1'), 'creditLedger'), where('customerId', '==', 'b1'))));
        await assertSucceeds(getDocs(query(collection(buyer('b1'), 'containerLedger'), where('customerId', '==', 'b1'),
          orderBy('at', 'desc'))));
      });
      it("a buyer cannot read another customer's entries, or list everything", async () => {
        await assertFails(getDoc(doc(buyer('b1'), 'creditLedger', 'l2')));
        await assertFails(getDoc(doc(buyer('b1'), 'containerLedger', 'e2')));
        await assertFails(getDocs(query(collection(buyer('b1'), 'creditLedger'), where('customerId', '==', 'b2'))));
        await assertFails(getDocs(collection(buyer('b1'), 'creditLedger')));
        await assertFails(getDocs(collection(buyer('b1'), 'containerLedger')));
        await assertFails(getDoc(doc(anon(), 'creditLedger', 'l1')));
      });
      it('the owner reads everything', async () => {
        await assertSucceeds(getDocs(collection(owner(), 'creditLedger')));
        await assertSucceeds(getDocs(collection(owner(), 'containerLedger')));
      });
      it('entries are never edited or deleted, by anyone', async () => {
        await assertFails(updateDoc(doc(owner(), 'creditLedger', 'l1'), { amount: -1 }));
        await assertFails(deleteDoc(doc(owner(), 'creditLedger', 'l1')));
        await assertFails(deleteDoc(doc(buyer('b1'), 'creditLedger', 'l1')));
        await assertFails(updateDoc(doc(owner(), 'containerLedger', 'e1'), { qty: 5 }));
        await assertFails(deleteDoc(doc(owner(), 'containerLedger', 'e1')));
      });
    });

    describe('deleting a customer', () => {
      it('is refused while utang, gallons or deposit are outstanding', async () => {
        await assertFails(deleteDoc(cust(owner(), 'w1')));
        await seed((db) => setDoc(cust(db, 'g1'), walkIn({ balance: 0 })));
        await assertFails(deleteDoc(cust(owner(), 'g1')));
        await assertSucceeds(deleteDoc(cust(owner(), 'w0')));
        await assertSucceeds(deleteDoc(cust(buyer('b2'), 'b2')));
      });
    });
  });

  describe('expenses, maintenance and completedAt (Stage 8)', () => {
    const ord = (db, id) => doc(db, 'orders', id);
    const T = (n) => new Date(1760000000000 + n * 60000);
    const clean = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));

    beforeEach(seedOwnerList);

    describe('expenses', () => {
      const exp = (over = {}) => clean({
        date: '2026-12-01', category: 'ELECTRICITY', amount: 250000, note: null,
        createdAt: T(0), updatedAt: T(1), ...over,
      });
      const putExpense = (id = 'e1', over = {}) => seed((db) => setDoc(doc(db, 'expenses', id), exp(over)));

      it('owner creates, reads, edits and deletes an expense', async () => {
        const db = owner();
        await assertSucceeds(setDoc(doc(db, 'expenses', 'e1'), exp()));
        await assertSucceeds(getDoc(doc(db, 'expenses', 'e1')));
        await assertSucceeds(getDocs(collection(db, 'expenses')));
        await assertSucceeds(updateDoc(doc(db, 'expenses', 'e1'), {
          amount: 300000, category: 'RENT', note: 'December', date: '2026-12-02', updatedAt: T(5),
        }));
        await assertSucceeds(deleteDoc(doc(db, 'expenses', 'e1')));
      });
      it('every manual category and a note of exactly 200 characters are accepted', async () => {
        const cats = ['ELECTRICITY', 'WATER_SOURCE', 'RENT', 'SALARIES', 'FUEL_DELIVERY',
          'REPAIRS_MAINTENANCE', 'SUPPLIES', 'OTHER'];
        for (const category of cats) {
          await assertSucceeds(setDoc(doc(owner(), 'expenses', `c_${category}`), exp({ category })));
        }
        await assertSucceeds(setDoc(doc(owner(), 'expenses', 'long'), exp({ note: 'x'.repeat(200) })));
      });
      it('the biggest amount is accepted, one more is refused', async () => {
        await assertSucceeds(setDoc(doc(owner(), 'expenses', 'max'), exp({ amount: 99999999999 })));
        await assertSucceeds(setDoc(doc(owner(), 'expenses', 'one'), exp({ amount: 1 })));
        await assertFails(setDoc(doc(owner(), 'expenses', 'big'), exp({ amount: 100000000000 })));
      });
      it('amount 0, negative, fractional or not a number is refused', async () => {
        for (const amount of [0, -1, -250000, 12.5, '2500', null]) {
          await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ amount })));
        }
        await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ amount: undefined })));
      });
      it('STOCK_PURCHASES and unknown or lower-case categories are refused', async () => {
        for (const category of ['STOCK_PURCHASES', 'electricity', 'FOOD', '', null, 3]) {
          await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ category })));
        }
      });
      it('a note of 201 characters or a note that is not text is refused', async () => {
        await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ note: 'x'.repeat(201) })));
        await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ note: 5 })));
      });
      it('a bad date is refused', async () => {
        for (const date of ['2026-13-01', '2026-12-32', '2026-12-1', '12/01/2026', '2026-12-01T00:00',
          '20261201', '', 20261201, null]) {
          await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ date })));
        }
      });
      it('an extra key or a missing key is refused', async () => {
        await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ extra: 1 })));
        for (const key of ['date', 'category', 'amount', 'note', 'createdAt', 'updatedAt']) {
          await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ [key]: undefined })));
        }
      });
      it('the times must be timestamps', async () => {
        await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ createdAt: '2026-12-01' })));
        await assertFails(setDoc(doc(owner(), 'expenses', 'bad'), exp({ updatedAt: 5 })));
        await assertSucceeds(setDoc(doc(owner(), 'expenses', 'ok'),
          exp({ createdAt: serverTimestamp(), updatedAt: serverTimestamp() })));
      });
      it('an edit cannot change createdAt or break the shape', async () => {
        await putExpense();
        await assertFails(updateDoc(doc(owner(), 'expenses', 'e1'), { createdAt: T(9) }));
        await assertFails(updateDoc(doc(owner(), 'expenses', 'e1'), { amount: 0 }));
        await assertFails(updateDoc(doc(owner(), 'expenses', 'e1'), { category: 'STOCK_PURCHASES' }));
        await assertFails(updateDoc(doc(owner(), 'expenses', 'e1'), { extra: 1 }));
        await assertFails(updateDoc(doc(owner(), 'expenses', 'e1'), { note: deleteField() }));
      });
      it('buyers and anonymous users can neither read nor write expenses', async () => {
        await putExpense();
        for (const db of [buyer('b1'), anon()]) {
          await assertFails(getDoc(doc(db, 'expenses', 'e1')));
          await assertFails(getDocs(collection(db, 'expenses')));
          await assertFails(setDoc(doc(db, 'expenses', 'x'), exp()));
          await assertFails(updateDoc(doc(db, 'expenses', 'e1'), { amount: 1 }));
          await assertFails(deleteDoc(doc(db, 'expenses', 'e1')));
        }
      });
      it('an unverified email that matches the owner is refused', async () => {
        const db = env.authenticatedContext('x', { email: OWNER_EMAIL, email_verified: false }).firestore();
        await assertFails(setDoc(doc(db, 'expenses', 'x'), exp()));
      });
      it('the report query by date range works for the owner', async () => {
        await putExpense('e1', { date: '2026-12-01' });
        await putExpense('e2', { date: '2026-12-31' });
        await putExpense('e3', { date: '2027-01-01' });
        const snap = await assertSucceeds(getDocs(query(collection(owner(), 'expenses'),
          where('date', '>=', '2026-12-01'), where('date', '<=', '2026-12-31'))));
        assert.deepStrictEqual(snap.docs.map((d) => d.id).sort(), ['e1', 'e2']);
      });
    });

    describe('maintenance', () => {
      const task = (over = {}) => clean({
        name: 'Filter change', intervalDays: 30, lastDone: null, nextDue: '2026-12-31', note: null,
        createdAt: T(0), updatedAt: T(1), ...over,
      });
      const putTask = (id = 'preset_filter', over = {}) =>
        seed((db) => setDoc(doc(db, 'maintenance', id), task(over)));

      it('owner creates, reads, edits and deletes a task', async () => {
        const db = owner();
        await assertSucceeds(setDoc(doc(db, 'maintenance', 'preset_filter'), task()));
        await assertSucceeds(getDoc(doc(db, 'maintenance', 'preset_filter')));
        await assertSucceeds(getDocs(query(collection(db, 'maintenance'), orderBy('nextDue'))));
        await assertSucceeds(updateDoc(doc(db, 'maintenance', 'preset_filter'), {
          lastDone: '2026-12-01', nextDue: '2026-12-31', note: 'Changed the sediment filter', updatedAt: T(5),
        }));
        await assertSucceeds(deleteDoc(doc(db, 'maintenance', 'preset_filter')));
      });
      it('the three starting tasks can be written together with fixed ids', async () => {
        const db = owner();
        const b = writeBatch(db);
        b.set(doc(db, 'maintenance', 'preset_filter'), task());
        b.set(doc(db, 'maintenance', 'preset_sanitation'), task({ name: 'Sanitation', intervalDays: 7 }));
        b.set(doc(db, 'maintenance', 'preset_uv'), task({ name: 'UV lamp check', intervalDays: 90 }));
        await assertSucceeds(b.commit());
      });
      it('the name must be 1 to 60 characters of text', async () => {
        await assertSucceeds(setDoc(doc(owner(), 'maintenance', 'a'), task({ name: 'x'.repeat(60) })));
        await assertSucceeds(setDoc(doc(owner(), 'maintenance', 'b'), task({ name: 'x' })));
        for (const name of ['', 'x'.repeat(61), 5, null]) {
          await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ name })));
        }
      });
      it('the interval must be a whole number of days from 1 to 365', async () => {
        await assertSucceeds(setDoc(doc(owner(), 'maintenance', 'a'), task({ intervalDays: 1 })));
        await assertSucceeds(setDoc(doc(owner(), 'maintenance', 'b'), task({ intervalDays: 365 })));
        for (const intervalDays of [0, 366, -7, 7.5, '30', null]) {
          await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ intervalDays })));
        }
      });
      it('dates must be yyyy-MM-dd text; lastDone may be null, nextDue may not', async () => {
        await assertSucceeds(setDoc(doc(owner(), 'maintenance', 'a'), task({ lastDone: '2026-12-01' })));
        for (const lastDone of ['2026-13-01', '12/01/2026', '2026-12-1', 5]) {
          await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ lastDone })));
        }
        for (const nextDue of [null, '2026-12-32', 'soon', 20261231, '']) {
          await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ nextDue })));
        }
      });
      it('a note is null or up to 200 characters', async () => {
        await assertSucceeds(setDoc(doc(owner(), 'maintenance', 'a'), task({ note: 'x'.repeat(200) })));
        await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ note: 'x'.repeat(201) })));
        await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ note: 5 })));
      });
      it('an extra key or a missing key is refused', async () => {
        await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ extra: true })));
        for (const key of ['name', 'intervalDays', 'lastDone', 'nextDue', 'note', 'createdAt', 'updatedAt']) {
          await assertFails(setDoc(doc(owner(), 'maintenance', 'bad'), task({ [key]: undefined })));
        }
      });
      it('an edit cannot change createdAt or break the shape', async () => {
        await putTask();
        await assertFails(updateDoc(doc(owner(), 'maintenance', 'preset_filter'), { createdAt: T(9) }));
        await assertFails(updateDoc(doc(owner(), 'maintenance', 'preset_filter'), { intervalDays: 0 }));
        await assertFails(updateDoc(doc(owner(), 'maintenance', 'preset_filter'), { intervalDays: 366 }));
        await assertFails(updateDoc(doc(owner(), 'maintenance', 'preset_filter'), { nextDue: deleteField() }));
      });
      it('buyers and anonymous users can neither read nor write maintenance', async () => {
        await putTask();
        for (const db of [buyer('b1'), anon()]) {
          await assertFails(getDoc(doc(db, 'maintenance', 'preset_filter')));
          await assertFails(getDocs(collection(db, 'maintenance')));
          await assertFails(setDoc(doc(db, 'maintenance', 'x'), task()));
          await assertFails(updateDoc(doc(db, 'maintenance', 'preset_filter'), { intervalDays: 7 }));
          await assertFails(deleteDoc(doc(db, 'maintenance', 'preset_filter')));
        }
      });
    });

    describe('orders.completedAt', () => {
      const line = { kind: 'refill', refId: 's1_t1', name: 'Round 18.9 L', qty: 2, unitPrice: 2500 };
      const walkIn = (over = {}) => clean({
        number: 'WR-0001', numberPending: false, channel: 'walk_in', fulfilment: 'pickup',
        status: 'COMPLETED', paymentStatus: 'PAID', paymentMethod: 'CASH', isDemoPayment: false,
        lines: [line], subtotal: 5000, total: 5000, cashReceived: 5000, change: 0,
        createdAt: T(0), eventAt: serverTimestamp(), statusHistory: [{ status: 'COMPLETED', at: T(0) }], stockUsed: {}, ...over,
      });
      const PATH = ['PENDING', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY', 'COMPLETED'];
      const history = (status) => PATH.slice(0, PATH.indexOf(status) + 1).map((st, i) => ({ status: st, at: T(i) }));
      const appOrder = (status, over = {}) => clean({
        number: 'WR-0007', numberPending: false, channel: 'app', fulfilment: 'delivery', status,
        paymentStatus: 'UNPAID', paymentMethod: 'CASH', isDemoPayment: false,
        lines: [line], subtotal: 5000, total: 5000, customerId: 'b1', customerName: 'Maria', buyerUid: 'b1',
        deliveryFee: 0, fetchFee: 0, deposit: 0, borrowedGallons: 0,
        createdAt: T(0), statusHistory: history(status), stockUsed: {}, ...over,
      });
      const completion = (over = {}) => ({
        status: 'COMPLETED', eventAt: serverTimestamp(), statusHistory: [...history('OUT_FOR_DELIVERY'), { status: 'COMPLETED', at: T(9) }],
        paymentStatus: 'PAID', paymentMethod: 'CASH', stockUsed: { water: 37800 }, ...over,
      });
      const putOrder = (id, data) => seed((db) => setDoc(ord(db, id), data));
      const voidPatch = (over = {}) => ({
        status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: T(20), eventAt: serverTimestamp(),
        statusHistory: [{ status: 'COMPLETED', at: T(0) }, { status: 'VOIDED', at: T(20) }], ...over,
      });

      describe('set together with the completion', () => {
        it('the owner records a walk-in sale with completedAt', async () => {
          await assertSucceeds(setDoc(ord(owner(), 'o1'), walkIn({ completedAt: T(0) })));
          await assertSucceeds(setDoc(ord(owner(), 'o2'), walkIn({ completedAt: serverTimestamp() })));
        });
        it('a walk-in sale without completedAt is still accepted (older app versions)', async () => {
          await assertSucceeds(setDoc(ord(owner(), 'o1'), walkIn()));
        });
        it('completedAt on a walk-in sale must be a timestamp', async () => {
          for (const completedAt of ['2026-12-01', 5, null]) {
            await assertFails(setDoc(ord(owner(), 'o1'), walkIn({ completedAt })));
          }
        });
        it('the owner completes an app order with completedAt', async () => {
          await putOrder('o1', appOrder('OUT_FOR_DELIVERY'));
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), completion({ completedAt: T(9) })));
        });
        it('completing without completedAt is still accepted', async () => {
          await putOrder('o1', appOrder('OUT_FOR_DELIVERY'));
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), completion()));
        });
        it('completedAt in a completion must be a timestamp', async () => {
          for (const completedAt of ['today', 7, null]) {
            await putOrder('o1', appOrder('OUT_FOR_DELIVERY'));
            await assertFails(updateDoc(ord(owner(), 'o1'), completion({ completedAt })));
          }
        });
        it('completedAt cannot be set on a step that does not complete the order', async () => {
          await putOrder('o1', appOrder('PENDING'));
          await assertFails(updateDoc(ord(owner(), 'o1'), {
            status: 'ACCEPTED', statusHistory: [...history('PENDING'), { status: 'ACCEPTED', at: T(5) }],
            completedAt: T(5),
          }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(5) }));
          await putOrder('o2', appOrder('OUT_FOR_DELIVERY'));
          await assertFails(updateDoc(ord(owner(), 'o2'), { completedAt: T(5) }));
          await assertFails(updateDoc(ord(owner(), 'o2'), { riderNote: 'Gate is open', completedAt: T(5) }));
        });
        it('a decline cannot carry completedAt', async () => {
          await putOrder('o1', appOrder('PENDING'));
          await assertFails(updateDoc(ord(owner(), 'o1'), {
            status: 'DECLINED', declineReason: 'OUT_OF_STOCK',
            statusHistory: [...history('PENDING'), { status: 'DECLINED', at: T(5) }], completedAt: T(5),
          }));
        });
      });

      describe('buyers', () => {
        it('a buyer cannot create a walk-in sale or an order carrying completedAt', async () => {
          await assertFails(setDoc(ord(buyer('b1'), 'o1'), walkIn({ completedAt: T(0) })));
          await assertFails(setDoc(ord(buyer('b1'), 'o2'), appOrder('PENDING', { completedAt: T(0) })));
        });
        it('a buyer cannot set completedAt on their own orders', async () => {
          await putOrder('p1', appOrder('PENDING'));
          await assertFails(updateDoc(ord(buyer('b1'), 'p1'), { completedAt: T(5) }));
          await assertFails(updateDoc(ord(buyer('b1'), 'p1'), {
            status: 'CANCELLED', cancelledAt: T(5),
            statusHistory: [...history('PENDING'), { status: 'CANCELLED', at: T(5) }], completedAt: T(5),
          }));
          await putOrder('c1', appOrder('COMPLETED', { paymentStatus: 'PAID' }));
          await assertFails(updateDoc(ord(buyer('b1'), 'c1'), { completedAt: T(5) }));
          await putOrder('o1', appOrder('OUT_FOR_DELIVERY'));
          await assertFails(updateDoc(ord(buyer('b1'), 'o1'), completion({ completedAt: T(9) })));
        });
        it('a buyer can still cancel a pending order without completedAt', async () => {
          await putOrder('p1', appOrder('PENDING'));
          await assertSucceeds(updateDoc(ord(buyer('b1'), 'p1'), {
            status: 'CANCELLED', cancelledAt: T(5), eventAt: serverTimestamp(),
            statusHistory: [...history('PENDING'), { status: 'CANCELLED', at: T(5) }],
          }));
        });
        it('anonymous users cannot set completedAt', async () => {
          await putOrder('c1', walkIn());
          await assertFails(updateDoc(ord(anon(), 'c1'), { completedAt: T(5) }));
        });
      });

      describe('nobody changes it afterwards', () => {
        it('completedAt cannot be changed, removed or replaced once set', async () => {
          await putOrder('o1', walkIn({ completedAt: T(0) }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(50) }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(0) }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: deleteField() }));
          await assertFails(updateDoc(ord(buyer('b1'), 'o1'), { completedAt: T(50) }));
        });
        it('a void keeps completedAt and cannot change it', async () => {
          await putOrder('o1', walkIn({ completedAt: T(0) }));
          await assertFails(updateDoc(ord(owner(), 'o1'), voidPatch({ completedAt: T(50) })));
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), voidPatch()));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(50) }));
        });
        it('an order that already has completedAt cannot be completed with another value', async () => {
          await putOrder('o1', appOrder('OUT_FOR_DELIVERY', { completedAt: T(1) }));
          await assertFails(updateDoc(ord(owner(), 'o1'), completion({ completedAt: T(9) })));
        });
        it('other owner updates cannot touch it', async () => {
          await putOrder('o1', walkIn({ completedAt: T(0), numberPending: true, number: 'OFF-ABC123' }));
          await assertFails(updateDoc(ord(owner(), 'o1'), {
            numberPending: false, number: 'WR-0042', completedAt: T(50),
          }));
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), { numberPending: false, number: 'WR-0042' }));
        });
      });

      describe('backfill of older orders (owner only, once, only completedAt)', () => {
        it('the owner sets completedAt on a completed order that has none', async () => {
          await putOrder('o1', walkIn());
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), { completedAt: T(0) }));
        });
        it('a batch of backfills works', async () => {
          await putOrder('o1', walkIn());
          await putOrder('o2', walkIn({ number: 'WR-0002' }));
          const db = owner();
          const b = writeBatch(db);
          b.update(ord(db, 'o1'), { completedAt: T(0) });
          b.update(ord(db, 'o2'), { completedAt: T(1) });
          await assertSucceeds(b.commit());
        });
        it('a voided order that had no completedAt can be backfilled too', async () => {
          await putOrder('v1', walkIn({
            status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: T(20), eventAt: serverTimestamp(),
            statusHistory: [{ status: 'COMPLETED', at: T(0) }, { status: 'VOIDED', at: T(20) }],
          }));
          await assertSucceeds(updateDoc(ord(owner(), 'v1'), { completedAt: T(0) }));
        });
        it('only once: a second backfill is refused', async () => {
          await putOrder('o1', walkIn());
          await assertSucceeds(updateDoc(ord(owner(), 'o1'), { completedAt: T(0) }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(1) }));
        });
        it('it may change only completedAt', async () => {
          await putOrder('o1', walkIn());
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(0), total: 1 }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(0), paymentMethod: 'GCASH' }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(0), numberPending: true }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt: T(0), extra: 1 }));
          await assertFails(updateDoc(ord(owner(), 'o1'), { total: 1 }));
        });
        it('the value must be a timestamp', async () => {
          await putOrder('o1', walkIn());
          for (const completedAt of ['2026-12-01', 5, null, deleteField()]) {
            await assertFails(updateDoc(ord(owner(), 'o1'), { completedAt }));
          }
        });
        it('an order that is not completed or voided cannot be backfilled', async () => {
          for (const status of ['PENDING', 'ACCEPTED', 'PREPARING', 'OUT_FOR_DELIVERY']) {
            await putOrder(`s_${status}`, appOrder(status));
            await assertFails(updateDoc(ord(owner(), `s_${status}`), { completedAt: T(0) }));
          }
          await putOrder('d1', appOrder('DECLINED', { declineReason: 'OTHER', declineNote: 'x' }));
          await assertFails(updateDoc(ord(owner(), 'd1'), { completedAt: T(0) }));
          await putOrder('x1', appOrder('CANCELLED', { cancelledAt: T(3) }));
          await assertFails(updateDoc(ord(owner(), 'x1'), { completedAt: T(0) }));
        });
        it('buyers and anonymous users cannot backfill', async () => {
          await putOrder('o1', appOrder('COMPLETED', { paymentStatus: 'PAID' }));
          await putOrder('o2', walkIn());
          await assertFails(updateDoc(ord(buyer('b1'), 'o1'), { completedAt: T(0) }));
          await assertFails(updateDoc(ord(buyer('b2'), 'o1'), { completedAt: T(0) }));
          await assertFails(updateDoc(ord(buyer('b1'), 'o2'), { completedAt: T(0) }));
          await assertFails(updateDoc(ord(anon(), 'o1'), { completedAt: T(0) }));
        });
        it('an unverified email that matches the owner cannot backfill', async () => {
          await putOrder('o1', walkIn());
          const db = env.authenticatedContext('x', { email: OWNER_EMAIL, email_verified: false }).firestore();
          await assertFails(updateDoc(ord(db, 'o1'), { completedAt: T(0) }));
        });
      });

      describe('report queries', () => {
        it('the owner can query completed orders by completedAt and voided orders by voidedAt', async () => {
          await putOrder('o1', walkIn({ completedAt: T(0) }));
          await putOrder('o2', walkIn({ number: 'WR-0002', completedAt: T(100) }));
          await putOrder('v1', walkIn({
            number: 'WR-0003', completedAt: T(0), status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '',
            voidedAt: T(30), statusHistory: [{ status: 'COMPLETED', at: T(0) }, { status: 'VOIDED', at: T(30) }],
          }));
          const completed = await assertSucceeds(getDocs(query(collection(owner(), 'orders'),
            where('status', '==', 'COMPLETED'), where('completedAt', '>=', T(-1)), where('completedAt', '<', T(50)),
            orderBy('completedAt', 'desc'))));
          assert.deepStrictEqual(completed.docs.map((d) => d.id), ['o1']);
          const voided = await assertSucceeds(getDocs(query(collection(owner(), 'orders'),
            where('voidedAt', '>=', T(0)), where('voidedAt', '<', T(60)), orderBy('voidedAt', 'desc'))));
          assert.deepStrictEqual(voided.docs.map((d) => d.id), ['v1']);
        });
        it('a buyer cannot run the report queries', async () => {
          await assertFails(getDocs(query(collection(buyer('b1'), 'orders'),
            where('status', '==', 'COMPLETED'), where('completedAt', '>=', T(0)))));
        });
        it('the owner can query stock-ins and utang payments by time; a buyer cannot', async () => {
          await assertSucceeds(getDocs(query(collection(owner(), 'stockMovements'),
            where('type', '==', 'in'), where('at', '>=', T(0)), where('at', '<', T(60)), orderBy('at', 'desc'))));
          await assertSucceeds(getDocs(query(collection(owner(), 'creditLedger'),
            where('type', '==', 'payment'), where('at', '>=', T(0)), where('at', '<', T(60)), orderBy('at', 'desc'))));
          await assertFails(getDocs(query(collection(buyer('b1'), 'stockMovements'),
            where('type', '==', 'in'), where('at', '>=', T(0)))));
          await assertFails(getDocs(query(collection(buyer('b1'), 'creditLedger'),
            where('type', '==', 'payment'), where('at', '>=', T(0)))));
        });
      });
    });
  });

  describe('push notifications (Stage 8d)', () => {
    const T = (n) => new Date(1760000000000 + n * 60000);
    const ord = (db, id) => doc(db, 'orders', id);
    const dev = (db, uid, id) => doc(db, 'users', uid, 'devices', id);
    const clean = (o) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));
    const line = { kind: 'refill', refId: 's1_t1', name: 'Round 18.9 L', qty: 2, unitPrice: 2500 };
    const sale = (over = {}) => clean({
      number: 'WR-0001', numberPending: false, channel: 'walk_in', fulfilment: 'pickup',
      status: 'COMPLETED', paymentStatus: 'PAID', paymentMethod: 'CASH', isDemoPayment: false,
      lines: [line], subtotal: 5000, total: 5000, cashReceived: 5000, change: 0,
      createdAt: serverTimestamp(), eventAt: serverTimestamp(),
      statusHistory: [{ status: 'COMPLETED', at: new Date() }], stockUsed: {}, ...over,
    });
    const appOrder = (status, over = {}) => clean({
      number: 'WR-0007', numberPending: false, channel: 'app', fulfilment: 'delivery', status,
      paymentStatus: 'UNPAID', paymentMethod: 'CASH', isDemoPayment: false,
      lines: [line], subtotal: 5000, total: 5000, customerId: 'b1', customerName: 'Maria', buyerUid: 'b1',
      deliveryFee: 0, fetchFee: 0, deposit: 0, borrowedGallons: 0,
      createdAt: T(0), eventAt: T(0), statusHistory: [{ status: 'PENDING', at: T(0) }], stockUsed: {}, ...over,
    });
    const putOrder = (id, data) => seed((db) => setDoc(ord(db, id), data));
    const accept = (over = {}) => clean({
      status: 'ACCEPTED', eventAt: serverTimestamp(),
      statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'ACCEPTED', at: new Date() }], ...over,
    });
    const device = (over = {}) => ({
      token: 'fcm-token-abc', platform: 'android', role: 'buyer', appVersion: '1.0.0',
      updatedAt: serverTimestamp(), ...over,
    });
    const prefs = (over = {}) => ({
      master: true,
      types: { NEW_ORDERS: true, LOW_STOCK: true, MAINTENANCE: true, ORDER_UPDATES: true, DELIVERY_REMINDERS: true },
      email: { ON_THE_WAY: true, DELIVERED: false }, ...over,
    });

    beforeEach(seedOwnerList);

    describe('orders.eventAt', () => {
      it('a counter sale is created with eventAt == request.time', async () => {
        await assertSucceeds(setDoc(ord(owner(), 'o1'), sale()));
      });
      it('a counter sale without eventAt is refused', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), sale({ eventAt: undefined })));
      });
      it('a counter sale with eventAt in the past or not a timestamp is refused', async () => {
        await assertFails(setDoc(ord(owner(), 'o1'), sale({ eventAt: T(0) })));
        await assertFails(setDoc(ord(owner(), 'o1'), sale({ eventAt: 'now' })));
        await assertFails(setDoc(ord(owner(), 'o1'), sale({ eventAt: null })));
      });
      it('an owner step with eventAt == request.time passes', async () => {
        await putOrder('p1', appOrder('PENDING'));
        await assertSucceeds(updateDoc(ord(owner(), 'p1'), accept()));
      });
      it('eventAt missing on a status change is refused', async () => {
        await putOrder('p1', appOrder('PENDING'));
        await assertFails(updateDoc(ord(owner(), 'p1'), accept({ eventAt: undefined })));
      });
      it('eventAt in the past on a status change is refused', async () => {
        await putOrder('p1', appOrder('PENDING'));
        await assertFails(updateDoc(ord(owner(), 'p1'), accept({ eventAt: T(5) })));
        await assertFails(updateDoc(ord(owner(), 'p1'), accept({ eventAt: new Date(Date.now() + 3600000) })));
      });
      it('a buyer cancel needs eventAt == request.time too', async () => {
        await putOrder('p1', appOrder('PENDING'));
        const cancel = (over = {}) => clean({
          status: 'CANCELLED', cancelledAt: new Date(), eventAt: serverTimestamp(),
          statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'CANCELLED', at: new Date() }], ...over,
        });
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), cancel({ eventAt: undefined })));
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), cancel({ eventAt: T(1) })));
        await assertSucceeds(updateDoc(ord(buyer('b1'), 'p1'), cancel()));
      });
      it('an update that changes neither status nor payment cannot touch eventAt', async () => {
        await putOrder('p1', appOrder('ACCEPTED', {
          statusHistory: [{ status: 'PENDING', at: T(0) }, { status: 'ACCEPTED', at: T(1) }],
        }));
        await assertFails(updateDoc(ord(owner(), 'p1'), { riderNote: 'Gate is blue', eventAt: serverTimestamp() }));
        await assertSucceeds(updateDoc(ord(owner(), 'p1'), { riderNote: 'Gate is blue' }));
      });
      it('a pending-number assignment does not stamp eventAt, and cannot', async () => {
        await putOrder('w1', sale({ number: 'OFF-ABC123', numberPending: true, eventAt: T(0) }));
        await assertFails(updateDoc(ord(owner(), 'w1'), { number: 'WR-0002', numberPending: false, eventAt: serverTimestamp() }));
        await assertSucceeds(updateDoc(ord(owner(), 'w1'), { number: 'WR-0002', numberPending: false }));
      });
      it('eventAt cannot be set on its own by anyone', async () => {
        await putOrder('p1', appOrder('PENDING'));
        await assertFails(updateDoc(ord(owner(), 'p1'), { eventAt: serverTimestamp() }));
        await assertFails(updateDoc(ord(buyer('b1'), 'p1'), { eventAt: serverTimestamp() }));
      });
      it('a void needs eventAt == request.time', async () => {
        await putOrder('w1', sale({ eventAt: T(0) }));
        const voidIt = (over = {}) => clean({
          status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: new Date(), eventAt: serverTimestamp(),
          statusHistory: [{ status: 'COMPLETED', at: T(0) }, { status: 'VOIDED', at: new Date() }], ...over,
        });
        await assertFails(updateDoc(ord(owner(), 'w1'), voidIt({ eventAt: undefined })));
        await assertSucceeds(updateDoc(ord(owner(), 'w1'), voidIt()));
      });
    });

    describe('users/{uid}/devices/{deviceId}', () => {
      beforeEach(async () => {
        await seed(async (db) => {
          await setDoc(doc(db, 'users', 'b1'), userDoc('b1'));
          await setDoc(doc(db, 'users', 'o1'), userDoc('o1', { role: 'owner', email: 'boss@example.com' }));
        });
      });
      it('a buyer registers, refreshes, reads and deletes their own device', async () => {
        await assertSucceeds(setDoc(dev(buyer('b1'), 'b1', 'd1'), device()));
        await assertSucceeds(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ token: 'fcm-token-new' })));
        await assertSucceeds(getDoc(dev(buyer('b1'), 'b1', 'd1')));
        await assertSucceeds(deleteDoc(dev(buyer('b1'), 'b1', 'd1')));
      });
      it('the owner registers a device with role owner', async () => {
        await assertSucceeds(setDoc(dev(owner(), 'o1', 'd1'), device({ role: 'owner' })));
      });
      it("another user's device is refused (create, read, update, delete)", async () => {
        await seed((db) => setDoc(dev(db, 'b1', 'd1'), { ...device(), updatedAt: T(0) }));
        await assertFails(setDoc(dev(buyer('b2'), 'b1', 'd2'), device()));
        await assertFails(getDoc(dev(buyer('b2'), 'b1', 'd1')));
        await assertFails(updateDoc(dev(buyer('b2'), 'b1', 'd1'), { token: 'stolen', updatedAt: serverTimestamp() }));
        await assertFails(deleteDoc(dev(buyer('b2'), 'b1', 'd1')));
        await assertFails(getDoc(dev(owner(), 'b1', 'd1')));
        await assertFails(getDoc(dev(anon(), 'b1', 'd1')));
        await assertFails(setDoc(dev(anon(), 'b1', 'd1'), device()));
      });
      it('role spoofing is refused', async () => {
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ role: 'owner' })));
        await assertFails(setDoc(dev(owner(), 'o1', 'd1'), device({ role: 'buyer' })));
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ role: 'admin' })));
      });
      it('without a profile yet the role follows the owner list', async () => {
        await assertSucceeds(setDoc(dev(buyer('b9'), 'b9', 'd1'), device()));
        await assertFails(setDoc(dev(buyer('b8'), 'b8', 'd1'), device({ role: 'owner' })));
      });
      it('exact keys: missing or extra keys are refused', async () => {
        for (const k of ['token', 'platform', 'role', 'appVersion', 'updatedAt']) {
          await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), clean(device({ [k]: undefined }))));
        }
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ extra: 1 })));
      });
      it('token must be a string of 1..4096 characters', async () => {
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ token: '' })));
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ token: 5 })));
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ token: 'x'.repeat(4097) })));
        await assertSucceeds(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ token: 'x'.repeat(4096) })));
      });
      it("platform must be 'android'", async () => {
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ platform: 'ios' })));
      });
      it('updatedAt must be the server time', async () => {
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ updatedAt: T(0) })));
      });
      it('appVersion must be a short string', async () => {
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ appVersion: 1 })));
        await assertFails(setDoc(dev(buyer('b1'), 'b1', 'd1'), device({ appVersion: 'v'.repeat(65) })));
      });
    });

    describe('users/{uid}.notificationPrefs', () => {
      beforeEach(() => seed((db) => setDoc(doc(db, 'users', 'b1'), userDoc('b1'))));
      it('the owner of the doc sets and updates only notificationPrefs', async () => {
        await assertSucceeds(updateDoc(doc(buyer('b1'), 'users', 'b1'), { notificationPrefs: prefs() }));
        await assertSucceeds(updateDoc(doc(buyer('b1'), 'users', 'b1'), {
          notificationPrefs: prefs({ master: false, email: { ON_THE_WAY: false, DELIVERED: false } }),
        }));
      });
      it('it can be part of the first users doc too', async () => {
        await assertSucceeds(setDoc(doc(buyer('b2'), 'users', 'b2'), userDoc('b2', { notificationPrefs: prefs() })));
      });
      it("nobody else sets another user's prefs", async () => {
        await assertFails(updateDoc(doc(buyer('b2'), 'users', 'b1'), { notificationPrefs: prefs() }));
        await assertFails(updateDoc(doc(anon(), 'users', 'b1'), { notificationPrefs: prefs() }));
      });
      it('the shape is exact: bool master, five bool types, two bool email keys', async () => {
        const bad = [
          prefs({ master: 'yes' }),
          prefs({ extra: true }),
          { master: true, types: prefs().types },
          prefs({ types: { NEW_ORDERS: true } }),
          prefs({ types: { ...prefs().types, EXTRA: true } }),
          prefs({ types: { ...prefs().types, LOW_STOCK: 'on' } }),
          prefs({ email: { ON_THE_WAY: true } }),
          prefs({ email: { ON_THE_WAY: true, DELIVERED: 1 } }),
          prefs({ email: { ON_THE_WAY: true, DELIVERED: true, PROMO: true } }),
          'all on',
        ];
        for (const p of bad) {
          await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { notificationPrefs: p }));
        }
      });
      it('the existing rules still hold: role cannot change, email must match', async () => {
        await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { role: 'owner', notificationPrefs: prefs() }));
        await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { email: 'evil@example.com', notificationPrefs: prefs() }));
        await assertFails(updateDoc(doc(buyer('b1'), 'users', 'b1'), { isAdmin: true }));
      });
    });

    describe('system/*', () => {
      beforeEach(() => seed((db) => setDoc(doc(db, 'system', 'pushCursor'), { eventAt: T(0), orderId: 'o1', updatedAt: T(0) })));
      it("a client can't read system/pushCursor", async () => {
        for (const db of [buyer('b1'), owner(), anon()]) {
          await assertFails(getDoc(doc(db, 'system', 'pushCursor')));
        }
      });
      it('no client writes or deletes system docs', async () => {
        for (const db of [buyer('b1'), owner(), anon()]) {
          await assertFails(setDoc(doc(db, 'system', 'pushCursor'), { eventAt: new Date(), orderId: 'x', updatedAt: new Date() }));
          await assertFails(updateDoc(doc(db, 'system', 'pushCursor'), { orderId: 'x' }));
          await assertFails(deleteDoc(doc(db, 'system', 'pushCursor')));
          await assertFails(setDoc(doc(db, 'system', 'other'), { a: 1 }));
        }
      });
    });
  });

  describe('default deny', () => {
    it('unknown collection denied for buyer, owner and anonymous', async () => {
      await seedOwnerList();
      for (const db of [buyer('b1'), owner(), anon()]) {
        await assertFails(getDoc(doc(db, 'unknownThings', 'x')));
        await assertFails(setDoc(doc(db, 'unknownThings', 'x'), { a: 1 }));
      }
    });
    it('other docs under station are denied', async () => {
      await assertFails(getDoc(doc(buyer('b1'), 'station', 'other')));
      await seedOwnerList();
      await assertFails(setDoc(doc(owner(), 'station', 'other'), { a: 1 }));
    });
  });
});
