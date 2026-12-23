package com.tf.soundrecorder;

import android.os.Handler;
import android.os.Looper;

/**
 * 进程内的录音状态共享：Service 负责写入，Activity 负责展示。
 */
public final class RecorderState {

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_MIC = 1;
    public static final int MODE_MIX = 2;
    public static final int MODE_APP = 3;

    public interface Listener {
        void onRecorderStateChanged();
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile boolean recording;
    private static volatile long startedAt;
    private static volatile String pendingMessage;
    private static volatile String pendingError;
    private static volatile Listener listener;

    private RecorderState() {
    }

    public static void setListener(Listener l) {
        listener = l;
    }

    public static boolean isRecording() {
        return recording;
    }

    public static long getStartedAt() {
        return startedAt;
    }

    public static String takeMessage() {
        String m = pendingMessage;
        pendingMessage = null;
        return m;
    }

    public static String takeError() {
        String e = pendingError;
        pendingError = null;
        return e;
    }

    static void setRecording(boolean value) {
        recording = value;
        startedAt = value ? System.currentTimeMillis() : 0L;
        notifyChanged();
    }

    static void postMessage(String message) {
        pendingMessage = message;
        notifyChanged();
    }

    static void postError(String error) {
        pendingError = error;
        recording = false;
        startedAt = 0L;
        notifyChanged();
    }

    private static void notifyChanged() {
        final Listener l = listener;
        if (l == null) {
            return;
        }
        MAIN.post(l::onRecorderStateChanged);
    }
}
