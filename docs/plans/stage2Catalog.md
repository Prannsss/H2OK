# Stage 2: Catalog, prices and stock (plan for review)

**Branch:** `feat/catalog`. **Spec:** §3, §6.7, §6.9, §9.3 and §9.4 of `docs/SPEC.md`.
**Goal:** the owner manages everything the station sells and keeps stock counts, and one tested calculator prices every order. Stages 3 (Counter) and 4 (Buyer ordering) are built on this.

---

## 1. What you will be able to do at the end

| Who | Flow |
|---|---|
| Owner | **More › Catalog & prices**: add, rename, reorder and disable container sizes and water types |
| Owner | Edit the **price grid** (size × water type) by tapping a cell to set a price or "Not offered" |
| Owner | Add, edit and disable **add-on products** (cap, seal, new container…) |
| Owner | Edit the **fees and deposit** (delivery fee, Fetch & Refill fee, gallon deposit) |
| Owner | **More › Inventory**: items with on-hand amount, unit, reorder level, an OK/Low chip and a bar |
| Owner | **Stock in** (quantity, date, optional cost) and **Adjust** (± quantity with a required reason), plus each item's history |
| Owner | Edit **recipes**: what one sale of each product uses from stock (e.g. one 5-gal refill = 1 cap + 1 seal + 18.9 L purified water) |
| Owner | See a **Low stock** count on the More tab and a banner on Inventory when any item is under its reorder level |
| Code | `PriceCalculator` returns subtotal, fees, deposit and total for any cart and passes the §3.4 worked examples. Counter and Buyer ordering use it unchanged. |

Buyers see no new screens in this stage. They get the catalog in Stage 4 (Home "Today's prices" and New order).

---

## 2. Screens (owner, under More)

1. **Catalog & prices**, with tabs **Containers · Water · Prices · Add-ons · Fees**:
   - *Containers / Water / Add-ons*:
     - a list with drag handles to reorder;
     - each row has an on/off switch (disable, never delete, because past orders reference items);
     - tapping a row opens an edit sheet (name, short name, liters or price, icon).
   - *Prices*:
     - a grid with sizes as rows and water types as columns;
     - each cell shows `₱30` or "Not offered", and tapping it opens a small price sheet with a "Not offered" switch;
     - a note says "New prices apply to new orders only".
   - *Fees*: delivery fee per container, Fetch & Refill fee per container, and gallon deposit. Each uses the Locked-until-Edit field.
2. **Inventory**:
   - **List:** each item shows its name, on-hand amount with unit, an OK/Low chip and a wavy progress bar against its reorder level. A banner at the top shows the low-stock count, plus a "Last stock-in" summary.
   - **Item screen:** big on-hand number, **Stock in** and **Adjust** buttons, the item's recipe uses ("Used by: Round 5-gal refill × 1"), and a movement history.
   - **Stock in sheet:** quantity, date (defaults to today), optional cost.
   - **Adjust sheet:** + or − quantity, and a required reason (Damaged / Lost / Count correction / Other plus a note).
   - **Recipe editor:** opened from a product in Catalog; it lists inventory items with quantity steppers.

---

## 3. Data (Cloud Firestore, §9.3)

| Path | Contents | Who writes |
|---|---|---|
| `containerSizes/{id}` | name, shortName, liters, icon, sortOrder, active | Owner |
| `waterTypes/{id}` | name, sortOrder, active | Owner |
| `refillPrices/{sizeId_typeId}` | sizeId, waterTypeId, price (centavos), active, recipe {itemId: qty} | Owner |
| `addonProducts/{id}` | name, price, active, sortOrder, recipe {itemId: qty} | Owner |
| `inventory/{id}` | name, unit, onHand, reorderLevel, lastStockInAt | Owner |
| `stockMovements/{id}` | itemId, type (`in`, `adjust`, later `sale`/`void_reversal`), qty, cost, reason, note, at | Owner |
| `station/settings` | deliveryFee, fetchFee, depositAmount (already there) | Owner |

- **Reads:** everyone signed in can read the catalog (sizes, types, prices, add-ons). Only the owner can read inventory and movements.
- **Stock writes:** every stock change is one batched write, the movement plus `onHand` via `FieldValue.increment`, so it also works offline.
- **Quantities:** stored as integer *thousandths* (milli-units), so 18.9 L is stored as 18900. That keeps liters exact with no floating point, the same idea as centavos.

**Seed data** (created once, on the owner's first open of Catalog, from §3.2):

| Size × type | Price | Recipe |
|---|---|---|
| Round 5-gal × Purified | ₱30 | 1 cap, 1 seal, 18.9 L purified |
| Slim 5-gal × Purified | ₱30 | 1 cap, 1 seal, 18.9 L purified |
| Round 5-gal × Mineral, Slim 5-gal × Mineral | ₱35 | 1 cap, 1 seal, 18.9 L mineral |
| Round 5-gal × Alkaline, Slim 5-gal × Alkaline | ₱40 | 1 cap, 1 seal, 18.9 L alkaline |
| 4 L jug × Purified | ₱10 | 4 L purified |
| 10 L jug × Purified | ₱18 | 10 L purified |
| Add-on: New 5-gal container | ₱200 | 1 new container |
| Add-on: Cap | ₱5 | 1 cap |

Fees: delivery ₱10, Fetch & Refill ₱10, and deposit ₱150 (already seeded in Stage 1).
Inventory items: Purified water (L), Mineral water (L), Alkaline water (L), Caps (pcs), Seals (pcs), New 5-gal containers (pcs), Filters (pcs). All start at 0 with reorder levels you can edit.

---

## 4. Security rules v2

- Catalog collections: read by any signed-in user, written only by the owner, with type and range checks (prices are integers ≥ 0, names 1–40 characters).
- `inventory` and `stockMovements`: owner only. A movement's `type` must be `in` or `adjust` (sale types open in Stage 3), and an `adjust` must carry a reason.
- Rules tests on the emulator are extended in the same JavaScript suite.

---

## 5. How it's built (Java, OOP, MVVM)

```
domain/model/   ContainerSize, WaterType, RefillPrice, AddonProduct, Recipe, InventoryItem,
                StockMovement, Quantity (milli-units), Catalog (immutable snapshot)
domain/         PriceCalculator (cart -> PriceBreakdown), CartLine, PriceBreakdown, StockCalculator
                (cart -> stock needed per item), StockLevel (OK/Low)
data/repo/      CatalogRepository, InventoryRepository                     (interfaces)
data/firebase/  FirestoreCatalogRepository, FirestoreInventoryRepository, mappers, CatalogSeeder
ui/owner/catalog/   CatalogFragment (tabs), list fragments, edit sheets, PriceGridView, RecipeEditor
ui/owner/inventory/ InventoryFragment, InventoryItemFragment, StockInSheet, AdjustSheet
```

- `PriceCalculator` is pure Java with no Android imports and is fully unit-tested:
  - §3.4 examples: 3 × 5-gal delivery = ₱120; 2 round + 1 × 4 L = ₱70; and the walk-in ₱65 with ₱100 cash gives ₱35 change, through the existing `ChangeCalculator`.
  - Rules it enforces: "not offered" pairs are rejected; borrowed gallons add a deposit per gallon; Fetch & Refill adds the fetch fee per container.
- `StockCalculator` turns a cart into the stock it uses, with recipes. Stage 3 uses it to deduct stock on each sale in the same batched write.

---

## 6. Work split (subagents)

| # | Task | Model | Depends on |
|---|---|---|---|
| 1 | Domain models + `Quantity` + `Catalog` snapshot + unit tests | Haiku | — |
| 2 | `PriceCalculator`, `StockCalculator`, `StockLevel` + worked-example tests | Sonnet | 1 |
| 3 | Repositories, Firestore implementations, mappers, seeder, rules v2 + rules tests | Sonnet | 1 |
| 4 | Catalog & prices screens (tabs, lists, edit sheets, price grid, fees, recipe editor) | Sonnet | 2, 3 |
| 5 | Inventory screens (list, item, stock in, adjust, low-stock badge) | Sonnet | 3 |
| 6 | Strings, previews (light + dark), polish | Haiku | 4, 5 |
| — | Review every diff, integrate, build, tests, lint, previews, APK, merge | Me | all |

Tasks 1, then 2 and 3 in parallel, then 4 and 5 in parallel (each in its own worktree, on separate files).

---

## 7. How it's checked

- **Unit tests:**
  - every §3.4 example;
  - "not offered" is rejected;
  - deposit and fees;
  - a price change doesn't alter a cart that was already priced (the cart line keeps its unit price);
  - recipe stock use;
  - Low/OK thresholds;
  - `Quantity` arithmetic;
  - every ViewModel with fake repositories.
- **Rules tests:**
  - a buyer can read prices but not write them;
  - a buyer can't read inventory;
  - an adjust without a reason is refused.
- **Previews (light + dark):** the Catalog tabs, price grid, an edit sheet, Inventory list (with a low item), the item screen, and the Stock in and Adjust sheets.
- **Gates:** build, all tests and lint (0 errors) pass before merging to `main`.

**Acceptance criteria**
1. You change Slim 5-gal purified to ₱32, and a new cart prices at ₱32. A cart priced earlier keeps ₱30.
2. Setting a cell to "Not offered" removes that pair from what the calculator accepts.
3. Disabling a container size hides it from new carts but keeps it in old records.
4. Stock in 100 caps → on-hand +100. Adjust −3 "Damaged" → 97, with both entries in history.
5. An item under its reorder level shows Low, the banner and the More badge.
6. A buyer account cannot change prices or see inventory (rules tests).

---

## 8. Decisions for you

| # | Question | My recommendation |
|---|---|---|
| D1 | Mineral ₱35, Alkaline ₱40 and the Fetch & Refill fee ₱10 are placeholders. Keep them as seed values? | **Yes.** You can edit them in the app any time. |
| D2 | Do mineral and alkaline apply to both round and slim 5-gal, and are the 4 L / 10 L jugs purified only? | **Yes**, as in the seed table above. |
| D3 | Track water in the tank per water type (liters) and deduct it per refill? | **Yes**, one item per type. If you don't track liters, set its reorder level to 0 and ignore it. |
| D4 | Does every 5-gal refill use 1 cap + 1 seal? | **Yes** (the spec's example). You can change any recipe later. |
| D5 | Items are **disabled, never deleted**, once created. | **Yes.** Past orders and receipts must still show them. |
| D6 | Low-stock phone notification now, or with the Dashboard in Stage 8? | **Badge and banner now**, phone notification in Stage 8 with the other reminders. |

---

## 9. What I need from you
- **Now:** approve this plan (and D1–D6), or tell me what to change.
- **Before testing Stage 2 on your phone:** paste the updated `firebase/firestore.rules` into Firestore › Rules › Publish. I'll remind you with the APK.
