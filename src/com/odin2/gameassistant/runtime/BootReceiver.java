package com.odin2.gameassistant.runtime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Brings the runtime back after a reboot, if it was on.
 *
 * <p>Without this the overlay chord is dead on every boot until someone opens
 * the shade and toggles the tile twice, which is not a feature anyone would
 * find.
 *
 * <p>Listens for {@code LOCKED_BOOT_COMPLETED} as well as
 * {@code BOOT_COMPLETED}: the app is direct-boot aware and its state lives in
 * device-protected storage, so there is no reason to wait for the user to
 * unlock before the pad chord works.
 */
public final class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "GameAssistantBoot";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!RuntimeStateStore.isEnabled(context)) {
            return;
        }
        Log.d(TAG, "the runtime was on before the reboot; starting it");
        context.startService(new Intent(context, GameAssistantRuntimeService.class));
    }
}
