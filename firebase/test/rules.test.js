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

describe('H2OK Firestore rules v5', () => {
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
        await assertSucceeds(updateDoc(cust(owner(), 'b2'), { creditEnabled: true, balance: 2500, gallonsHeld: 2 }));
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
      createdAt: serverTimestamp(), statusHistory: [{ status: 'COMPLETED', at: new Date() }],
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
      b.set(doc(collection(db, 'creditLedger')), credit({ customerId: customer, amount: total }));
      b.update(doc(db, 'customers', customer), {
        balance: increment(bump), totalSpent: increment(total), orderCount: increment(1),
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
        b.set(doc(collection(db, 'creditLedger')), credit({ customerId: 'c3', amount: 6500 }));
        b.update(doc(db, 'customers', 'c3'), { balance: increment(6500) });
        await assertFails(b.commit());
      });
      it('writing a customer balance over the limit or with credit off is refused', async () => {
        await assertFails(updateDoc(doc(owner(), 'customers', 'c3'), { balance: 50001 }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'c2'), { balance: 100 }));
        await assertSucceeds(updateDoc(doc(owner(), 'customers', 'c3'), { balance: 50000 }));
      });
      it('payments and lowering a balance are allowed even above the limit', async () => {
        await seed((db) => setDoc(doc(db, 'customers', 'c4'), nena({ balance: 60000, creditLimit: 50000 })));
        await assertSucceeds(updateDoc(doc(owner(), 'customers', 'c4'), { balance: 40000 }));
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
        await assertSucceeds(addDoc(collection(owner(), 'creditLedger'), credit({ type: 'payment', amount: -2000 })));
        await assertSucceeds(addDoc(collection(owner(), 'creditLedger'), credit({ type: 'adjust', amount: -6500, note: 'Void WR-0001' })));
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
        status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: new Date(),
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
        good.set(doc(collection(db, 'creditLedger')), credit({ type: 'adjust', amount: -6500, note: 'Void WR-0001' }));
        good.update(doc(db, 'customers', 'c1'), {
          balance: increment(-6500), totalSpent: increment(-6500), orderCount: increment(-1),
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
      createdAt: new Date(), statusHistory: [{ status: 'PENDING', at: new Date() }],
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
      it('demo GCash, paid with a demo reference', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({
          paymentMethod: 'GCASH', paymentStatus: 'PAID', isDemoPayment: true, paymentRef: 'GC-DEMO-4F7K2Q',
        })));
      });
      it('demo Maya, paid with a demo reference', async () => {
        await assertSucceeds(place(buyer('b1'), appOrder({
          paymentMethod: 'MAYA', paymentStatus: 'PAID', isDemoPayment: true, paymentRef: 'MY-DEMO-4F7K2Q',
        })));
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
        status: 'CANCELLED', cancelledAt: new Date(),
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
      status: to, statusHistory: [...history(fulfilment, from), { status: to, at: new Date() }], ...over,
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
        await assertSucceeds(updateDoc(ord(owner(), 'o1'), { status: 'ACCEPTED', statusHistory: [...h, { status: 'ACCEPTED', at }] }));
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
          if (withLedger) b.set(doc(collection(db, 'creditLedger')), credit());
          b.update(doc(db, 'customers', 'b1'), {
            balance: increment(bump), totalSpent: increment(12000), orderCount: increment(1),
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
        b.set(doc(collection(db, 'containerLedger')), { customerId: 'b1', type: 'lend', qty: 1, deposit: 15000, orderId: 'o1', at: new Date() });
        b.update(doc(db, 'customers', 'b1'), { gallonsHeld: increment(1), totalSpent: increment(27000), orderCount: increment(1) });
        b.set(note(db, 'b1', 'n1'), notice({ title: 'Order delivered' }));
        await assertSucceeds(b.commit());
      });
    });

    describe('void an app order', () => {
      const voidPatch = (over = {}) => ({
        status: 'VOIDED', voidReason: 'WRONG_ITEM', voidNote: '', voidedAt: new Date(),
        statusHistory: [...history('delivery', 'COMPLETED'), { status: 'VOIDED', at: new Date() }], ...over,
      });
      it('the owner voids a completed cash app order with the gallon return and a notification', async () => {
        await put('o1', 'delivery', 'COMPLETED', { paymentStatus: 'PAID', borrowedGallons: 1, deposit: 15000, total: 27000 });
        await seed((db) => setDoc(doc(db, 'customers', 'b1'), nena({ gallonsHeld: 1, totalSpent: 27000, orderCount: 1 })));
        const db = owner();
        const b = writeBatch(db);
        b.update(ord(db, 'o1'), voidPatch());
        b.set(doc(collection(db, 'containerLedger')), { customerId: 'b1', type: 'return', qty: 1, deposit: 15000, orderId: 'o1', at: new Date() });
        b.update(doc(db, 'customers', 'b1'), { gallonsHeld: increment(-1), totalSpent: increment(-27000), orderCount: increment(-1) });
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
        good.update(doc(db, 'customers', 'b1'), { balance: increment(-12000) });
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
      it('the owner creates lend and return entries', async () => {
        await assertSucceeds(addDoc(collection(owner(), 'containerLedger'), entry()));
        await assertSucceeds(addDoc(collection(owner(), 'containerLedger'), entry({ type: 'return' })));
        const { deposit, orderId, ...bare } = entry();
        await assertSucceeds(addDoc(collection(owner(), 'containerLedger'), bare));
      });
      it('quantity must be a whole number above zero', async () => {
        for (const qty of [0, -1, 1.5, '1']) {
          await assertFails(addDoc(collection(owner(), 'containerLedger'), entry({ qty })));
        }
      });
      it('type, keys, deposit and time are checked', async () => {
        await assertFails(addDoc(collection(owner(), 'containerLedger'), entry({ type: 'sell' })));
        await assertFails(addDoc(collection(owner(), 'containerLedger'), entry({ extra: 1 })));
        await assertFails(addDoc(collection(owner(), 'containerLedger'), entry({ deposit: -1 })));
        await assertFails(addDoc(collection(owner(), 'containerLedger'), entry({ customerId: '' })));
        await assertFails(addDoc(collection(owner(), 'containerLedger'), entry({ at: 'now' })));
      });
      it('buyers cannot write or read it; entries are never edited or deleted', async () => {
        await assertFails(addDoc(collection(buyer('b1'), 'containerLedger'), entry()));
        await assertFails(addDoc(collection(anon(), 'containerLedger'), entry()));
        await seed((db) => setDoc(doc(db, 'containerLedger', 'e1'), entry()));
        await assertFails(getDoc(doc(buyer('b1'), 'containerLedger', 'e1')));
        await assertSucceeds(getDoc(doc(owner(), 'containerLedger', 'e1')));
        await assertFails(updateDoc(doc(owner(), 'containerLedger', 'e1'), { qty: 2 }));
        await assertFails(deleteDoc(doc(owner(), 'containerLedger', 'e1')));
      });
    });

    describe('customers.gallonsHeld', () => {
      it('goes up and back down, but never below zero', async () => {
        await assertSucceeds(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: increment(2) }));
        await assertSucceeds(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: increment(-2) }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: increment(-1) }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: -1 }));
        await assertFails(updateDoc(doc(owner(), 'customers', 'b1'), { gallonsHeld: 1.5 }));
      });
      it('a buyer still cannot change it', async () => {
        await assertFails(updateDoc(doc(buyer('b1'), 'customers', 'b1'), { gallonsHeld: 5 }));
      });
    });
  });

  describe('default deny', () => {
    it('unknown collection denied for buyer, owner and anonymous', async () => {
      await seedOwnerList();
      for (const db of [buyer('b1'), owner(), anon()]) {
        await assertFails(getDoc(doc(db, 'expenses', 'x')));
        await assertFails(setDoc(doc(db, 'expenses', 'x'), { a: 1 }));
      }
    });
    it('other docs under station are denied', async () => {
      await assertFails(getDoc(doc(buyer('b1'), 'station', 'other')));
      await seedOwnerList();
      await assertFails(setDoc(doc(owner(), 'station', 'other'), { a: 1 }));
    });
  });
});
