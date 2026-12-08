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

    /** Orders and counter sales collection. */
    public static final String ORDERS = "orders";
    /** Credit (utang) ledger collection. */
    public static final String CREDIT_LEDGER = "creditLedger";
    /** Borrowed-gallon ledger collection (lend and return entries). */
    public static final String CONTAINER_LEDGER = "containerLedger";
    /** Sub-collection of a buyer's in-app notifications under {@code users/{uid}}. */
    public static final String NOTIFICATIONS = "notifications";
    /** Repeating-order schedules collection; document id is auto. */
    public static final String SCHEDULES = "schedules";
    /** Owner expenses collection (Stage 8); document id is auto. */
    public static final String EXPENSES = "expenses";
    /** Maintenance tasks collection (Stage 8); preset tasks have fixed ids. */
    public static final String MAINTENANCE = "maintenance";
    /** The order number counter document id inside {@link #STATION}. */
    public static final String COUNTERS_DOC = "counters";

    // station/counters
    public static final String NEXT_ORDER_NUMBER = "nextOrderNumber";

    // orders/{id}
    public static final String NUMBER = "number";
    public static final String NUMBER_PENDING = "numberPending";
    public static final String CHANNEL = "channel";
    public static final String FULFILMENT = "fulfilment";
    public static final String STATUS = "status";
    public static final String PAYMENT_STATUS = "paymentStatus";
    public static final String PAYMENT_METHOD = "paymentMethod";
    public static final String PAYMENT_REF = "paymentRef";
    public static final String IS_DEMO_PAYMENT = "isDemoPayment";
    public static final String CASH_RECEIVED = "cashReceived";
    public static final String CHANGE = "change";
    public static final String LINES = "lines";
    public static final String SUBTOTAL = "subtotal";
    public static final String TOTAL = "total";
    public static final String CUSTOMER_ID = "customerId";
    public static final String CUSTOMER_DISPLAY_NAME = "customerName";
    public static final String VOID_REASON = "voidReason";
    public static final String VOID_NOTE = "voidNote";
    public static final String VOIDED_AT = "voidedAt";
    public static final String STATUS_HISTORY = "statusHistory";
    public static final String STOCK_USED = "stockUsed";
    /** Order field (Stage 8): when the sale was completed; reports query by it. */
    public static final String COMPLETED_AT = "completedAt";
    /** Server time of an order's latest event (Stage 8d); the push worker's cursor field. */
    public static final String EVENT_AT = "eventAt";
    // orders/{id}, app orders only
    public static final String BUYER_UID = "buyerUid";
    /** Order field: the schedule that created a SCHEDULE order. */
    public static final String SCHEDULE_ID = "scheduleId";
    public static final String DELIVERY_FEE_PAID = "deliveryFee";
    public static final String FETCH_FEE_PAID = "fetchFee";
    public static final String DEPOSIT_PAID = "deposit";
    public static final String BORROWED_GALLONS = "borrowedGallons";
    public static final String SLOT_START_AT = "slotStart";
    public static final String SLOT_END_AT = "slotEnd";
    public static final String DELIVERY_ADDRESS = "address";
    public static final String CANCELLED_AT = "cancelledAt";
    // orders/{id}, Stage 5 (owner handling)
    public static final String DECLINE_REASON = "declineReason";
    public static final String DECLINE_NOTE = "declineNote";
    public static final String RIDER_NOTE = "riderNote";
    /** station/counters: id of the app order that last moved the counter (buyer transactions). */
    public static final String LAST_ORDER_ID = "lastOrderId";

    // orders/{id}.lines[]
    public static final String LINE_KIND = "kind";
    public static final String LINE_REF_ID = "refId";
    public static final String LINE_NAME = "name";
    public static final String LINE_QTY = "qty";
    public static final String LINE_UNIT_PRICE = "unitPrice";

    // statusHistory[]
    public static final String HISTORY_STATUS = "status";
    public static final String HISTORY_AT = "at";

    // creditLedger/{id}
    public static final String LEDGER_AMOUNT = "amount";
    public static final String LEDGER_ORDER_ID = "orderId";
    public static final String LEDGER_ADJUST_REASON = "adjustReason";

    // containerLedger/{id}
    public static final String CONTAINER_QTY = "qty";
    public static final String CONTAINER_DEPOSIT = "deposit";

    // users/{uid}/notifications/{id}
    public static final String NOTICE_TITLE = "title";
    public static final String NOTICE_BODY = "body";
    public static final String NOTICE_ORDER_ID = "orderId";
    public static final String NOTICE_READ = "read";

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
    /** users/{uid}.notificationPrefs: the mirror of the in-app switches (Stage 8d). */
    public static final String NOTIFICATION_PREFS = "notificationPrefs";
    public static final String PREFS_MASTER = "master";
    public static final String PREFS_TYPES = "types";
    public static final String PREFS_EMAIL = "email";

    // users/{uid}/devices/{deviceId} (Stage 8d)
    public static final String DEVICES = "devices";
    public static final String DEVICE_TOKEN = "token";
    public static final String DEVICE_PLATFORM = "platform";
    public static final String DEVICE_ROLE = "role";
    public static final String DEVICE_APP_VERSION = "appVersion";
    public static final String PLATFORM_ANDROID = "android";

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
    // customers/{id}, Stage 7
    public static final String DEPOSIT_HELD = "depositHeld";
    public static final String OWING_SINCE = "owingSince";
    public static final String UTANG_CLOSED_AT = "utangClosedAt";
    public static final String LINKED_INTO = "linkedInto";
    /** Customer field: id of the creditLedger entry that explains the last balance change. */
    public static final String LAST_LEDGER_ID = "lastLedgerId";
    /** Customer field: id of the containerLedger entry that explains the last gallons/deposit change. */
    public static final String LAST_CONTAINER_ID = "lastContainerId";
    public static final String TOTAL_SPENT = "totalSpent";
    public static final String ORDER_COUNT = "orderCount";

    // schedules/{id}
    public static final String SCHEDULE_ITEMS = "items";
    public static final String SCHEDULE_WATER_TYPE_ID = "waterTypeId";
    public static final String SCHEDULE_SLOT = "slot";
    public static final String SCHEDULE_DAYS = "daysOfWeek";
    public static final String SCHEDULE_INTERVAL_WEEKS = "intervalWeeks";
    public static final String SCHEDULE_START_DATE = "startDate";
    public static final String SCHEDULE_SKIP_DATE = "skipDate";
    /** Prefix of the fixed id of a "your delivery was skipped" inbox note. */
    public static final String SKIP_NOTICE_PREFIX = "skip_";

    // expenses/{id} (Stage 8); also uses NOTE, CREATED_AT and UPDATED_AT
    /** Expense field: the day, text yyyy-MM-dd (Manila). */
    public static final String EXPENSE_DATE = "date";
    /** Expense field: the category, upper-case enum name. */
    public static final String EXPENSE_CATEGORY = "category";
    /** Expense field: the amount in centavos. */
    public static final String EXPENSE_AMOUNT = "amount";

    // maintenance/{id} (Stage 8); also uses NAME, NOTE, CREATED_AT and UPDATED_AT
    /** Maintenance field: days between two times the task is done. */
    public static final String MAINTENANCE_INTERVAL_DAYS = "intervalDays";
    /** Maintenance field: the day it was last done, text yyyy-MM-dd, null when never. */
    public static final String MAINTENANCE_LAST_DONE = "lastDone";
    /** Maintenance field: the day it is next due, text yyyy-MM-dd. */
    public static final String MAINTENANCE_NEXT_DUE = "nextDue";
    /** Fixed id of the starting filter-change task. */
    public static final String PRESET_FILTER_ID = "preset_filter";
    /** Fixed id of the starting sanitation task. */
    public static final String PRESET_SANITATION_ID = "preset_sanitation";
    /** Fixed id of the starting UV lamp task. */
    public static final String PRESET_UV_ID = "preset_uv";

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
