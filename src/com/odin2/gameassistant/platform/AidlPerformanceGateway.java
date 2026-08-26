package com.odin2.gameassistant.platform;

import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.Log;
import com.ayn.performance.IOdinPerformance;
import com.ayn.performance.PerformanceResponse;
import com.odin2.gameassistant.overlay.PerformanceGateway;

/**
 * The overlay's link to the performance daemon.
 *
 * <p>Mirrors the settings app's client rather than inventing a second way in:
 * {@code checkService} rather than {@code getService}, so an overlay opened
 * before the daemon is up shows a mode it could not read instead of blocking
 * the UI thread on a service that may never appear.
 *
 * <p>The binder is fetched per call. The overlay is opened by hand and changed
 * a few times at most, so there is nothing to gain from caching and one less
 * way to hold a dead handle.
 */
public final class AidlPerformanceGateway implements PerformanceGateway {
    private static final String TAG = "GameAssistantPerf";
    private static final String SERVICE_NAME = "com.ayn.performance.IOdinPerformance/default";

    @Override
    public int currentServiceValue() {
        IOdinPerformance service = connect();
        if (service == null) {
            return -1;
        }
        try {
            PerformanceResponse response = service.getStatus();
            if (response == null || response.result != PerformanceResponse.RESULT_OK) {
                return -1;
            }
            return response.activeMode;
        } catch (RemoteException exception) {
            Log.w(TAG, "could not read the performance mode", exception);
            return -1;
        }
    }

    @Override
    public boolean applyServiceValue(int serviceValue) {
        IOdinPerformance service = connect();
        if (service == null) {
            return false;
        }
        try {
            PerformanceResponse response = service.setMode(serviceValue);
            return response != null && response.result == PerformanceResponse.RESULT_OK;
        } catch (RemoteException exception) {
            Log.w(TAG, "could not set the performance mode", exception);
            return false;
        }
    }

    private static IOdinPerformance connect() {
        IBinder binder = ServiceManager.checkService(SERVICE_NAME);
        if (binder == null) {
            Log.d(TAG, "the performance service is not published");
            return null;
        }
        return IOdinPerformance.Stub.asInterface(binder);
    }
}
