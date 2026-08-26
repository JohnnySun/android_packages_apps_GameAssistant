package com.odin2.gameassistant.overlay;

/**
 * What the overlay needs from the performance daemon, and nothing else.
 *
 * <p>Narrow on purpose: the overlay does not care about binder, death
 * recipients or result codes, and keeping those on the far side of this
 * interface is what lets the menu be built and tested without Android.
 */
public interface PerformanceGateway {
    /** The mode the daemon reports, or -1 if it cannot be reached. */
    int currentServiceValue();

    /** Returns whether the daemon accepted the change. */
    boolean applyServiceValue(int serviceValue);
}
