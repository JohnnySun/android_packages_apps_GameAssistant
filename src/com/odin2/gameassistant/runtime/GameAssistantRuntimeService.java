package com.odin2.gameassistant.runtime;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemProperties;
import android.util.Log;
import com.odin2.gameassistant.foreground.ForegroundGameCoordinator;
import com.odin2.gameassistant.foreground.TaskStackForegroundGameMonitor;
import com.odin2.gameassistant.overlay.GameOverlayWindow;
import com.odin2.gameassistant.overlay.OverlayItem;
import com.odin2.gameassistant.overlay.OverlayMenuModel;
import com.odin2.gameassistant.overlay.PerformanceGateway;
import com.odin2.gameassistant.overlay.PerformanceModes;
import com.odin2.gameassistant.platform.AidlPerformanceGateway;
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
    private static final String PERFORMANCE_ROW = "performance";
    private static final String TOUCH_MAPPING_ROW = "touch_mapping";
    /**
     * Bumped by rsinputd once per overlay chord.
     *
     * <p>The daemon is the only thing that sees the pad before the framework,
     * so it is the only thing that can recognise a chord without this app
     * becoming an accessibility service. It reports the press as a counter
     * rather than a flag, so two presses are two events and neither is lost to
     * sampling.
     */
    private static final String OVERLAY_REQUEST_PROPERTY = "sys.odin.overlay_request";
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
    private PerformanceGateway performanceGateway;
    private Runnable overlayRequestWatcher;
    private int lastOverlayRequest;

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

        performanceGateway = new AidlPerformanceGateway();
        overlay = new GameOverlayWindow(this, this::applyItem);
        startWatchingForTheChord();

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
        // The row opens on what the daemon reports, not on a remembered value.
        // The daemon is the thing that actually holds the mode, and a menu that
        // opened on a stale guess would let one press appear to change nothing.
        int reported = performanceGateway.currentServiceValue();
        boolean performanceReachable = reported >= 0;
        return new OverlayMenuModel(List.of(
                new OverlayItem(PERFORMANCE_ROW, PerformanceModes.labels(),
                        PerformanceModes.openingIndex(reported), performanceReachable),
                new OverlayItem(TOUCH_MAPPING_ROW, List.of("off", "on"), 0, touchMappingAvailable)));
    }

    /**
     * Applies a row the user just changed.
     *
     * <p>A refused change is logged and the row is left showing the new value
     * until the overlay is reopened, when it re-reads the daemon. Silently
     * snapping the row back would look like a dropped button press.
     */
    private void applyItem(OverlayItem item) {
        if (!PERFORMANCE_ROW.equals(item.id())) {
            Log.d(TAG, "no handler yet for overlay row " + item.id());
            return;
        }
        int serviceValue = PerformanceModes.serviceValueAt(item.valueIndex());
        if (!performanceGateway.applyServiceValue(serviceValue)) {
            Log.w(TAG, "the performance daemon refused mode " + serviceValue);
        }
    }

    /**
     * Watches the counter rsinputd bumps.
     *
     * <p>The callback fires for any property change, so the counter is compared
     * rather than trusted. It is seeded with whatever the property already
     * holds, because the daemon has been running since boot and a stale value
     * must not open the overlay the moment the runtime starts.
     */
    private void startWatchingForTheChord() {
        lastOverlayRequest = SystemProperties.getInt(OVERLAY_REQUEST_PROPERTY, 0);
        Log.d(TAG, "chord watch armed at " + lastOverlayRequest);
        overlayRequestWatcher = () -> {
            int request = SystemProperties.getInt(OVERLAY_REQUEST_PROPERTY, -1);
            Log.d(TAG, "property change seen; chord counter=" + request
                    + " last=" + lastOverlayRequest);
            if (request < 0 || request == lastOverlayRequest) {
                return;
            }
            lastOverlayRequest = request;
            new Handler(Looper.getMainLooper()).post(this::toggleOverlay);
        };
        SystemProperties.addChangeCallback(overlayRequestWatcher);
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
        if (overlayRequestWatcher != null) {
            SystemProperties.removeChangeCallback(overlayRequestWatcher);
            overlayRequestWatcher = null;
        }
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
