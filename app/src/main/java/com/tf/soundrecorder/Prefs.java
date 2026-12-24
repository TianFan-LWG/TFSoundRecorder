package com.tf.soundrecorder;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 应用设置：界面语言、录制质量、上次使用的录制模式。
 */
final class Prefs {

    static final String NAME = "settings";

    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_QUALITY = "quality";
    private static final String KEY_MODE = "mode";
    private static final String KEY_TILE_PROMPTED = "tile_prompted";
    private static final String KEY_NOTIFY_PROMPTED = "notify_prompted";
    private static final String KEY_FLOAT_ENABLED = "float_enabled";

    static final String LANGUAGE_SYSTEM = "system";
    static final String LANGUAGE_ZH = "zh";
    static final String LANGUAGE_EN = "en";

    /** 标准：44.1kHz / 立体声。 */
    static final int QUALITY_STANDARD = 0;
    /** 高质量：48kHz / 立体声。 */
    static final int QUALITY_HIGH = 1;
    /** 小体积：44.1kHz / 单声道。 */
    static final int QUALITY_COMPACT = 2;

    private Prefs() {
    }

    private static SharedPreferences get(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static String language(Context context) {
        String value = get(context).getString(KEY_LANGUAGE, LANGUAGE_SYSTEM);
        if (LANGUAGE_ZH.equals(value) || LANGUAGE_EN.equals(value)) {
            return value;
        }
        return LANGUAGE_SYSTEM;
    }

    static void setLanguage(Context context, String value) {
        get(context).edit().putString(KEY_LANGUAGE, value).apply();
    }

    static int quality(Context context) {
        int value = get(context).getInt(KEY_QUALITY, QUALITY_STANDARD);
        if (value < QUALITY_STANDARD || value > QUALITY_COMPACT) {
            return QUALITY_STANDARD;
        }
        return value;
    }

    static void setQuality(Context context, int value) {
        get(context).edit().putInt(KEY_QUALITY, value).apply();
    }

    /** 质量档位对应的采样率。 */
    static int sampleRate(int quality) {
        return quality == QUALITY_HIGH ? 48000 : 44100;
    }

    /** 质量档位对应的输出声道数。 */
    static int channels(int quality) {
        return quality == QUALITY_COMPACT ? 1 : 2;
    }

    static int mode(Context context) {
        int value = get(context).getInt(KEY_MODE, RecorderState.MODE_SYSTEM);
        if (value < RecorderState.MODE_SYSTEM || value > RecorderState.MODE_APP) {
            return RecorderState.MODE_SYSTEM;
        }
        return value;
    }

    static void setMode(Context context, int value) {
        get(context).edit().putInt(KEY_MODE, value).apply();
    }

    /** 是否已经为「添加到快捷面板」提示过一次，避免每次启动都弹窗。 */
    static boolean tilePrompted(Context context) {
        return get(context).getBoolean(KEY_TILE_PROMPTED, false);
    }

    static void setTilePrompted(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_TILE_PROMPTED, value).apply();
    }

    /** 是否已经主动申请过一次通知权限，避免反复弹窗。 */
    static boolean notifyPrompted(Context context) {
        return get(context).getBoolean(KEY_NOTIFY_PROMPTED, false);
    }

    static void setNotifyPrompted(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_NOTIFY_PROMPTED, value).apply();
    }

    /** 设置里的「悬浮窗」开关。 */
    static boolean floatEnabled(Context context) {
        return get(context).getBoolean(KEY_FLOAT_ENABLED, false);
    }

    static void setFloatEnabled(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_FLOAT_ENABLED, value).apply();
    }
}
