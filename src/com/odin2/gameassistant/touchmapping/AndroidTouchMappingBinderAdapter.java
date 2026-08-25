package com.odin2.gameassistant.touchmapping;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

/**
 * Tracks only TouchMapping service and Binder health. Proprietary methods are
 * intentionally outside the Stage 1 contract.
 */
public final class AndroidTouchMappingBinderAdapter
        implements TouchMappingConnectionController.Connector {
    private static final String TAG = "GameAssistantMapping";
    private static final ComponentName SERVICE_COMPONENT = new ComponentName(
            "com.odin2.touchmapping", "com.odin2.touchmapping.service.ApiService");

    private final Context context;
    private ServiceConnection connection;
    private IBinder binder;
    private IBinder.DeathRecipient deathRecipient;

    public AndroidTouchMappingBinderAdapter(Context context) {
        this.context = context;
    }

    @Override
    public boolean isAvailable() {
        Intent intent = new Intent().setComponent(SERVICE_COMPONENT);
        return context.getPackageManager().resolveService(intent, 0) != null;
    }

    @Override
    public synchronized boolean bind(TouchMappingConnectionController.Callback callback) {
        if (connection != null) {
            return true;
        }
        ServiceConnection candidate = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder service) {
                handleConnected(service, callback);
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                handleDisconnected(callback);
            }

            @Override
            public void onBindingDied(ComponentName name) {
                handleDisconnected(callback);
            }

            @Override
            public void onNullBinding(ComponentName name) {
                handleDisconnected(callback);
            }
        };
        Intent intent = new Intent().setComponent(SERVICE_COMPONENT);
        if (!context.bindService(intent, candidate, Context.BIND_AUTO_CREATE)) {
            return false;
        }
        connection = candidate;
        return true;
    }

    @Override
    public synchronized void unbind() {
        unlinkDeathRecipient();
        if (connection == null) {
            return;
        }
        try {
            context.unbindService(connection);
        } catch (IllegalArgumentException exception) {
            Log.w(TAG, "TouchMapping connection was already unbound", exception);
        } finally {
            connection = null;
        }
    }

    private synchronized void handleConnected(
            IBinder connectedBinder, TouchMappingConnectionController.Callback callback) {
        unlinkDeathRecipient();
        binder = connectedBinder;
        deathRecipient = callback::onDisconnected;
        try {
            binder.linkToDeath(deathRecipient, 0);
            callback.onConnected();
        } catch (RemoteException exception) {
            unlinkDeathRecipient();
            callback.onDisconnected();
        }
    }

    private synchronized void handleDisconnected(
            TouchMappingConnectionController.Callback callback) {
        unlinkDeathRecipient();
        callback.onDisconnected();
    }

    private void unlinkDeathRecipient() {
        if (binder != null && deathRecipient != null) {
            binder.unlinkToDeath(deathRecipient, 0);
        }
        binder = null;
        deathRecipient = null;
    }
}
