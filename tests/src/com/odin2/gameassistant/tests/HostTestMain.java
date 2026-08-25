package com.odin2.gameassistant.tests;

import com.odin2.gameassistant.foreground.ForegroundGameCoordinator;
import com.odin2.gameassistant.profile.GameProfile;
import com.odin2.gameassistant.profile.PerGameProfileResolver;
import com.odin2.gameassistant.runtime.ReceiverLifecycle;
import com.odin2.gameassistant.touchmapping.ReconnectBackoff;
import com.odin2.gameassistant.touchmapping.TouchMappingConnectionController;
import java.util.ArrayList;
import java.util.List;

public final class HostTestMain {
    private HostTestMain() {}

    public static void main(String[] args) {
        receiverRegistrationIsExplicitSymmetricAndIdempotent();
        failedReceiverRegistrationDoesNotPoisonLifecycle();
        profilesResolveWithoutLegacyDatabaseAssumptions();
        foregroundUpdatesAreEventDrivenAndDeduplicated();
        reconnectBackoffIsBoundedAndResettable();
        touchMappingConnectionHasOneRetryAndCancelsOnStop();
        touchMappingConnectionGivesUpOnAnAbsentComponent();
        System.out.println("GameAssistant Stage 1 host tests passed");
    }

    private static void receiverRegistrationIsExplicitSymmetricAndIdempotent() {
        FakeRegistrar registrar = new FakeRegistrar();
        ReceiverLifecycle lifecycle = new ReceiverLifecycle(registrar);
        lifecycle.start(ReceiverLifecycle.Visibility.NOT_EXPORTED);
        lifecycle.start(ReceiverLifecycle.Visibility.NOT_EXPORTED);
        assertEquals(1, registrar.registerCount, "receiver register count");
        assertEquals(
                ReceiverLifecycle.Visibility.NOT_EXPORTED,
                registrar.visibility,
                "receiver visibility");
        lifecycle.stop();
        lifecycle.stop();
        assertEquals(1, registrar.unregisterCount, "receiver unregister count");
        assertFalse(lifecycle.isRegistered(), "receiver must be stopped");
    }

    private static void failedReceiverRegistrationDoesNotPoisonLifecycle() {
        FakeRegistrar registrar = new FakeRegistrar();
        registrar.failNextRegister = true;
        ReceiverLifecycle lifecycle = new ReceiverLifecycle(registrar);
        assertThrows(
                IllegalStateException.class,
                () -> lifecycle.start(ReceiverLifecycle.Visibility.NOT_EXPORTED),
                "first receiver registration");
        assertFalse(lifecycle.isRegistered(), "failed registration must remain stopped");
        lifecycle.start(ReceiverLifecycle.Visibility.NOT_EXPORTED);
        assertTrue(lifecycle.isRegistered(), "second registration must succeed");
    }

    private static void profilesResolveWithoutLegacyDatabaseAssumptions() {
        GameProfile custom = new GameProfile("game-a", true);
        PerGameProfileResolver resolver = new PerGameProfileResolver(
                packageName -> "game.package".equals(packageName) ? custom : null);
        assertSame(custom, resolver.resolve("game.package"), "stored profile");
        assertSame(GameProfile.DEFAULT, resolver.resolve("missing"), "missing profile");
        assertSame(GameProfile.DEFAULT, resolver.resolve(""), "empty package");
    }

    private static void foregroundUpdatesAreEventDrivenAndDeduplicated() {
        List<String> packages = new ArrayList<>();
        PerGameProfileResolver resolver = new PerGameProfileResolver(packageName -> null);
        ForegroundGameCoordinator coordinator = new ForegroundGameCoordinator(
                resolver, (packageName, profile) -> packages.add(packageName));
        coordinator.onForegroundPackageChanged("game.one");
        coordinator.onForegroundPackageChanged("game.one");
        coordinator.onForegroundPackageChanged("game.two");
        assertEquals(List.of("game.one", "game.two"), packages, "foreground events");
    }

    private static void reconnectBackoffIsBoundedAndResettable() {
        ReconnectBackoff backoff = new ReconnectBackoff(1_000, 4_000);
        assertEquals(1_000L, backoff.takeNextDelayMillis(), "first delay");
        assertEquals(2_000L, backoff.takeNextDelayMillis(), "second delay");
        assertEquals(4_000L, backoff.takeNextDelayMillis(), "third delay");
        assertEquals(4_000L, backoff.takeNextDelayMillis(), "bounded delay");
        backoff.reset();
        assertEquals(1_000L, backoff.takeNextDelayMillis(), "reset delay");
    }

    /**
     * The stock TouchMapping app is not shipped by this port, so its component
     * is absent rather than temporarily unreachable. Retrying it on a timer
     * forever costs a bind attempt a minute and can never succeed.
     */
    private static void touchMappingConnectionGivesUpOnAnAbsentComponent() {
        FakeConnector connector = new FakeConnector();
        FakeScheduler scheduler = new FakeScheduler();
        TouchMappingConnectionController controller = new TouchMappingConnectionController(
                connector, scheduler, new ReconnectBackoff(1_000, 8_000));
        connector.available = false;

        controller.start();
        assertEquals(0, connector.bindCount, "an absent component is never bound");
        assertEquals(0, scheduler.scheduleCount, "an absent component schedules no retry");
        assertTrue(!controller.isConnected(), "an absent component is not connected");

        // A component that is merely unreachable still retries, as before.
        FakeConnector present = new FakeConnector();
        FakeScheduler presentScheduler = new FakeScheduler();
        TouchMappingConnectionController retrying = new TouchMappingConnectionController(
                present, presentScheduler, new ReconnectBackoff(1_000, 8_000));
        retrying.start();
        assertEquals(1, present.bindCount, "a present component is bound");
        assertEquals(1, presentScheduler.scheduleCount, "a failed bind still retries");
        retrying.stop();
    }

    private static void touchMappingConnectionHasOneRetryAndCancelsOnStop() {
        FakeConnector connector = new FakeConnector();
        FakeScheduler scheduler = new FakeScheduler();
        TouchMappingConnectionController controller = new TouchMappingConnectionController(
                connector, scheduler, new ReconnectBackoff(1_000, 8_000));

        controller.start();
        assertEquals(1, connector.bindCount, "initial bind");
        assertEquals(1, scheduler.scheduleCount, "initial retry");
        connector.disconnect();
        assertEquals(1, scheduler.scheduleCount, "one pending retry");

        connector.bindResult = true;
        scheduler.runPending();
        assertEquals(2, connector.bindCount, "retry bind");
        connector.connect();
        assertTrue(controller.isConnected(), "connected state");

        connector.disconnect();
        assertEquals(2, scheduler.scheduleCount, "death retry");
        assertEquals(1, connector.unbindCount, "death unbinds stale connection");
        connector.disconnect();
        assertEquals(2, scheduler.scheduleCount, "duplicate death has no second retry");
        assertEquals(1, connector.unbindCount, "duplicate death has no second unbind");
        controller.stop();
        assertEquals(1, scheduler.cancelCount, "stop cancels retry");
        assertEquals(1, connector.unbindCount, "stop does not re-unbind disconnected service");
        assertFalse(controller.isConnected(), "stopped state");
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean value, String message) {
        assertTrue(!value, message);
    }

    private static void assertSame(Object expected, Object actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected same instance");
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    message + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertThrows(
            Class<? extends Throwable> expected, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable throwable) {
            if (expected.isInstance(throwable)) {
                return;
            }
            throw new AssertionError(message + ": unexpected exception", throwable);
        }
        throw new AssertionError(message + ": expected exception " + expected.getName());
    }

    private static final class FakeRegistrar implements ReceiverLifecycle.Registrar {
        int registerCount;
        int unregisterCount;
        boolean failNextRegister;
        ReceiverLifecycle.Visibility visibility;

        @Override
        public void register(ReceiverLifecycle.Visibility newVisibility) {
            registerCount++;
            if (failNextRegister) {
                failNextRegister = false;
                throw new IllegalStateException("expected registration failure");
            }
            visibility = newVisibility;
        }

        @Override
        public void unregister() {
            unregisterCount++;
        }
    }

    private static final class FakeConnector
            implements TouchMappingConnectionController.Connector {
        int bindCount;
        int unbindCount;
        boolean bindResult;
        boolean available = true;
        TouchMappingConnectionController.Callback callback;

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public boolean bind(TouchMappingConnectionController.Callback newCallback) {
            bindCount++;
            callback = newCallback;
            return bindResult;
        }

        @Override
        public void unbind() {
            unbindCount++;
        }

        void connect() {
            callback.onConnected();
        }

        void disconnect() {
            callback.onDisconnected();
        }
    }

    private static final class FakeScheduler
            implements TouchMappingConnectionController.Scheduler {
        int scheduleCount;
        int cancelCount;
        Runnable pending;

        @Override
        public TouchMappingConnectionController.Cancellable schedule(
                long delayMillis, Runnable action) {
            if (delayMillis <= 0 || pending != null) {
                throw new AssertionError("invalid or duplicate retry");
            }
            scheduleCount++;
            pending = action;
            return () -> {
                cancelCount++;
                pending = null;
            };
        }

        void runPending() {
            Runnable action = pending;
            pending = null;
            action.run();
        }
    }
}
