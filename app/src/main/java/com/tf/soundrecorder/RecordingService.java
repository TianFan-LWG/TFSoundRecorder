package com.tf.soundrecorder;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 录音前台服务：持有 MediaProjection 与 AudioRecord，负责把音频写入文件并发布到媒体库。
 */
public class RecordingService extends Service {

    public static final String ACTION_START = "com.tf.soundrecorder.action.START";
    public static final String ACTION_STOP = "com.tf.soundrecorder.action.STOP";
    public static final String EXTRA_MODE = "extra_mode";
    public static final String EXTRA_RESULT_CODE = "extra_result_code";
    public static final String EXTRA_RESULT_DATA = "extra_result_data";

    private static final String CHANNEL_ID = "recording";
    private static final int NOTIFICATION_ID = 1001;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private NotificationManager notificationManager;
    private PowerManager.WakeLock wakeLock;

    private AudioCapture capture;
    private MediaProjection projection;
    private File tempFile;
    private int mode = RecorderState.MODE_SYSTEM;
    private boolean active;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!RecorderState.isRecording()) {
                return;
            }
            long elapsed = System.currentTimeMillis() - RecorderState.getStartedAt();
            updateNotification(getString(R.string.notification_recording, formatDuration(elapsed)));
            handler.postDelayed(this, 1000);
        }
    };

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            executor.execute(() -> stopRecording());
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = getSystemService(NotificationManager.class);
        createChannel();
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            return START_NOT_STICKY;
        }
        String action = intent.getAction();
        if (ACTION_STOP.equals(action)) {
            executor.execute(this::stopRecording);
            return START_NOT_STICKY;
        }
        if (ACTION_START.equals(action)) {
            if (active) {
                return START_NOT_STICKY;
            }
            startCapture(intent);
            return START_NOT_STICKY;
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(ticker);
        if (active) {
            active = false;
            if (capture != null) {
                capture.stop();
                capture = null;
            }
            releaseProjection();
            releaseWakeLock();
        }
        executor.shutdown();
        super.onDestroy();
    }

    private boolean needsSystem() {
        return mode == RecorderState.MODE_SYSTEM || mode == RecorderState.MODE_MIX || mode == RecorderState.MODE_APP;
    }

    private boolean needsMic() {
        return mode == RecorderState.MODE_MIC || mode == RecorderState.MODE_MIX;
    }

    private void startCapture(Intent intent) {
        active = true;
        mode = intent.getIntExtra(EXTRA_MODE, RecorderState.MODE_SYSTEM);
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);

        // Android 14 起要求先进入前台服务，才能获取 MediaProjection
        startForegroundWithType(getString(R.string.notification_preparing));
        acquireWakeLock();

        if (needsSystem()) {
            if (resultData == null || resultCode != Activity.RESULT_OK) {
                failStart(getString(R.string.err_no_projection_permission));
                return;
            }
            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, resultData);
            if (projection == null) {
                failStart(getString(R.string.err_cannot_start_projection));
                return;
            }
            projection.registerCallback(projectionCallback, handler);
        }

        tempFile = new File(getCacheDir(), "recording_" + System.currentTimeMillis() + ".wav");

        int quality = Prefs.quality(this);
        int sampleRate = Prefs.sampleRate(quality);
        int channels = Prefs.channels(quality);

        executor.execute(() -> {
            AudioCapture engine = new AudioCapture(this, mode, projection, tempFile, sampleRate, channels);
            try {
                engine.start();
            } catch (Throwable t) {
                engine.stop();
                handler.post(() -> failStart(getString(R.string.err_start_failed, describe(t))));
                return;
            }
            if (!active) {
                engine.stop();
                if (tempFile != null) {
                    tempFile.delete();
                }
                return;
            }
            capture = engine;
            RecorderState.setRecording(true);
            RecordingTileService.requestRefresh(this);
            updateNotification(getString(R.string.notification_recording, "00:00"));
            handler.post(ticker);
        });
    }

    private void stopRecording() {
        if (!active) {
            return;
        }
        active = false;
        handler.removeCallbacks(ticker);

        AudioCapture engine = capture;
        capture = null;
        if (engine != null) {
            engine.stop();
        }
        releaseProjection();

        File file = tempFile;
        tempFile = null;

        String fileName = buildFileName();
        Uri uri = null;
        String error = null;

        if (file != null && file.exists() && file.length() > 44) {
            try {
                uri = RecordingStore.publish(this, file, fileName);
            } catch (Exception e) {
                error = getString(R.string.err_save_failed, describe(e));
            }
        } else {
            error = getString(R.string.err_no_audio);
        }
        if (file != null) {
            file.delete();
        }

        RecorderState.setRecording(false);
        RecordingTileService.requestRefresh(this);
        if (uri != null) {
            RecorderState.postMessage(getString(R.string.msg_saved, fileName));
        } else {
            RecorderState.postError(error);
        }

        releaseWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void failStart(String message) {
        active = false;
        handler.removeCallbacks(ticker);
        if (capture != null) {
            capture.stop();
            capture = null;
        }
        releaseProjection();
        if (tempFile != null) {
            tempFile.delete();
            tempFile = null;
        }
        RecorderState.postError(message);
        RecordingTileService.requestRefresh(this);
        releaseWakeLock();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void releaseProjection() {
        if (projection == null) {
            return;
        }
        try {
            projection.unregisterCallback(projectionCallback);
        } catch (Exception ignored) {
        }
        try {
            projection.stop();
        } catch (Exception ignored) {
        }
        projection = null;
    }

    private String buildFileName() {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return getString(R.string.file_name_prefix) + stamp + ".wav";
    }

    private String describe(Throwable t) {
        String message = t.getMessage();
        return message == null || message.isEmpty() ? t.getClass().getSimpleName() : message;
    }

    private String formatDuration(long ms) {
        long totalSeconds = ms / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        notificationManager.createNotificationChannel(channel);
    }

    private void startForegroundWithType(String text) {
        Notification notification = buildNotification(text);
        if (Build.VERSION.SDK_INT >= 30) {
            int type = 0;
            if (needsSystem()) {
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
            }
            if (needsMic()) {
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            }
            startForeground(NOTIFICATION_ID, notification, type);
        } else {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        }
    }

    private void updateNotification(String text) {
        try {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(text));
        } catch (Exception ignored) {
        }
    }

    private Notification buildNotification(String text) {
        Intent openIntent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, RecordingService.class).setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(this, 1, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(text)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .addAction(0, getString(R.string.notification_stop), stopPendingIntent)
                .build();
    }

    private void acquireWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            return;
        }
        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SoundRecorder:recording");
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire(6 * 60 * 60 * 1000L);
    }

    private void releaseWakeLock() {
        if (wakeLock != null) {
            try {
                if (wakeLock.isHeld()) {
                    wakeLock.release();
                }
            } catch (Exception ignored) {
            }
            wakeLock = null;
        }
    }
}
