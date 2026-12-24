package com.tf.soundrecorder;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements RecorderState.Listener {

    private static final int REQ_PERMISSIONS = 2001;
    private static final int REQ_PROJECTION = 2002;
    private static final int REQ_NOTIFY = 2003;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final List<View> modeCards = new ArrayList<>();

    private View cardSystem;
    private View cardMic;
    private View cardMix;
    private View cardApp;
    private TextView timerText;
    private TextView statusText;
    private TextView recordButton;
    private TextView hintText;
    private TextView emptyText;
    private LinearLayout listContainer;

    private int mode = RecorderState.MODE_SYSTEM;
    private String appliedLanguage = Prefs.LANGUAGE_SYSTEM;

    private MediaPlayer player;
    private TextView playingButton;
    private long playingId = -1L;

    private boolean tileRequestInFlight;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (RecorderState.isRecording()) {
                long elapsed = System.currentTimeMillis() - RecorderState.getStartedAt();
                timerText.setText(formatDuration(elapsed));
                handler.postDelayed(this, 500);
            }
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        appliedLanguage = Prefs.language(newBase);
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cardSystem = findViewById(R.id.card_system);
        cardMic = findViewById(R.id.card_mic);
        cardMix = findViewById(R.id.card_mix);
        cardApp = findViewById(R.id.card_app);
        timerText = findViewById(R.id.timer);
        statusText = findViewById(R.id.status);
        recordButton = findViewById(R.id.btn_record);
        hintText = findViewById(R.id.hint);
        emptyText = findViewById(R.id.empty);
        listContainer = findViewById(R.id.list_container);

        modeCards.add(cardSystem);
        modeCards.add(cardMic);
        modeCards.add(cardMix);
        modeCards.add(cardApp);

        cardSystem.setOnClickListener(v -> onModeSelected(RecorderState.MODE_SYSTEM));
        cardMic.setOnClickListener(v -> onModeSelected(RecorderState.MODE_MIC));
        cardMix.setOnClickListener(v -> onModeSelected(RecorderState.MODE_MIX));
        cardApp.setOnClickListener(v -> onModeSelected(RecorderState.MODE_APP));

        recordButton.setOnClickListener(v -> onRecordButtonClicked());
        findViewById(R.id.btn_settings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));

        selectMode(Prefs.mode(this));
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Android 13 以下语言由本应用自行处理，从设置页返回时需要重建界面
        if (!appliedLanguage.equals(Prefs.language(this))) {
            recreate();
            return;
        }
        RecorderState.setListener(this);
        updateUi();
        refreshList();
        startQuickService(RecordingService.ACTION_IDLE);
        if (RecorderState.isRecording()) {
            handler.post(ticker);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (maybeRequestNotificationPermission()) {
            // 先处理通知权限，结果回来后再提示添加磁贴
            return;
        }
        offerQuickTile();
    }

    /** Android 13 起首次启动主动申请通知权限；被拒绝时不阻塞任何功能，只提示一次。 */
    private boolean maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33 || Prefs.notifyPrompted(this)) {
            return false;
        }
        Prefs.setNotifyPrompted(this, true);
        if (hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            return false;
        }
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
        return true;
    }

    private void startQuickService(String action) {
        try {
            startForegroundService(new Intent(this, RecordingService.class).setAction(action));
        } catch (Exception ignored) {
            // 系统限制后台启动前台服务时静默失败，不影响 App 内直接录音
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        RecorderState.setListener(null);
        handler.removeCallbacks(ticker);
    }

    @Override
    protected void onDestroy() {
        stopPlayback();
        super.onDestroy();
    }

    @Override
    public void onRecorderStateChanged() {
        updateUi();

        String error = RecorderState.takeError();
        if (error != null) {
            toast(error);
        }
        String message = RecorderState.takeMessage();
        if (message != null) {
            toast(message);
            refreshList();
        }
        if (RecorderState.isRecording()) {
            handler.removeCallbacks(ticker);
            handler.post(ticker);
        }
    }

    /**
     * 首次启动时把「录音」磁贴放进下拉快捷面板：
     * Android 13 起可直接请求系统弹出添加提示；更低版本只能提示用户手动添加。
     */
    private void offerQuickTile() {
        if (tileRequestInFlight || Prefs.tilePrompted(this)) {
            return;
        }
        if (Build.VERSION.SDK_INT < 33) {
            Prefs.setTilePrompted(this, true);
            toast(getString(R.string.tile_add_manual_hint));
            return;
        }
        StatusBarManager manager = getSystemService(StatusBarManager.class);
        if (manager == null) {
            return;
        }
        tileRequestInFlight = true;
        manager.requestAddTileService(
                new ComponentName(this, RecordingTileService.class),
                getString(R.string.tile_label_record),
                Icon.createWithResource(this, R.drawable.ic_tile_record),
                getMainExecutor(),
                resultCode -> {
                    tileRequestInFlight = false;
                    if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                        Prefs.setTilePrompted(this, true);
                        toast(getString(R.string.tile_added_hint));
                    } else if (resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                            || resultCode == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED) {
                        Prefs.setTilePrompted(this, true);
                    }
                    // 其它结果（如界面不在前台）不记录，下次打开 App 再尝试
                });
    }

    private void onModeSelected(int selected) {
        if (RecorderState.isRecording()) {
            toast(getString(R.string.toast_stop_first));
            return;
        }
        if (selected == RecorderState.MODE_APP && Build.VERSION.SDK_INT < 34) {
            toast(getString(R.string.toast_app_needs_14));
            return;
        }
        selectMode(selected);
        // 让常驻通知里的模式名称跟着变
        startQuickService(RecordingService.ACTION_REFRESH);
    }

    private void selectMode(int selected) {
        mode = selected;
        Prefs.setMode(this, selected);
        for (int i = 0; i < modeCards.size(); i++) {
            modeCards.get(i).setSelected(i == selected);
        }
        if (selected == RecorderState.MODE_SYSTEM) {
            hintText.setText(R.string.hint_system);
        } else if (selected == RecorderState.MODE_APP) {
            hintText.setText(R.string.hint_app);
        } else {
            hintText.setText(R.string.hint_default);
        }
    }

    private void onRecordButtonClicked() {
        if (RecorderState.isRecording()) {
            statusText.setText(R.string.status_saving);
            startService(new Intent(this, RecordingService.class)
                    .setAction(RecordingService.ACTION_STOP));
            return;
        }

        if (mode == RecorderState.MODE_APP && Build.VERSION.SDK_INT < 34) {
            toast(getString(R.string.toast_app_needs_14));
            return;
        }

        List<String> missing = new ArrayList<>();
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            missing.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT >= 33 && !hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!missing.isEmpty()) {
            requestPermissions(missing.toArray(new String[0]), REQ_PERMISSIONS);
            return;
        }
        proceedStart();
    }

    private void proceedStart() {
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            toast(getString(R.string.toast_no_record_permission));
            return;
        }
        if (needsSystem()) {
            requestProjection();
        } else {
            startRecordingService(Activity.RESULT_OK, null);
        }
    }

    private boolean needsSystem() {
        return mode == RecorderState.MODE_SYSTEM || mode == RecorderState.MODE_MIX || mode == RecorderState.MODE_APP;
    }

    private void requestProjection() {
        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        Intent intent;
        if (Build.VERSION.SDK_INT >= 34) {
            MediaProjectionConfig config = mode == RecorderState.MODE_APP
                    ? MediaProjectionConfig.createConfigForUserChoice()
                    : MediaProjectionConfig.createConfigForDefaultDisplay();
            intent = manager.createScreenCaptureIntent(config);
        } else {
            intent = manager.createScreenCaptureIntent();
        }
        startActivityForResult(intent, REQ_PROJECTION);
    }

    private void startRecordingService(int resultCode, Intent data) {
        Intent intent = new Intent(this, RecordingService.class)
                .setAction(RecordingService.ACTION_START)
                .putExtra(RecordingService.EXTRA_MODE, mode);
        if (data != null) {
            intent.putExtra(RecordingService.EXTRA_RESULT_CODE, resultCode);
            intent.putExtra(RecordingService.EXTRA_RESULT_DATA, data);
        }
        statusText.setText(R.string.status_starting);
        startForegroundService(intent);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PROJECTION) {
            return;
        }
        if (resultCode == Activity.RESULT_OK && data != null) {
            startRecordingService(resultCode, data);
        } else {
            toast(getString(R.string.toast_projection_cancelled));
            statusText.setText(R.string.ready);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFY) {
            if (hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
                startQuickService(RecordingService.ACTION_IDLE);
            } else {
                toast(getString(R.string.toast_notification_denied));
            }
            offerQuickTile();
            return;
        }
        if (requestCode != REQ_PERMISSIONS) {
            return;
        }
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            proceedStart();
        } else {
            toast(getString(R.string.toast_need_record_permission));
        }
    }

    private boolean hasPermission(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void updateUi() {
        boolean recording = RecorderState.isRecording();
        if (recording) {
            statusText.setText(R.string.recording);
            recordButton.setText(R.string.stop);
            recordButton.setBackgroundResource(R.drawable.bg_record_active);
            handler.removeCallbacks(ticker);
            handler.post(ticker);
        } else {
            statusText.setText(R.string.ready);
            recordButton.setText(R.string.start);
            recordButton.setBackgroundResource(R.drawable.bg_record_idle);
            timerText.setText("00:00");
        }
        for (View card : modeCards) {
            card.setAlpha(recording ? 0.55f : 1f);
        }
    }

    private void refreshList() {
        new Thread(() -> {
            List<RecordingStore.Item> items = RecordingStore.list(this);
            handler.post(() -> renderList(items));
        }, "list-recordings").start();
    }

    private void renderList(List<RecordingStore.Item> items) {
        listContainer.removeAllViews();
        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);

        for (RecordingStore.Item item : items) {
            View row = getLayoutInflater().inflate(R.layout.item_recording, listContainer, false);
            TextView name = row.findViewById(R.id.item_name);
            TextView meta = row.findViewById(R.id.item_meta);
            TextView playButton = row.findViewById(R.id.btn_play);
            TextView shareButton = row.findViewById(R.id.btn_share);
            TextView deleteButton = row.findViewById(R.id.btn_delete);

            name.setText(item.name);
            meta.setText(formatDuration(item.durationMs()) + "  ·  " + formatSize(item.size)
                    + "  ·  " + formatDate(item.dateAdded));

            if (playingId == item.id && player != null && player.isPlaying()) {
                playButton.setText(R.string.action_pause);
            }

            playButton.setOnClickListener(v -> togglePlayback(item, playButton));
            shareButton.setOnClickListener(v -> share(item));
            deleteButton.setOnClickListener(v -> confirmDelete(item));
            listContainer.addView(row);
        }
    }

    private void togglePlayback(RecordingStore.Item item, TextView button) {
        if (playingId == item.id && player != null) {
            if (player.isPlaying()) {
                player.pause();
                button.setText(R.string.action_play);
            } else {
                player.start();
                button.setText(R.string.action_pause);
            }
            return;
        }

        stopPlayback();
        try {
            MediaPlayer mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            mediaPlayer.setDataSource(this, item.uri);
            mediaPlayer.setOnCompletionListener(mp -> stopPlayback());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                stopPlayback();
                toast(getString(R.string.toast_play_failed));
                return true;
            });
            mediaPlayer.prepare();
            mediaPlayer.start();

            player = mediaPlayer;
            playingId = item.id;
            playingButton = button;
            button.setText(R.string.action_pause);
        } catch (Exception e) {
            stopPlayback();
            toast(getString(R.string.toast_cannot_play));
        }
    }

    private void stopPlayback() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            player.release();
            player = null;
        }
        if (playingButton != null) {
            playingButton.setText(R.string.action_play);
            playingButton = null;
        }
        playingId = -1L;
    }

    private void share(RecordingStore.Item item) {
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("audio/x-wav")
                .putExtra(Intent.EXTRA_STREAM, item.uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(send, getString(R.string.chooser_share)));
        } catch (Exception e) {
            toast(getString(R.string.toast_no_share_target));
        }
    }

    private void confirmDelete(RecordingStore.Item item) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(R.string.delete_title)
                .setMessage(R.string.delete_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    if (playingId == item.id) {
                        stopPlayback();
                    }
                    RecordingStore.delete(this, item.uri);
                    refreshList();
                })
                .show();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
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

    private String formatSize(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        return String.format(Locale.US, "%.1f MB", mb);
    }

    private String formatDate(long epochSeconds) {
        return new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                .format(new Date(epochSeconds * 1000L));
    }
}
