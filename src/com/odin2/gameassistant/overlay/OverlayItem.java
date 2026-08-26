package com.odin2.gameassistant.overlay;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One row of the overlay: a named setting cycling through an ordered list of
 * values.
 *
 * <p>There is only one kind of row on purpose. A two-value item is a toggle, a
 * three-value item is a mode picker, and neither needs its own type. Nothing
 * here is a button that performs an action - closing is what CANCEL is for -
 * so a row that cannot be changed is simply disabled.
 *
 * <p>An item is disabled when the thing it controls is not present, which the
 * runtime already knows: Stage 1's TouchMapping connector answers whether the
 * component resolves at all. A disabled row is shown, because hiding it would
 * make the menu change shape depending on what is installed, but navigation
 * skips it so it can never be selected and then refuse to move.
 */
public final class OverlayItem {
    private final String id;
    private final List<String> values;
    private final boolean enabled;
    private int valueIndex;

    public OverlayItem(String id, List<String> values, int valueIndex, boolean enabled) {
        this.id = Objects.requireNonNull(id, "id");
        Objects.requireNonNull(values, "values");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("an item with no values cannot be shown: " + id);
        }
        this.values = List.copyOf(values);
        if (valueIndex < 0 || valueIndex >= this.values.size()) {
            throw new IllegalArgumentException(
                    "value index " + valueIndex + " is outside " + id);
        }
        this.valueIndex = valueIndex;
        this.enabled = enabled;
    }

    public String id() {
        return id;
    }

    public List<String> values() {
        return Collections.unmodifiableList(values);
    }

    public boolean enabled() {
        return enabled;
    }

    public int valueIndex() {
        return valueIndex;
    }

    public String value() {
        return values.get(valueIndex);
    }

    /**
     * Moves to the next or previous value, wrapping. Returns whether anything
     * changed, which is false for a disabled item and for a single-value one.
     */
    boolean advance(int step) {
        if (!enabled || values.size() < 2) {
            return false;
        }
        int size = values.size();
        valueIndex = ((valueIndex + step) % size + size) % size;
        return true;
    }
}
