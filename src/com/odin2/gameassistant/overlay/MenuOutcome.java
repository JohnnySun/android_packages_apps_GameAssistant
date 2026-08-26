package com.odin2.gameassistant.overlay;

/** What a key press did, so the shell knows whether to redraw, apply, or close. */
public enum MenuOutcome {
    /** The press changed nothing. Nothing to redraw. */
    IGNORED,
    /** A different item is selected. Redraw. */
    SELECTION_MOVED,
    /** The selected item's value changed. Redraw and apply it. */
    VALUE_CHANGED,
    /** The overlay should close. */
    DISMISSED,
}
