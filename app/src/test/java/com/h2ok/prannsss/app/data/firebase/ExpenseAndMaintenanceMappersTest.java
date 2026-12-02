package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class ExpenseAndMaintenanceMappersTest {

    private static final Instant T0 = Instant.parse("2026-12-01T01:02:03Z");
    private static final Instant T1 = Instant.parse("2026-12-02T04:05:06Z");

    private static Expense.Builder expense() {
        return new Expense.Builder().id("e1").date(LocalDate.of(2026, 12, 1))
                .category(ExpenseCategory.ELECTRICITY).amountCentavos(250_000L).note("Meralco")
                .createdAt(T0).updatedAt(T1);
    }

    private static MaintenanceTask.Builder task() {
        return new MaintenanceTask.Builder().id("t1").name("Filter change").intervalDays(30)
                .lastDone(LocalDate.of(2026, 11, 1)).nextDue(LocalDate.of(2026, 12, 1)).note("Sediment")
                .createdAt(T0).updatedAt(T1);
    }

    // ---------------------------------------------------------------- expenses

    @Test
    public void expenseWritesExactlyTheSixFields() {
        Map<String, Object> map = ExpenseMapper.toMap(expense().build());

        assertEquals(Set.of("date", "category", "amount", "note", "createdAt", "updatedAt"), map.keySet());
        assertEquals("2026-12-01", map.get("date"));
        assertEquals("ELECTRICITY", map.get("category"));
        assertEquals(250_000L, map.get("amount"));
        assertEquals("Meralco", map.get("note"));
        assertEquals(new Timestamp(T0.getEpochSecond(), 0), map.get("createdAt"));
        assertEquals(new Timestamp(T1.getEpochSecond(), 0), map.get("updatedAt"));
    }

    @Test
    public void expenseRoundTrips() {
        Expense original = expense().build();
        assertEquals(original, ExpenseMapper.fromMap("e1", ExpenseMapper.toMap(original)));
    }

    @Test
    public void expenseWithoutNoteStoresNullAndReadsBackNull() {
        Expense original = expense().note(null).category(ExpenseCategory.RENT).build();
        Map<String, Object> map = ExpenseMapper.toMap(original);

        assertTrue(map.containsKey("note"));
        assertNull(map.get("note"));
        Expense back = ExpenseMapper.fromMap("e1", map);
        assertNull(back.getNote());
        assertEquals(original, back);
    }

    @Test
    public void expenseEditFieldsLeaveOutCreatedAt() {
        Map<String, Object> map = ExpenseMapper.editableMap(expense().build());

        assertEquals(Set.of("date", "category", "amount", "note", "updatedAt"), map.keySet());
    }

    @Test
    public void everyManualCategoryRoundTrips() {
        for (ExpenseCategory category : ExpenseCategory.values()) {
            Expense original = expense().category(category).build();
            assertEquals(original, ExpenseMapper.fromMap("e1", ExpenseMapper.toMap(original)));
        }
    }

    @Test
    public void badExpenseDataIsRejected() {
        Map<String, Object> good = ExpenseMapper.toMap(expense().build());

        Map<String, Object> badDate = new HashMap<>(good);
        badDate.put("date", "01/12/2026");
        assertThrows(IllegalArgumentException.class, () -> ExpenseMapper.fromMap("e1", badDate));

        Map<String, Object> badCategory = new HashMap<>(good);
        badCategory.put("category", "FOOD");
        assertThrows(IllegalArgumentException.class, () -> ExpenseMapper.fromMap("e1", badCategory));

        Map<String, Object> noAmount = new HashMap<>(good);
        noAmount.remove("amount");
        assertThrows(IllegalArgumentException.class, () -> ExpenseMapper.fromMap("e1", noAmount));

        Map<String, Object> zeroAmount = new HashMap<>(good);
        zeroAmount.put("amount", 0L);
        assertThrows(IllegalArgumentException.class, () -> ExpenseMapper.fromMap("e1", zeroAmount));

        Map<String, Object> noTime = new HashMap<>(good);
        noTime.remove("createdAt");
        assertThrows(IllegalArgumentException.class, () -> ExpenseMapper.fromMap("e1", noTime));
    }

    // ---------------------------------------------------------------- maintenance

    @Test
    public void taskWritesExactlyTheSevenFields() {
        Map<String, Object> map = MaintenanceTaskMapper.toMap(task().build());

        assertEquals(Set.of("name", "intervalDays", "lastDone", "nextDue", "note", "createdAt", "updatedAt"),
                map.keySet());
        assertEquals("Filter change", map.get("name"));
        assertEquals(30L, map.get("intervalDays"));
        assertEquals("2026-11-01", map.get("lastDone"));
        assertEquals("2026-12-01", map.get("nextDue"));
        assertEquals("Sediment", map.get("note"));
    }

    @Test
    public void taskRoundTrips() {
        MaintenanceTask original = task().build();
        assertEquals(original, MaintenanceTaskMapper.fromMap("t1", MaintenanceTaskMapper.toMap(original)));
    }

    @Test
    public void neverDoneTaskWithoutNoteStoresNullsAndReadsBack() {
        MaintenanceTask original = task().lastDone(null).note(null).build();
        Map<String, Object> map = MaintenanceTaskMapper.toMap(original);

        assertTrue(map.containsKey("lastDone"));
        assertNull(map.get("lastDone"));
        assertTrue(map.containsKey("note"));
        assertNull(map.get("note"));
        MaintenanceTask back = MaintenanceTaskMapper.fromMap("t1", map);
        assertNull(back.getLastDone());
        assertNull(back.getNote());
        assertEquals(original, back);
    }

    @Test
    public void taskEditFieldsLeaveOutCreatedAt() {
        Map<String, Object> map = MaintenanceTaskMapper.editableMap(task().build());

        assertEquals(Set.of("name", "intervalDays", "lastDone", "nextDue", "note", "updatedAt"), map.keySet());
    }

    @Test
    public void badTaskDataIsRejected() {
        Map<String, Object> good = MaintenanceTaskMapper.toMap(task().build());

        Map<String, Object> badDue = new HashMap<>(good);
        badDue.put("nextDue", "soon");
        assertThrows(IllegalArgumentException.class, () -> MaintenanceTaskMapper.fromMap("t1", badDue));

        Map<String, Object> noDue = new HashMap<>(good);
        noDue.remove("nextDue");
        assertThrows(IllegalArgumentException.class, () -> MaintenanceTaskMapper.fromMap("t1", noDue));

        Map<String, Object> badInterval = new HashMap<>(good);
        badInterval.put("intervalDays", 366L);
        assertThrows(IllegalArgumentException.class, () -> MaintenanceTaskMapper.fromMap("t1", badInterval));

        Map<String, Object> badLastDone = new HashMap<>(good);
        badLastDone.put("lastDone", "yesterday");
        assertThrows(IllegalArgumentException.class, () -> MaintenanceTaskMapper.fromMap("t1", badLastDone));
    }
}
