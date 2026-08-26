package com.odin2.gameassistant.overlay;

import java.util.List;
import java.util.Objects;

/**
 * The overlay's whole behaviour, with no Android in it.
 *
 * <p>Changes apply immediately. There is no save row and no confirm step,
 * which matches what the stock assistant does and is the right call for a menu
 * opened over a running game: the point is to change one thing and get back to
 * playing. CANCEL closes the overlay; it does not revert.
 *
 * <p>Navigation wraps in both axes. A handheld has no scrollbar and no mouse,
 * so a list that stops at the ends makes the last row harder to reach than the
 * first for no reason.
 *
 * <p>The model is deliberately ignorant of what the values mean. It reports
 * that an item changed; applying that to the daemons is the runtime's job.
 */
public final class OverlayMenuModel {
    private final List<OverlayItem> items;
    private int selectedIndex;

    public OverlayMenuModel(List<OverlayItem> items) {
        Objects.requireNonNull(items, "items");
        this.items = List.copyOf(items);
        this.selectedIndex = firstSelectable();
    }

    public List<OverlayItem> items() {
        return items;
    }

    /**
     * The selected row, or -1 when nothing can be selected: an empty menu, or
     * one where every row is disabled. The shell must handle -1 rather than
     * assume a selection exists.
     */
    public int selectedIndex() {
        return selectedIndex;
    }

    public OverlayItem selected() {
        return selectedIndex < 0 ? null : items.get(selectedIndex);
    }

    public MenuOutcome press(ControllerKey key) {
        Objects.requireNonNull(key, "key");
        if (key == ControllerKey.CANCEL) {
            return MenuOutcome.DISMISSED;
        }
        if (selectedIndex < 0) {
            return MenuOutcome.IGNORED;
        }
        switch (key) {
            case UP:
                return move(-1);
            case DOWN:
                return move(1);
            case LEFT:
                return change(-1);
            case RIGHT:
            case CONFIRM:
                return change(1);
            default:
                return MenuOutcome.IGNORED;
        }
    }

    private MenuOutcome change(int step) {
        return items.get(selectedIndex).advance(step)
                ? MenuOutcome.VALUE_CHANGED : MenuOutcome.IGNORED;
    }

    private MenuOutcome move(int step) {
        int size = items.size();
        for (int hop = 1; hop <= size; hop++) {
            int candidate = ((selectedIndex + step * hop) % size + size) % size;
            if (items.get(candidate).enabled()) {
                if (candidate == selectedIndex) {
                    // The only enabled row. Moving is a no-op, not a redraw.
                    return MenuOutcome.IGNORED;
                }
                selectedIndex = candidate;
                return MenuOutcome.SELECTION_MOVED;
            }
        }
        return MenuOutcome.IGNORED;
    }

    private int firstSelectable() {
        for (int index = 0; index < items.size(); index++) {
            if (items.get(index).enabled()) {
                return index;
            }
        }
        return -1;
    }
}
