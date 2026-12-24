package com.tf.soundrecorder;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

/**
 * 快捷入口（通知按钮、快捷磁贴、悬浮按钮）共用的透明中转页：
 * 检查录音权限，必要时发起系统声音授权，然后启动录音服务并立即退出，不显示界面。
 */
public class QuickLaunchActivity extends Activity {

    private static final int REQ_PROJECTION = 3001;

    private int mode = RecorderState.MODE_SYSTEM;

    static void start(Context context) {
        context.startActivity(new Intent(context, QuickLaunchActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (RecorderState.isRecording()) {
            finish();
            return;
        }

        mode = Prefs.mode(this);

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.tile_need_permission, Toast.LENGTH_LONG).show();
            openApp();
            return;
        }

        if (mode == RecorderState.MODE_APP && Build.VERSION.SDK_INT < 34) {
            Toast.makeText(this, R.string.toast_app_needs_14, Toast.LENGTH_LONG).show();
            openApp();
            return;
        }

        notifyPreparing();
        if (needsSystem()) {
            requestProjection();
        } else {
            startRecording(null);
        }
    }

    /** 让通知栏先显示「等待系统确认」，避免看起来像卡住。 */
    private void notifyPreparing() {
        startForegroundService(new Intent(this, RecordingService.class)
                .setAction(RecordingService.ACTION_PREPARING));
    }

    private void restoreIdle() {
        startForegroundService(new Intent(this, RecordingService.class)
                .setAction(RecordingService.ACTION_IDLE));
    }

    private void openApp() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PROJECTION) {
            return;
        }
        if (resultCode == RESULT_OK && data != null) {
            startRecording(data);
        } else {
            restoreIdle();
            Toast.makeText(this, R.string.toast_projection_cancelled, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void startRecording(Intent data) {
        Intent intent = new Intent(this, RecordingService.class)
                .setAction(RecordingService.ACTION_START)
                .putExtra(RecordingService.EXTRA_MODE, mode);
        if (data != null) {
            intent.putExtra(RecordingService.EXTRA_RESULT_CODE, RESULT_OK);
            intent.putExtra(RecordingService.EXTRA_RESULT_DATA, data);
        }
        startForegroundService(intent);
        finish();
    }
}
