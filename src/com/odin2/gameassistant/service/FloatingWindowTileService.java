package com.odin2.gameassistant.service;

import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import com.odin2.gameassistant.R;
import com.odin2.gameassistant.runtime.GameAssistantRuntimeService;
import com.odin2.gameassistant.runtime.RuntimeStateStore;

/** Proven SystemUI compatibility component; Stage 2 will add the quick overlay. */
public final class FloatingWindowTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        updateState();
    }

    @Override
    public void onClick() {
        super.onClick();
        Intent runtimeIntent = new Intent(this, GameAssistantRuntimeService.class);
        if (RuntimeStateStore.isEnabled()) {
            stopService(runtimeIntent);
        } else {
            startService(runtimeIntent);
        }
        updateState();
    }

    private void updateState() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean enabled = RuntimeStateStore.isEnabled();
        // Android 16 renders a custom tile as a bare icon until it carries both
        // a label and a subtitle. Without them this was a gamepad glyph with no
        // text at all - unfindable in a shade where every other tile is
        // labelled, which is exactly the complaint the charge tile drew.
        tile.setLabel(getString(R.string.tile_label));
        tile.setSubtitle(getString(enabled ? R.string.tile_state_on : R.string.tile_state_off));
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        // No content description on purpose: the system builds one from the
        // label and the state line, and joining them by hand would bake in a
        // word order that does not survive translation.
        tile.updateTile();
    }
}
