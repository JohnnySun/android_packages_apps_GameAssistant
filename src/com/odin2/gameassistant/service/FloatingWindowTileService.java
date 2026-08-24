package com.odin2.gameassistant.service;

import android.content.Intent;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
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
        tile.setState(RuntimeStateStore.isEnabled()
                ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
