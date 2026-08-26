package com.odin2.gameassistant.runtime;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import com.odin2.gameassistant.foreground.ForegroundGameCoordinator;
import com.odin2.gameassistant.foreground.TaskStackForegroundGameMonitor;
import com.odin2.gameassistant.overlay.GameOverlayWindow;
import com.odin2.gameassistant.overlay.OverlayItem;
import com.odin2.gameassistant.overlay.OverlayMenuModel;
import com.odin2.gameassistant.profile.EmptyProfileStore;
import com.odin2.gameassistant.profile.PerGameProfileResolver;
import com.odin2.gameassistant.touchmapping.AndroidTouchMappingBinderAdapter;
import com.odin2.gameassistant.touchmapping.HandlerScheduler;
import com.odin2.gameassistant.touchmapping.ReconnectBackoff;
import com.odin2.gameassistant.touchmapping.TouchMappingConnectionController;
import java.util.List;

/** User-enabled, event-driven Stage 1 runtime. */
public final class GameAssistantRuntimeService extends Service {
    public static final String ACTION_REFRESH_ACTIVE_PROFILE =
            "com.odin2.gameassistant.action.REFRESH_ACTIVE_PROFILE";
    public static final String ACTION_TOGGLE_OVERLAY =
            "com.odin2.gameassistant.action.TOGGLE_OVERLAY";
    private static final String TAG = "GameAssistantRuntime";
    private static final long INITIAL_RECONNECT_DELAY_MILLIS = 1_000;
    private static final long MAXIMUM_RECONNECT_DELAY_MILLIS = 60_000;

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_REFRESH_ACTIVE_PROFILE.equals(action) && foregroundMonitor != null) {
                foregroundMonitor.refresh();
            } else if (ACTION_TOGGLE_OVERLAY.equals(action)) {
                toggleOverlay();
            }
        }
    };

    private ReceiverLifecycle receiverLifecycle;
    private TaskStackForegroundGameMonitor foregroundMonitor;
    private TouchMappingConnectionController touchMappingConnection;
    private AndroidTouchMappingBinderAdapter touchMappingAdapter;
    private GameOverlayWindow overlay;

    @Override
    public void onCreate() {
        super.onCreate();
        RuntimeStateStore.setEnabled(true);

        PerGameProfileResolver profileResolver =
                new PerGameProfileResolver(new EmptyProfileStore());
        ForegroundGameCoordinator coordinator = new ForegroundGameCoordinator(
                profileResolver,
                (packageName, profile) -> Log.d(
                        TAG, "Active package changed; profile=" + profile.id()));
        foregroundMonitor = new TaskStackForegroundGameMonitor(coordinator);

        receiverLifecycle = new ReceiverLifecycle(new ReceiverLifecycle.Registrar() {
            @Override
            public void register(ReceiverLifecycle.Visibility visibility) {
                if (visibility != ReceiverLifecycle.Visibility.NOT_EXPORTED) {
                    throw new IllegalArgumentException("runtime receiver must not be exported");
                }
                IntentFilter filter = new IntentFilter(ACTION_REFRESH_ACTIVE_PROFILE);
                filter.addAction(ACTION_TOGGLE_OVERLAY);
                registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            }

            @Override
            public void unregister() {
                unregisterReceiver(refreshReceiver);
            }
        });
        receiverLifecycle.start(ReceiverLifecycle.Visibility.NOT_EXPORTED);

        touchMappingAdapter = new AndroidTouchMappingBinderAdapter(this);
        touchMappingConnection = new TouchMappingConnectionController(
                touchMappingAdapter,
                new HandlerScheduler(new Handler(Looper.getMainLooper())),
                new ReconnectBackoff(
                        INITIAL_RECONNECT_DELAY_MILLIS, MAXIMUM_RECONNECT_DELAY_MILLIS));

        overlay = new GameOverlayWindow(this, item -> Log.d(
                TAG, "overlay item changed: " + item.id() + "=" + item.value()));

        foregroundMonitor.start();
        touchMappingConnection.start();
    }

    /**
     * The rows the overlay shows.
     *
     * <p>Touch mapping is disabled rather than hidden when the component does
     * not resolve, which the Stage 1 connector already determines. That is the
     * case the model's skip-disabled navigation exists for, and it is real on
     * this device: the stock TouchMapping app was removed.
     */
    private OverlayMenuModel buildMenu() {
        boolean touchMappingAvailable =
                touchMappingAdapter != null && touchMappingAdapter.isAvailable();
        return new OverlayMenuModel(List.of(
                new OverlayItem("performance", List.of("normal", "performance", "high"), 0, true),
                new OverlayItem("touch_mapping", List.of("off", "on"), 0, touchMappingAvailable)));
    }

    private void toggleOverlay() {
        if (overlay == null) {
            return;
        }
        if (overlay.isShowing()) {
            overlay.hide();
        } else {
            overlay.show(buildMenu());
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (overlay != null) {
            overlay.hide();
        }
        if (touchMappingConnection != null) {
            touchMappingConnection.stop();
        }
        if (foregroundMonitor != null) {
            foregroundMonitor.stop();
        }
        if (receiverLifecycle != null) {
            receiverLifecycle.stop();
        }
        RuntimeStateStore.setEnabled(false);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
