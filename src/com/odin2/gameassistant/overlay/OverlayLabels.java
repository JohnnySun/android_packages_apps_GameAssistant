package com.odin2.gameassistant.overlay;

import com.odin2.gameassistant.R;

/**
 * Turns the model's ids into something a person reads.
 *
 * <p>The model deals in ids and values because that is what it compares and
 * persists; a menu that stored translated text would break the moment the
 * locale changed. The mapping lives here, as switches over string constants
 * rather than a map built at runtime, so an id with no label is a compile-time
 * absence rather than a blank row.
 *
 * <p>An unknown id or value falls back to the raw string. That is deliberate:
 * a row added to the model without a label should look wrong, not disappear.
 */
public final class OverlayLabels {
    private OverlayLabels() {}

    /** String resource for a row's name, or 0 when the id has no label yet. */
    public static int rowLabel(String itemId) {
        switch (itemId) {
            case "performance":
                return R.string.overlay_row_performance;
            case "touch_mapping":
                return R.string.overlay_row_touch_mapping;
            default:
                return 0;
        }
    }

    /** String resource for a value, or 0 when it has no label yet. */
    public static int valueLabel(String itemId, String value) {
        switch (itemId) {
            case "performance":
                switch (value) {
                    case "system":
                        return R.string.overlay_performance_system;
                    case "normal":
                        return R.string.overlay_performance_normal;
                    case "performance":
                        return R.string.overlay_performance_performance;
                    case "high":
                        return R.string.overlay_performance_high;
                    default:
                        return 0;
                }
            case "touch_mapping":
                switch (value) {
                    case "off":
                        return R.string.overlay_touch_mapping_off;
                    case "on":
                        return R.string.overlay_touch_mapping_on;
                    default:
                        return 0;
                }
            default:
                return 0;
        }
    }
}
