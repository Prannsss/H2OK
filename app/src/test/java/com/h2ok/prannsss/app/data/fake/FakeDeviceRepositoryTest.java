package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.DeviceRegistration;
import com.h2ok.prannsss.app.domain.model.Role;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** The fake device repository behaves like the Firestore one: replace on register, delete on unregister. */
public class FakeDeviceRepositoryTest {

    private final FakeDeviceRepository repo = new FakeDeviceRepository();
    private final List<Result<Void>> results = new ArrayList<>();

    private static DeviceRegistration reg(String token) {
        return DeviceRegistration.of("u1", "dev-1", token, Role.BUYER, "0.1.0");
    }

    @Test
    public void registeringTwiceKeepsOneDocumentWithTheNewestToken() {
        repo.register(reg("t1"), results::add);
        repo.register(reg("t2"), results::add);

        assertEquals(1, repo.size());
        assertEquals("t2", repo.get("u1", "dev-1").getToken());
        assertTrue(results.get(0).isSuccess() && results.get(1).isSuccess());
        assertEquals(2, repo.getRegisterCalls().size());
    }

    @Test
    public void unregisterRemovesTheSignedInUsersDevice() {
        repo.register(reg("t1"), results::add);
        repo.setSignedInUid("u1");

        repo.unregister("dev-1", results::add);

        assertNull(repo.get("u1", "dev-1"));
        assertEquals(List.of("dev-1"), repo.getUnregisterCalls());
        assertTrue(results.get(1).isSuccess());
    }

    @Test
    public void unregisterNeedsASignedInUser() {
        repo.unregister("dev-1", results::add);

        assertFalse(results.get(0).isSuccess());
        assertEquals(AppError.Kind.NOT_SIGNED_IN, results.get(0).getError().getKind());
    }

    @Test
    public void aFailureIsReportedAndNothingIsStored() {
        repo.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));

        repo.register(reg("t1"), results::add);

        assertFalse(results.get(0).isSuccess());
        assertEquals(0, repo.size());
    }
}
