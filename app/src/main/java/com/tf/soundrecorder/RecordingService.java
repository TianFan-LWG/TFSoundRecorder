package com.tf.soundrecorder;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.RemoteViews;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 录音前台服务：常驻通知提供「开始 / 停止录音」按钮，需要时托管桌面悬浮按钮；
 * 录音期间持有 MediaProjection 与 AudioRecord，把音频写入文件并发布到媒体库。
 */
public class RecordingService extends Service {

    public static final String ACTION_START = "com.tf.soundrecorder.action.START";
    public static final String ACTION_STOP = "com.tf.soundrecorder.action.STOP";
    /** 进入待机：显示常驻通知（以及悬浮按钮），随时可以一键起录。 */
    public static final String ACTION_IDLE = "com.tf.soundrecorder.action.IDLE";
    /** 等待系统授权，通知里提示不要离开。 */
    public static final String ACTION_PREPARING = "com.tf.soundrecorder.action.PREPARING";
    /** 设置变化（模式、悬浮窗开关）后刷新通知与悬浮按钮。 */
    public static final String ACTION_REFRESH = "com.tf.soundrecorder.action.REFRESH";

    public static final String EXTRA_MODE = "extra_mode";
    public static final String EXTRA_RESULT_CODE = "extra_result_code";
    public static final String EXTRA_RESULT_DATA = "extra_result_data";

    private static final String CHANNEL_ID = "recorder_quick_v2";
    private static final int NOTIFICATION_ID = 1001;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private NotificationManager notificationManager;
    private PowerManager.WakeLock wakeLock;
    private FloatingRecorder floating;

    private AudioCapture capture;
    private MediaProjection projection;
    private File tempFile;
    private int mode = RecorderState.MODE_SYSTEM;
    private boolean active;
    private String pendingText;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            long elapsed = System.currentTimeMillis() - RecorderState.getStartedAt();
            showState(getString(R.string.notification_recording,
                    getString(modeTitle()), formatDuration(elapsed)));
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
        floating = new FloatingRecorder(this, this::onFloatingToggled);
        createChannel();
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();

        if (ACTION_START.equals(action)) {
            if (!active) {
                mode = intent.getIntExtra(EXTRA_MODE, Prefs.mode(this));
                startCapture(intent);
            }
            return START_NOT_STICKY;
        }
        if (ACTION_STOP.equals(action)) {
            if (active) {
                executor.execute(this::stopRecording);
            } else {
                enterIdle();
            }
            return START_NOT_STICKY;
        }
        if (ACTION_PREPARING.equals(action)) {
            pendingText = getString(R.string.notification_waiting);
            enterIdle();
            return START_NOT_STICKY;
        }
        if (ACTION_REFRESH.equals(action)) {
            if (!active) {
                mode = Prefs.mode(this);
                enterIdle();
            }
            syncFloating();
            return START_NOT_STICKY;
        }

        // ACTION_IDLE：App 启动后进入待机，常驻通知 + 悬浮按钮
        if (!active) {
            mode = Prefs.mode(this);
            pendingText = null;
        }
        enterIdle();
        syncFloating();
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
        if (floating != null) {
            floating.hide();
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

    private int modeTitle() {
        switch (mode) {
            case RecorderState.MODE_MIC:
                return R.string.mode_mic_title;
            case RecorderState.MODE_MIX:
                return R.string.mode_mix_title;
            case RecorderState.MODE_APP:
                return R.string.mode_app_title;
            default:
                return R.string.mode_system_title;
        }
    }

    private void startCapture(Intent intent) {
        active = true;
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);

        // Android 14 起要求先进入前台服务，才能获取 MediaProjection
        showState(getString(R.string.notification_preparing));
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
            handler.post(() -> {
                if (floating != null) {
                    floating.setRecording(true);
                }
                showState(getString(R.string.notification_recording,
                        getString(modeTitle()), "00:00"));
                handler.post(ticker);
            });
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
        mode = Prefs.mode(this);
        pendingText = null;
        handler.post(() -> {
            if (floating != null) {
                floating.setRecording(false);
            }
            enterIdle();
            syncFloating();
        });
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
        mode = Prefs.mode(this);
        pendingText = null;
        handler.post(() -> {
            if (floating != null) {
                floating.setRecording(false);
            }
            enterIdle();
            syncFloating();
        });
    }

    /** 进入待机前台状态：常驻通知里显示「开始录音」。 */
    private void enterIdle() {
        if (active) {
            return;
        }
        showState(pendingText != null
                ? pendingText
                : getString(R.string.notification_quick_ready, getString(modeTitle())));
    }

    private void showState(String text) {
        Notification notification = buildNotification(text);
        try {
            if (active) {
                startForeground(NOTIFICATION_ID, notification, foregroundTypes());
            } else if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Exception e) {
            // 前台状态切换失败（如通知被系统禁用）时退回普通通知，按钮依然可用
            try {
                notificationManager.notify(NOTIFICATION_ID, notification);
            } catch (Exception ignored) {
            }
        }
    }

    private int foregroundTypes() {
        if (Build.VERSION.SDK_INT < 30) {
            return 0;
        }
        int type = 0;
        if (needsSystem()) {
            type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
        }
        if (needsMic()) {
            type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        }
        return type;
    }

    private void syncFloating() {
        if (floating == null) {
            return;
        }
        if (Prefs.floatEnabled(this) && Settings.canDrawOverlays(this)) {
            floating.show();
            floating.setRecording(active);
        } else {
            floating.hide();
        }
    }

    private void onFloatingToggled() {
        if (active) {
            executor.execute(this::stopRecording);
            return;
        }
        QuickLaunchActivity.start(this);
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
        // 渠道一旦创建，重要性就不能再改，所以升级时换新 id 并删掉旧渠道
        notificationManager.deleteNotificationChannel("recording");

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setShowBadge(false);
        channel.setDescription(getString(R.string.notification_channel_desc));
        notificationManager.createNotificationChannel(channel);
    }

    /**
     * 用自定义布局承载通知内容：新版安卓会把系统自带的动作按钮折叠起来，
     * 把按钮画进内容里，收起状态下也能直接看到并点击。
     */
    private Notification buildNotification(String text) {
        boolean recording = active;
        int actionTitle = recording ? R.string.notification_stop : R.string.notification_start;
        PendingIntent actionIntent = actionPendingIntent(recording);
        PendingIntent contentIntent = contentPendingIntent();

        RemoteViews compact = new RemoteViews(getPackageName(), R.layout.notification_recorder);
        RemoteViews expanded = new RemoteViews(getPackageName(), R.layout.notification_recorder_big);
        bindContentView(compact, text, getString(R.string.notification_hint_short),
                getString(actionTitle), actionIntent, contentIntent);
        bindContentView(expanded, text, getString(R.string.notification_hint),
                getString(actionTitle), actionIntent, contentIntent);

        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(recording ? R.string.notification_title : R.string.app_name))
                .setContentText(text)
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCustomContentView(compact)
                .setCustomBigContentView(expanded);
        if (Build.VERSION.SDK_INT >= 31) {
            // 不让系统把前台服务通知延迟十秒再显示
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return builder.build();
    }

    private void bindContentView(RemoteViews views, String text, String hint, String actionTitle,
                                 PendingIntent actionIntent, PendingIntent contentIntent) {
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        views.setTextViewText(R.id.notification_text, text);
        views.setTextColor(R.id.notification_text, night ? 0xFFE8EAED : 0xFF3C4043);
        views.setTextViewText(R.id.notification_hint, hint);
        views.setTextColor(R.id.notification_hint, night ? 0xFF9AA0A6 : 0xFF5F6368);
        views.setTextViewText(R.id.notification_action, actionTitle);
        views.setOnClickPendingIntent(R.id.notification_action, actionIntent);
        views.setOnClickPendingIntent(R.id.notification_root, contentIntent);
    }

    private PendingIntent actionPendingIntent(boolean recording) {
        if (recording) {
            Intent stopIntent = new Intent(this, RecordingService.class).setAction(ACTION_STOP);
            return PendingIntent.getService(this, 1, stopIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        Intent startIntent = new Intent(this, QuickLaunchActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(this, 2, startIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent contentPendingIntent() {
        Intent openIntent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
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
