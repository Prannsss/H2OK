package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.ui.buyer.order.DelayedExecutor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fakes shared by the push tests. */
final class PushFakes {

    private PushFakes() {
    }

    /** A token source that answers at once, or only when told to. */
    static final class FakeTokenSource implements PushTokenSource {
        String token = "token-1";
        boolean fail;
        boolean holdFetch;
        int fetchCount;
        int deleteCount;
        Callback<String> held;
        /** Calls recorded in order, to check "unregister, then delete". */
        final List<String> log;

        FakeTokenSource(List<String> log) {
            this.log = log;
        }

        @Override
        public void fetch(@NonNull Callback<String> callback) {
            fetchCount++;
            if (holdFetch) {
                held = callback;
            } else if (fail) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "no token")));
            } else {
                callback.onResult(Result.success(token));
            }
        }

        @Override
        public void delete(@NonNull Callback<Void> callback) {
            deleteCount++;
            log.add("deleteToken");
            callback.onResult(Result.success(null));
        }
    }

    /** A role source that answers at once with a fixed role (or fails when the role is null). */
    static final class FakeRoleSource implements PushRoleSource {
        Role role = Role.BUYER;
        int resolveCount;

        @Override
        public void resolve(@NonNull String uid, @NonNull Callback<Role> callback) {
            resolveCount++;
            if (role == null) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "no profile")));
            } else {
                callback.onResult(Result.success(role));
            }
        }
    }

    /** A registration store in memory. */
    static final class MemoryStore implements PushRegistrationStore {
        String registered;
        final Map<String, Role> roles = new HashMap<>();
        int clearCount;

        private static String key(String uid, String token, Role role, String version) {
            return uid + "|" + token + "|" + role + "|" + version;
        }

        @Override
        public boolean isRegistered(@NonNull String uid, @NonNull String token, @NonNull Role role,
                @NonNull String appVersion) {
            return key(uid, token, role, appVersion).equals(registered);
        }

        @Override
        public void markRegistered(@NonNull String uid, @NonNull String token, @NonNull Role role,
                @NonNull String appVersion) {
            registered = key(uid, token, role, appVersion);
        }

        @Nullable
        @Override
        public Role getRole(@NonNull String uid) {
            return roles.get(uid);
        }

        @Override
        public void saveRole(@NonNull String uid, @NonNull Role role) {
            roles.put(uid, role);
        }

        @Override
        public void clear() {
            clearCount++;
            registered = null;
            roles.clear();
        }
    }

    /** A delayed executor that runs tasks only when told to. */
    static final class ManualExecutor implements DelayedExecutor {
        final List<Runnable> tasks = new ArrayList<>();

        @NonNull
        @Override
        public Cancellable postDelayed(@NonNull Runnable task, long delayMillis) {
            tasks.add(task);
            return () -> tasks.remove(task);
        }

        void runAll() {
            for (Runnable task : new ArrayList<>(tasks)) {
                tasks.remove(task);
                task.run();
            }
        }
    }

    /** Records what the tracker sink was asked to do. */
    static final class RecordingTrackerSink implements TrackerSink {
        final List<String> events = new ArrayList<>();
        final List<String> titles = new ArrayList<>();
        final List<Integer> steps = new ArrayList<>();
        final List<Boolean> finishedFlags = new ArrayList<>();

        @Override
        public void show(@NonNull String orderId, @NonNull String title, @NonNull String body, int step,
                int totalSteps, boolean finished) {
            events.add("show:" + orderId);
            titles.add(title);
            steps.add(step);
            finishedFlags.add(finished);
        }

        @Override
        public void cancel(@NonNull String orderId) {
            events.add("cancel:" + orderId);
        }
    }

    /** Records alerts. */
    static final class RecordingAlerts implements AlertSink {
        final List<AlertMessage> posted = new ArrayList<>();

        @Override
        public void post(@NonNull AlertMessage message) {
            posted.add(message);
        }
    }

    /** Short, predictable words. */
    static final class PlainTexts implements PushTexts {
        @NonNull
        @Override
        public String trackerTitle(@NonNull OrderTrackerPlan.Label label, @Nullable String orderNumber) {
            return label + (orderNumber == null ? "" : " - " + orderNumber);
        }

        @NonNull
        @Override
        public String trackerBody(@NonNull OrderTrackerPlan.Label label) {
            return "body " + label;
        }

        @NonNull
        @Override
        public String fallbackTitle(@NonNull PushKind kind, @Nullable String orderNumber) {
            return "fallback " + kind + " " + orderNumber;
        }

        @NonNull
        @Override
        public String fallbackBody(@NonNull PushKind kind) {
            return "fallback body " + kind;
        }
    }
}
