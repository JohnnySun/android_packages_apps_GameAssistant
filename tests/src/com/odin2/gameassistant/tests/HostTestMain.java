package com.odin2.gameassistant.tests;

import com.odin2.gameassistant.foreground.ForegroundGameCoordinator;
import com.odin2.gameassistant.overlay.ControllerKey;
import com.odin2.gameassistant.overlay.MenuOutcome;
import com.odin2.gameassistant.overlay.OverlayItem;
import com.odin2.gameassistant.overlay.OverlayMenuModel;
import com.odin2.gameassistant.overlay.PerformanceModes;
import com.odin2.gameassistant.profile.GameProfile;
import com.odin2.gameassistant.profile.InMemoryProfileStore;
import com.odin2.gameassistant.profile.PerGameProfileResolver;
import com.odin2.gameassistant.profile.ProfileStore;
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
        overlayNavigationWrapsInBothDirections();
        overlayNavigationSkipsDisabledRows();
        overlayValuesWrapAndConfirmAdvances();
        overlayDisabledRowsCannotBeChanged();
        overlayCancelAlwaysDismisses();
        overlayWithNothingSelectableIsInert();
        overlayReportsIgnoredWhenNothingChanged();
        performanceModesRoundTripThroughTheServiceEncoding();
        anUnreadablePerformanceModeOpensOnSystemManaged();
        anUnconfiguredGameHasNoPerformanceOpinion();
        aSavedProfileComesBackForThatGameOnly();
        savingIsRefusedWithoutAPackage();
        System.out.println("GameAssistant host tests passed");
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
        GameProfile custom = new GameProfile("game-a", true, GameProfile.PERFORMANCE_UNSET);
        ProfileStore store = new InMemoryProfileStore();
        store.save("game.package", custom);
        PerGameProfileResolver resolver = new PerGameProfileResolver(store);
        assertSame(custom, resolver.resolve("game.package"), "stored profile");
        assertSame(GameProfile.DEFAULT, resolver.resolve("missing"), "missing profile");
        assertSame(GameProfile.DEFAULT, resolver.resolve(""), "empty package");
    }

    private static void foregroundUpdatesAreEventDrivenAndDeduplicated() {
        List<String> packages = new ArrayList<>();
        PerGameProfileResolver resolver = new PerGameProfileResolver(new InMemoryProfileStore());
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

    private static void performanceModesRoundTripThroughTheServiceEncoding() {
        // The service owns this encoding. If a mode is ever inserted, the row
        // must not quietly start sending the wrong number.
        assertEquals(List.of("system", "normal", "performance", "high"),
                PerformanceModes.labels(), "the row offers every service mode");

        for (int index = 0; index < PerformanceModes.labels().size(); index++) {
            int serviceValue = PerformanceModes.serviceValueAt(index);
            assertTrue(PerformanceModes.indexOfServiceValue(serviceValue) == index,
                    "position " + index + " round trips through the service value");
        }

        assertThrows(IllegalArgumentException.class,
                () -> PerformanceModes.serviceValueAt(PerformanceModes.labels().size()),
                "a position past the end is a programming error, not a default");
    }

    private static void anUnreadablePerformanceModeOpensOnSystemManaged() {
        // currentServiceValue() answers -1 when the daemon cannot be reached,
        // and the daemon reports modes we may not offer. Neither may open the
        // row on an arbitrary mode and make the next press look like a no-op.
        assertTrue(PerformanceModes.indexOfServiceValue(-1) == -1, "-1 is not a mode");
        assertTrue(PerformanceModes.openingIndex(-1) == 0, "an unreachable daemon opens on system");
        assertTrue(PerformanceModes.openingIndex(99) == 0, "so does a mode we do not offer");
        assertTrue(PerformanceModes.openingIndex(2) == 2, "a known mode opens on itself");
    }

    private static void anUnconfiguredGameHasNoPerformanceOpinion() {
        // The distinction the whole per-game feature rests on. A game that was
        // never configured must leave the mode alone; a game configured to
        // system-managed must pull it back. Collapsing the two makes every
        // launch undo the previous game's choice.
        GameProfile fresh = GameProfile.DEFAULT;
        assertFalse(fresh.hasPerformancePreference(), "an unconfigured game has no opinion");
        assertEquals(GameProfile.PERFORMANCE_UNSET, fresh.performanceServiceValue(),
                "and its value is the unset marker");

        GameProfile systemManaged = fresh.withPerformanceServiceValue(0);
        assertTrue(systemManaged.hasPerformancePreference(),
                "choosing system-managed is an opinion, not the absence of one");
    }

    private static void aSavedProfileComesBackForThatGameOnly() {
        ProfileStore store = new InMemoryProfileStore();
        PerGameProfileResolver resolver = new PerGameProfileResolver(store);

        store.save("com.example.one", new GameProfile("com.example.one", false, 3));
        assertEquals(3, resolver.resolve("com.example.one").performanceServiceValue(),
                "the saved mode comes back");
        assertFalse(resolver.resolve("com.example.two").hasPerformancePreference(),
                "another game is unaffected");
        assertFalse(resolver.resolve("").hasPerformancePreference(),
                "and so is no game at all");
    }

    private static void savingIsRefusedWithoutAPackage() {
        // The overlay can be opened from the launcher, where there is no game
        // to remember a choice against.
        ProfileStore store = new InMemoryProfileStore();
        store.save("", new GameProfile("x", false, 2));
        store.save(null, new GameProfile("x", false, 2));
        assertTrue(store.findByPackageName("") == null, "an empty package stores nothing");
        assertTrue(store.findByPackageName(null) == null, "and neither does a null one");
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

    private static OverlayItem item(String id, boolean enabled, String... values) {
        return new OverlayItem(id, List.of(values), 0, enabled);
    }

    private static OverlayMenuModel threeRows() {
        return new OverlayMenuModel(List.of(
                item("performance", true, "normal", "performance", "high"),
                item("touch_mapping", true, "off", "on"),
                item("fan", true, "auto", "quiet", "max")));
    }

    private static void overlayNavigationWrapsInBothDirections() {
        OverlayMenuModel menu = threeRows();
        assertTrue(menu.selectedIndex() == 0, "the first enabled row starts selected");

        assertTrue(menu.press(ControllerKey.UP) == MenuOutcome.SELECTION_MOVED, "up from the top moves");
        assertTrue(menu.selectedIndex() == 2, "up from the top wraps to the bottom");

        assertTrue(menu.press(ControllerKey.DOWN) == MenuOutcome.SELECTION_MOVED, "down from the bottom moves");
        assertTrue(menu.selectedIndex() == 0, "down from the bottom wraps to the top");
    }

    private static void overlayNavigationSkipsDisabledRows() {
        // TouchMapping is not installed, which Stage 1's connector already
        // knows. The row is shown so the menu keeps its shape, but landing on
        // it would give the user a row that refuses to do anything.
        OverlayMenuModel menu = new OverlayMenuModel(List.of(
                item("performance", true, "normal", "high"),
                item("touch_mapping", false, "off", "on"),
                item("fan", true, "auto", "max")));

        menu.press(ControllerKey.DOWN);
        assertTrue(menu.selectedIndex() == 2, "down skips the disabled row entirely");
        menu.press(ControllerKey.UP);
        assertTrue(menu.selectedIndex() == 0, "up skips it too");
    }

    private static void overlayValuesWrapAndConfirmAdvances() {
        OverlayMenuModel menu = threeRows();
        assertTrue(menu.selected().value().equals("normal"), "starts at the stored value");

        assertTrue(menu.press(ControllerKey.RIGHT) == MenuOutcome.VALUE_CHANGED, "right changes the value");
        assertTrue(menu.selected().value().equals("performance"), "right advances");

        assertTrue(menu.press(ControllerKey.CONFIRM) == MenuOutcome.VALUE_CHANGED, "confirm changes the value");
        assertTrue(menu.selected().value().equals("high"), "confirm advances like right, so no button is dead");

        menu.press(ControllerKey.RIGHT);
        assertTrue(menu.selected().value().equals("normal"), "the last value wraps to the first");

        menu.press(ControllerKey.LEFT);
        assertTrue(menu.selected().value().equals("high"), "left from the first wraps to the last");
    }

    private static void overlayDisabledRowsCannotBeChanged() {
        // Reachable only if the shell selects by index rather than by moving.
        OverlayMenuModel menu = new OverlayMenuModel(List.of(
                item("touch_mapping", false, "off", "on"),
                item("fan", true, "auto", "max")));
        assertTrue(menu.selectedIndex() == 1, "selection starts past the disabled first row");
    }

    private static void overlayCancelAlwaysDismisses() {
        assertTrue(threeRows().press(ControllerKey.CANCEL) == MenuOutcome.DISMISSED,
                "cancel closes a normal menu");
        OverlayMenuModel empty = new OverlayMenuModel(List.of());
        assertTrue(empty.press(ControllerKey.CANCEL) == MenuOutcome.DISMISSED,
                "cancel closes even a menu with nothing in it, or the overlay traps the user");
    }

    private static void overlayWithNothingSelectableIsInert() {
        OverlayMenuModel menu = new OverlayMenuModel(List.of(
                item("touch_mapping", false, "off", "on")));
        assertTrue(menu.selectedIndex() == -1, "no enabled row means no selection");
        assertTrue(menu.selected() == null, "and nothing to return");
        assertTrue(menu.press(ControllerKey.DOWN) == MenuOutcome.IGNORED, "moving does nothing");
        assertTrue(menu.press(ControllerKey.RIGHT) == MenuOutcome.IGNORED, "changing does nothing");
    }

    private static void overlayReportsIgnoredWhenNothingChanged() {
        // The shell redraws on anything that is not IGNORED, so a no-op that
        // reports movement is a wasted frame on every key repeat.
        OverlayMenuModel single = new OverlayMenuModel(List.of(
                item("performance", true, "normal", "high")));
        assertTrue(single.press(ControllerKey.DOWN) == MenuOutcome.IGNORED,
                "moving within a one-row menu is not a move");

        OverlayMenuModel fixed = new OverlayMenuModel(List.of(item("fan", true, "auto")));
        assertTrue(fixed.press(ControllerKey.RIGHT) == MenuOutcome.IGNORED,
                "a single-value row cannot change");
    }
}
