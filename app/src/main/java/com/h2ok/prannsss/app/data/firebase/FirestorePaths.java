package com.h2ok.prannsss.app.data.firebase;

/** Single source of truth for Firestore collection, document and field names. */
public final class FirestorePaths {

    /** Owner allowlist; document id is the lowercased email. */
    public static final String OWNERS = "owners";
    /** User profiles; document id is the uid. */
    public static final String USERS = "users";
    /** Sub-collection of a user's addresses. */
    public static final String ADDRESSES = "addresses";
    /** Customer records; document id is the buyer's uid. */
    public static final String CUSTOMERS = "customers";
    /** Station collection. */
    public static final String STATION = "station";
    /** The station settings document id inside {@link #STATION}. */
    public static final String SETTINGS_DOC = "settings";

    /** The one-time catalog seed marker document id inside {@link #STATION}. */
    public static final String CATALOG_SEED_DOC = "catalogSeed";
    /** Container sizes collection. */
    public static final String CONTAINER_SIZES = "containerSizes";
    /** Water types collection. */
    public static final String WATER_TYPES = "waterTypes";
    /** Refill prices collection; document id is {@code sizeId_waterTypeId}. */
    public static final String REFILL_PRICES = "refillPrices";
    /** Add-on products collection. */
    public static final String ADDON_PRODUCTS = "addonProducts";
    /** Inventory items collection. */
    public static final String INVENTORY = "inventory";
    /** Stock movements collection. */
    public static final String STOCK_MOVEMENTS = "stockMovements";

    // containerSizes/{id}, waterTypes/{id}, addonProducts/{id}
    public static final String NAME = "name";
    public static final String SHORT_NAME = "shortName";
    public static final String LITERS_MILLI = "litersMilli";
    public static final String ICON = "icon";
    public static final String SORT_ORDER = "sortOrder";
    public static final String ACTIVE = "active";
    public static final String PRICE = "price";
    public static final String RECIPE = "recipe";

    // refillPrices/{sizeId_typeId}
    public static final String SIZE_ID = "sizeId";
    public static final String WATER_TYPE_ID = "waterTypeId";

    // inventory/{id}
    public static final String UNIT = "unit";
    public static final String ON_HAND_MILLI = "onHandMilli";
    public static final String REORDER_LEVEL_MILLI = "reorderLevelMilli";
    public static final String LAST_STOCK_IN_AT = "lastStockInAt";

    // stockMovements/{id}
    public static final String ITEM_ID = "itemId";
    public static final String TYPE = "type";
    public static final String QTY_MILLI = "qtyMilli";
    public static final String COST = "cost";
    public static final String REASON = "reason";
    public static final String NOTE = "note";
    public static final String AT = "at";

    // station/catalogSeed
    public static final String SEEDED_AT = "seededAt";

    // users/{uid}
    public static final String ROLE = "role";
    public static final String FULL_NAME = "fullName";
    public static final String MOBILE = "mobile";
    public static final String EMAIL = "email";
    public static final String ONBOARDING_COMPLETE = "onboardingComplete";
    public static final String PRIVACY_CONSENT_AT = "privacyConsentAt";
    public static final String CREATED_AT = "createdAt";
    public static final String UPDATED_AT = "updatedAt";

    // users/{uid}/addresses/{id}
    public static final String LINE = "line";
    public static final String BARANGAY = "barangay";
    public static final String CITY = "city";
    public static final String LANDMARK = "landmark";
    public static final String IS_DEFAULT = "isDefault";

    // customers/{uid}
    public static final String CUSTOMER_UID = "uid";
    public static final String CUSTOMER_NAME = "name";
    public static final String CUSTOMER_MOBILE = "mobile";
    public static final String CUSTOMER_ADDRESS = "address";
    public static final String CUSTOMER_LANDMARK = "landmark";
    public static final String CREDIT_ENABLED = "creditEnabled";
    public static final String CREDIT_LIMIT = "creditLimit";
    public static final String BALANCE = "balance";
    public static final String GALLONS_HELD = "gallonsHeld";
    public static final String TOTAL_SPENT = "totalSpent";
    public static final String ORDER_COUNT = "orderCount";

    // owners/{email}
    public static final String OWNER_NAME = "name";

    // station/settings
    public static final String STATION_NAME = "name";
    public static final String STATION_PHONE = "phone";
    public static final String HOURS = "hours";
    public static final String OPEN_OVERRIDE = "openOverride";
    public static final String OVERRIDE_DATE = "overrideDate";
    public static final String SLOTS = "slots";
    public static final String DELIVERY_FEE = "deliveryFee";
    public static final String FETCH_FEE = "fetchFee";
    public static final String DEPOSIT = "deposit";
    public static final String DEFAULT_CREDIT_LIMIT = "defaultCreditLimit";
    public static final String REMINDER_TIME = "reminderTime";

    // station/settings.hours.{DAY}
    public static final String DAY_OPEN = "open";
    public static final String DAY_START = "start";
    public static final String DAY_END = "end";
    public static final String DAY_BREAK_START = "breakStart";
    public static final String DAY_BREAK_END = "breakEnd";

    // station/settings.slots[]
    public static final String SLOT_START = "start";
    public static final String SLOT_END = "end";

    private FirestorePaths() {
    }
}
