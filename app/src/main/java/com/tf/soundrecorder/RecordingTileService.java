package com.tf.soundrecorder;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * 状态栏快捷磁贴：一键开始 / 停止录音，无需回到 App。
 */
public class RecordingTileService extends TileService {

    /** 录音状态变化后刷新磁贴显示（否则磁贴要等下次下拉才更新）。 */
    static void requestRefresh(Context context) {
        try {
            requestListeningState(context, new ComponentName(context, RecordingTileService.class));
        } catch (Exception ignored) {
            // 磁贴未被添加到快捷面板时调用可能失败，忽略即可
        }
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (RecorderState.isRecording()) {
            startService(new Intent(this, RecordingService.class).setAction(RecordingService.ACTION_STOP));
            updateTile();
            return;
        }

        Intent launch = new Intent(this, QuickLaunchActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pendingIntent);
        } else {
            startActivityAndCollapse(launch);
        }
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean recording = RecorderState.isRecording();
        tile.setState(recording ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(getString(recording ? R.string.tile_label_stop : R.string.tile_label_record));
        tile.setIcon(Icon.createWithResource(this,
                recording ? R.drawable.ic_tile_stop : R.drawable.ic_tile_record));
        tile.updateTile();
    }
}
