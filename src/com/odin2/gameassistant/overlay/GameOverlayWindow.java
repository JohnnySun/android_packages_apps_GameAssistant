package com.odin2.gameassistant.overlay;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.odin2.gameassistant.R;
import java.util.List;
import java.util.Objects;

/**
 * The overlay itself: a landscape panel drawn over the running game, driven
 * entirely by the controller.
 *
 * <p>The window is <b>focusable</b>, which is a deliberate choice rather than
 * an oversight. A {@code TYPE_APPLICATION_OVERLAY} with
 * {@code FLAG_NOT_FOCUSABLE} never receives key events at all, so an unfocused
 * overlay could not be controller-driven. Being focusable means the panel takes
 * every button away from the game while it is open, which is what a menu should
 * do - and why it is torn down the moment the model says DISMISSED.
 *
 * <p>Key translation lives here, against {@link KeyEvent}'s own constants,
 * instead of in the testable model. A hand-copied table of keycode literals
 * would be testable and would fail silently if a value were wrong; letting the
 * compiler check the symbols is the stronger guarantee for the one thing that
 * can actually go wrong here.
 *
 * <p>The views are built in code. This app has no layout XML and does not want
 * any: resource identifiers are compiled into each artifact, and this port has
 * already been bitten once by a resource change shifting IDs underneath a
 * component that shipped separately.
 */
public final class GameOverlayWindow {
    /** Applies a value the user just changed. The window does not know what values mean. */
    public interface ValueListener {
        void onValueChanged(OverlayItem item);
    }

    private static final int MATCH_PARENT = LinearLayout.LayoutParams.MATCH_PARENT;
    private static final int WRAP_CONTENT = LinearLayout.LayoutParams.WRAP_CONTENT;

    private static final int PANEL_BACKGROUND = 0xE6101418;
    private static final int ROW_SELECTED = 0xFF2B7FFF;
    private static final int TEXT_PRIMARY = Color.WHITE;
    private static final int TEXT_DIMMED = 0xFF8A9199;

    private final Context context;
    private final WindowManager windowManager;
    private final ValueListener valueListener;

    private OverlayMenuModel model;
    private LinearLayout panel;
    private List<LinearLayout> rows;

    public GameOverlayWindow(Context context, ValueListener valueListener) {
        this.context = Objects.requireNonNull(context, "context");
        this.valueListener = Objects.requireNonNull(valueListener, "valueListener");
        this.windowManager = context.getSystemService(WindowManager.class);
    }

    public boolean isShowing() {
        return panel != null;
    }

    /** Showing an already-showing overlay replaces its contents rather than stacking a second window. */
    public void show(OverlayMenuModel menu) {
        Objects.requireNonNull(menu, "menu");
        hide();
        model = menu;
        panel = buildPanel(menu);
        windowManager.addView(panel, layoutParams());
        panel.requestFocus();
    }

    public void hide() {
        if (panel == null) {
            return;
        }
        windowManager.removeView(panel);
        panel = null;
        rows = null;
        model = null;
    }

    private WindowManager.LayoutParams layoutParams() {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                // No FLAG_NOT_FOCUSABLE: without focus there are no key events
                // and the overlay could not be driven by the controller.
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                android.graphics.PixelFormat.TRANSLUCENT);
        // Anchored left of centre because a handheld is held with both hands and
        // the right half of the screen is where the action usually is.
        params.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        params.x = dp(24);
        return params;
    }

    private LinearLayout buildPanel(OverlayMenuModel menu) {
        LinearLayout layout = new LinearLayout(context) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) {
                    return true;
                }
                return handleKey(event.getKeyCode());
            }
        };
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setFocusable(true);
        layout.setFocusableInTouchMode(true);
        int pad = dp(12);
        layout.setPadding(pad, pad, pad, pad);

        GradientDrawable background = new GradientDrawable();
        background.setColor(PANEL_BACKGROUND);
        background.setCornerRadius(dp(12));
        layout.setBackground(background);

        rows = new java.util.ArrayList<>();
        for (int index = 0; index < menu.items().size(); index++) {
            // Name on the left, value pushed to the right edge. A row that read
            // "Performance    Performance" - the id beside a value that happens
            // to share its name - is what this replaces.
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(14), dp(9), dp(14), dp(9));

            TextView name = new TextView(context);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            row.addView(name, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));

            TextView value = new TextView(context);
            value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            value.setPadding(dp(24), 0, 0, 0);
            row.addView(value, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));

            layout.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            rows.add(row);
        }
        redraw();
        return layout;
    }

    private boolean handleKey(int keyCode) {
        ControllerKey key = translate(keyCode);
        if (key == null) {
            return false;
        }
        MenuOutcome outcome = model.press(key);
        switch (outcome) {
            case DISMISSED:
                hide();
                return true;
            case VALUE_CHANGED:
                redraw();
                valueListener.onValueChanged(model.selected());
                return true;
            case SELECTION_MOVED:
                redraw();
                return true;
            case IGNORED:
            default:
                // Swallowed anyway: a key the menu chose not to act on must not
                // reach the game underneath while the menu is open.
                return true;
        }
    }

    private static ControllerKey translate(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                return ControllerKey.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return ControllerKey.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return ControllerKey.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return ControllerKey.RIGHT;
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                return ControllerKey.CONFIRM;
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BACK:
                return ControllerKey.CANCEL;
            default:
                return null;
        }
    }

    private void redraw() {
        List<OverlayItem> items = model.items();
        for (int index = 0; index < items.size(); index++) {
            OverlayItem item = items.get(index);
            LinearLayout row = rows.get(index);
            TextView name = (TextView) row.getChildAt(0);
            TextView value = (TextView) row.getChildAt(1);

            name.setText(label(OverlayLabels.rowLabel(item.id()), item.id()));
            // A disabled row's value is not a state the user chose, so it says
            // why the row cannot be used instead of showing a stale value.
            value.setText(item.enabled()
                    ? label(OverlayLabels.valueLabel(item.id(), item.value()), item.value())
                    : context.getString(R.string.overlay_value_unavailable));

            int colour = item.enabled() ? TEXT_PRIMARY : TEXT_DIMMED;
            name.setTextColor(colour);
            value.setTextColor(colour);
            row.setBackgroundColor(index == model.selectedIndex() ? ROW_SELECTED : Color.TRANSPARENT);
        }
    }

    /** Falls back to the raw id so an unlabelled row looks wrong rather than blank. */
    private String label(int resourceId, String fallback) {
        return resourceId == 0 ? fallback : context.getString(resourceId);
    }

    private int dp(int value) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    /** Visible for the runtime: the panel view, or null when nothing is showing. */
    View view() {
        return panel;
    }
}
