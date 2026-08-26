package com.odin2.gameassistant.overlay;

/**
 * The only inputs the overlay understands.
 *
 * <p>Deliberately not Android keycodes. The translation lives in the Android
 * layer so this model stays testable off-device, and so the physical mapping
 * can change without touching the menu.
 *
 * <p>The mapping is fixed by the key layout this device ships
 * ({@code keylayout/Vendor_2020_Product_3001.kl}): the D-pad reports real
 * {@code DPAD_*} keycodes from {@code BTN_DPAD_*}, not hat axes, so key events
 * alone are enough and the overlay never needs to read motion axes.
 */
public enum ControllerKey {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    /** {@code BUTTON_A}. Advances the selected item, the same as RIGHT. */
    CONFIRM,
    /** {@code BUTTON_B} or the physical back button. Always closes. */
    CANCEL,
}
