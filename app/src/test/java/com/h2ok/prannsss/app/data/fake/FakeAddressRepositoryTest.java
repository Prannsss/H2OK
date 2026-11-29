package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.model.Address;

import org.junit.Rule;
import org.junit.Test;

import java.util.List;

public class FakeAddressRepositoryTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private final FakeAddressRepository repo = new FakeAddressRepository();

    private static Address address(String line) {
        return Address.builder().line(line).barangay("B").city("C").build();
    }

    private List<Address> list() {
        return repo.observeAddresses("u").getValue().getValue();
    }

    private long defaults() {
        return list().stream().filter(Address::isDefault).count();
    }

    @Test
    public void firstAddressBecomesDefault() {
        repo.save("u", address("A"), r -> { });
        assertEquals(1, defaults());
    }

    @Test
    public void savingNewDefaultReplacesOld() {
        repo.save("u", address("A"), r -> { });
        repo.save("u", address("B").withDefault(true), r -> { });
        assertEquals(1, defaults());
        assertEquals("B", list().get(0).getLine());
    }

    @Test
    public void deletingDefaultPromotesOldest() {
        repo.save("u", address("A"), r -> { });
        repo.save("u", address("B"), r -> { });
        repo.save("u", address("C"), r -> { });
        repo.delete("u", list().get(0).getId(), r -> { });
        assertEquals(2, list().size());
        assertEquals(1, defaults());
        assertEquals("B", list().get(0).getLine());
    }

    @Test
    public void setDefaultKeepsExactlyOne() {
        repo.save("u", address("A"), r -> { });
        repo.save("u", address("B"), r -> { });
        String bId = list().get(1).getId();
        repo.setDefault("u", bId, r -> { });
        assertEquals(1, defaults());
        assertEquals(bId, list().get(0).getId());
    }

    @Test
    public void setDefaultUnknownIdFails() {
        boolean[] ok = {true};
        repo.setDefault("u", "nope", r -> ok[0] = r.isSuccess());
        assertFalse(ok[0]);
    }

    @Test
    public void failureIsReported() {
        repo.setFailure(AppError.of(AppError.Kind.NETWORK, "off"));
        boolean[] failed = {false};
        repo.save("u", address("A"), r -> failed[0] = !r.isSuccess());
        assertTrue(failed[0]);
    }
}
