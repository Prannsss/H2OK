const fs = require('fs');
const path = require('path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const {
  doc, getDoc, setDoc, updateDoc, deleteDoc, getDocs, collection, serverTimestamp, setLogLevel,
  addDoc, increment, writeBatch,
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
  openOverride: 'NONE', overrideDate: null, slots: ['08-10', '10-12'],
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

describe('H2OK Firestore rules v2', () => {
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
    it('movement qty must be a non-zero int; sale types are not open yet', async () => {
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'adjust', qtyMilli: 0, reason: 'lost' })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ qtyMilli: 10.5 })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'sale', qtyMilli: -1000 })));
      await assertFails(addDoc(collection(owner(), 'stockMovements'), mv({ type: 'void_reversal' })));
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

  describe('default deny', () => {
    it('unknown collection denied for buyer, owner and anonymous', async () => {
      await seedOwnerList();
      for (const db of [buyer('b1'), owner(), anon()]) {
        await assertFails(getDoc(doc(db, 'orders', 'x')));
        await assertFails(setDoc(doc(db, 'orders', 'x'), { a: 1 }));
      }
    });
    it('other docs under station are denied', async () => {
      await assertFails(getDoc(doc(buyer('b1'), 'station', 'other')));
      await seedOwnerList();
      await assertFails(setDoc(doc(owner(), 'station', 'other'), { a: 1 }));
    });
  });
});
