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
import com.odin2.gameassistant.profile.EmptyProfileStore;
import com.odin2.gameassistant.profile.PerGameProfileResolver;
import com.odin2.gameassistant.touchmapping.AndroidTouchMappingBinderAdapter;
import com.odin2.gameassistant.touchmapping.HandlerScheduler;
import com.odin2.gameassistant.touchmapping.ReconnectBackoff;
import com.odin2.gameassistant.touchmapping.TouchMappingConnectionController;

/** User-enabled, event-driven Stage 1 runtime. */
public final class GameAssistantRuntimeService extends Service {
    public static final String ACTION_REFRESH_ACTIVE_PROFILE =
            "com.odin2.gameassistant.action.REFRESH_ACTIVE_PROFILE";
    private static final String TAG = "GameAssistantRuntime";
    private static final long INITIAL_RECONNECT_DELAY_MILLIS = 1_000;
    private static final long MAXIMUM_RECONNECT_DELAY_MILLIS = 60_000;

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (ACTION_REFRESH_ACTIVE_PROFILE.equals(intent.getAction())
                    && foregroundMonitor != null) {
                foregroundMonitor.refresh();
            }
        }
    };

    private ReceiverLifecycle receiverLifecycle;
    private TaskStackForegroundGameMonitor foregroundMonitor;
    private TouchMappingConnectionController touchMappingConnection;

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
                registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            }

            @Override
            public void unregister() {
                unregisterReceiver(refreshReceiver);
            }
        });
        receiverLifecycle.start(ReceiverLifecycle.Visibility.NOT_EXPORTED);

        AndroidTouchMappingBinderAdapter adapter =
                new AndroidTouchMappingBinderAdapter(this);
        touchMappingConnection = new TouchMappingConnectionController(
                adapter,
                new HandlerScheduler(new Handler(Looper.getMainLooper())),
                new ReconnectBackoff(
                        INITIAL_RECONNECT_DELAY_MILLIS, MAXIMUM_RECONNECT_DELAY_MILLIS));

        foregroundMonitor.start();
        touchMappingConnection.start();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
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
