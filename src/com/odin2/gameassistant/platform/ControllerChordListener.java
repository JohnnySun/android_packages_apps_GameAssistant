package com.odin2.gameassistant.platform;

import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.Log;
import com.ayn.controller.IOdinController;
import com.ayn.controller.IOdinControllerListener;

/**
 * Listens for the overlay chord that only rsinputd can see.
 *
 * <p>A binder callback rather than a property watch. The property route was
 * tried first and does not work: the daemon set it, but
 * {@code SystemProperties.addChangeCallback} never delivered to this process -
 * confirmed with the overlay open, so the process was awake and unfrozen. The
 * property is still set by the daemon as its own record, which is useful for
 * answering "did rsinputd see the chord" without involving this app at all.
 *
 * <p>Registration survives the daemon restarting: rsinputd drops listeners when
 * it exits, so {@link #reattach()} is called when the binder dies.
 */
public final class ControllerChordListener {
    /** What to do when the chord is pressed. Runs on a binder thread. */
    public interface Callback {
        void onOverlayChord();
    }

    private static final String TAG = "GameAssistantChord";
    private static final String SERVICE_NAME = "com.ayn.controller.IOdinController/default";

    private final Callback callback;
    private final IOdinControllerListener stub = new IOdinControllerListener.Stub() {
        @Override
        public void onOverlayChord() {
            callback.onOverlayChord();
        }
    };
    private final IBinder.DeathRecipient onDaemonDied = this::reattach;

    private IOdinController service;

    public ControllerChordListener(Callback callback) {
        this.callback = callback;
    }

    /** Returns whether the daemon accepted the registration. */
    public synchronized boolean attach() {
        // checkService, not getService: the runtime must not block on a daemon
        // that may not be up, and a missing daemon only costs the chord.
        IBinder binder = ServiceManager.checkService(SERVICE_NAME);
        if (binder == null) {
            Log.d(TAG, "the controller service is not published; no chord");
            return false;
        }
        service = IOdinController.Stub.asInterface(binder);
        if (service == null) {
            return false;
        }
        try {
            binder.linkToDeath(onDaemonDied, 0);
            service.registerListener(stub);
            Log.d(TAG, "listening for the overlay chord");
            return true;
        } catch (RemoteException exception) {
            Log.w(TAG, "could not register for the chord", exception);
            service = null;
            return false;
        }
    }

    public synchronized void detach() {
        if (service == null) {
            return;
        }
        try {
            service.unregisterListener(stub);
        } catch (RemoteException exception) {
            // The daemon is gone, which already dropped the listener.
            Log.d(TAG, "the daemon was already gone when detaching");
        }
        service = null;
    }

    /**
     * The daemon died. It comes back under init, so try again rather than
     * leaving the chord dead until the runtime is toggled by hand.
     */
    private synchronized void reattach() {
        service = null;
        if (!attach()) {
            Log.d(TAG, "the daemon has not come back yet; the chord is idle");
        }
    }
}
