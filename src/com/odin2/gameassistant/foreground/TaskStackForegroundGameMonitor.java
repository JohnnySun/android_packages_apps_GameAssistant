package com.odin2.gameassistant.foreground;

import android.app.ActivityManager;
import android.app.ActivityTaskManager;
import android.app.TaskStackListener;
import android.content.ComponentName;
import android.os.RemoteException;
import android.util.Log;
import java.util.List;

/** Privileged, event-driven foreground package observation with no polling. */
public final class TaskStackForegroundGameMonitor {
    private static final String TAG = "GameAssistantMonitor";

    private final ForegroundGameCoordinator coordinator;
    private final TaskStackListener listener = new TaskStackListener() {
        @Override
        public void onTaskStackChanged() {
            refresh();
        }
    };
    private boolean registered;

    public TaskStackForegroundGameMonitor(ForegroundGameCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    public synchronized void start() {
        if (registered) {
            return;
        }
        try {
            ActivityTaskManager.getService().registerTaskStackListener(listener);
            registered = true;
            refresh();
        } catch (RemoteException | SecurityException exception) {
            Log.e(TAG, "Task-stack observation is unavailable", exception);
        }
    }

    public synchronized void stop() {
        if (!registered) {
            return;
        }
        try {
            ActivityTaskManager.getService().unregisterTaskStackListener(listener);
        } catch (RemoteException | SecurityException exception) {
            Log.w(TAG, "Unable to unregister task-stack listener", exception);
        } finally {
            registered = false;
        }
    }

    public void refresh() {
        try {
            List<ActivityManager.RunningTaskInfo> tasks =
                    ActivityTaskManager.getInstance().getTasks(1);
            ComponentName topActivity = tasks.isEmpty() ? null : tasks.get(0).topActivity;
            coordinator.onForegroundPackageChanged(
                    topActivity == null ? "" : topActivity.getPackageName());
        } catch (SecurityException exception) {
            Log.w(TAG, "Unable to read the foreground package", exception);
        }
    }
}
