package com.odin2.gameassistant.overlay;

import java.util.List;

/**
 * The mapping between the overlay's performance row and the numbers the
 * performance service speaks.
 *
 * <p>All four service modes are offered, including the system-managed one. It
 * is the state the device boots into and it means the daemon holds no opinion,
 * so leaving it out would make the row unable to express a state the daemon can
 * actually be in - and there would be no way back to it once a game had set
 * anything else.
 *
 * <p>The values happen to equal their positions today. They are written out
 * anyway: the service owns that encoding, and a row that silently depended on
 * the coincidence would break the moment a mode were inserted.
 */
public final class PerformanceModes {
    private static final String[] LABELS = {"system", "normal", "performance", "high"};
    private static final int[] SERVICE_VALUES = {0, 1, 2, 3};

    private PerformanceModes() {}

    public static List<String> labels() {
        return List.of(LABELS);
    }

    /** The row position showing this service mode, or -1 for a mode we do not offer. */
    public static int indexOfServiceValue(int serviceValue) {
        for (int index = 0; index < SERVICE_VALUES.length; index++) {
            if (SERVICE_VALUES[index] == serviceValue) {
                return index;
            }
        }
        return -1;
    }

    /** The service mode for a row position. */
    public static int serviceValueAt(int index) {
        if (index < 0 || index >= SERVICE_VALUES.length) {
            throw new IllegalArgumentException("no performance mode at " + index);
        }
        return SERVICE_VALUES[index];
    }

    /**
     * The row position to open on, given whatever the daemon reports. An
     * unreadable or unrecognised mode opens on system-managed rather than
     * pretending the daemon is in the first offered mode.
     */
    public static int openingIndex(int reportedServiceValue) {
        int index = indexOfServiceValue(reportedServiceValue);
        return index < 0 ? 0 : index;
    }
}
