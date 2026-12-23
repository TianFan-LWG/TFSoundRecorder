package com.tf.soundrecorder;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 录音文件仓库：录音先写到应用缓存目录，结束后发布到公共音乐目录，
 * 方便用户用系统文件管理器、音乐播放器找到。
 */
final class RecordingStore {

    static final String RELATIVE_PATH = Environment.DIRECTORY_MUSIC + "/TFSoundRecorder";

    static final class Item {
        long id;
        Uri uri;
        String name;
        long size;
        long dateAdded;
        long durationMs;

        long durationMs() {
            return durationMs;
        }
    }

    private RecordingStore() {
    }

    static Uri publish(Context context, File source, String displayName) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Audio.Media.DISPLAY_NAME, displayName);
        values.put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav");
        values.put(MediaStore.Audio.Media.RELATIVE_PATH, RELATIVE_PATH);
        values.put(MediaStore.Audio.Media.IS_PENDING, 1);

        Uri uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            throw new IOException(context.getString(R.string.err_media_insert_failed));
        }

        try (InputStream in = new FileInputStream(source);
             OutputStream out = resolver.openOutputStream(uri)) {
            if (out == null) {
                throw new IOException(context.getString(R.string.err_media_write_failed));
            }
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
        } catch (IOException e) {
            resolver.delete(uri, null, null);
            throw e;
        }

        ContentValues done = new ContentValues();
        done.put(MediaStore.Audio.Media.IS_PENDING, 0);
        resolver.update(uri, done, null, null);
        return uri;
    }

    static List<Item> list(Context context) {
        List<Item> items = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DATE_ADDED
        };
        String selection = MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ?";
        String[] args = { RELATIVE_PATH + "%" };
        String order = MediaStore.Audio.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection, selection, args, order)) {
            if (cursor == null) {
                return items;
            }
            while (cursor.moveToNext()) {
                Item item = new Item();
                item.id = cursor.getLong(0);
                item.name = cursor.getString(1);
                item.size = cursor.getLong(2);
                item.dateAdded = cursor.getLong(3);
                item.uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, item.id);
                item.durationMs = readDurationMs(context, item.uri, item.size);
                items.add(item);
            }
        } catch (Exception ignored) {
            // 查询失败时返回空列表
        }
        return items;
    }

    /**
     * 通过 WAV 文件头解析时长：不同录制质量的采样率与声道数不同，
     * 不能再按固定格式（44.1kHz 立体声）用文件大小反推。
     */
    private static long readDurationMs(Context context, Uri uri, long size) {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                return fallbackDurationMs(size);
            }
            byte[] header = new byte[64];
            int read = 0;
            while (read < header.length) {
                int count = in.read(header, read, header.length - read);
                if (count <= 0) {
                    break;
                }
                read += count;
            }
            if (read < 44) {
                return fallbackDurationMs(size);
            }
            int channels = (header[22] & 0xff) | ((header[23] & 0xff) << 8);
            int sampleRate = (header[24] & 0xff)
                    | ((header[25] & 0xff) << 8)
                    | ((header[26] & 0xff) << 16)
                    | ((header[27] & 0xff) << 24);
            long dataSize = (header[40] & 0xffL)
                    | ((header[41] & 0xffL) << 8)
                    | ((header[42] & 0xffL) << 16)
                    | ((header[43] & 0xffL) << 24);
            if (channels <= 0 || sampleRate <= 0 || dataSize <= 0) {
                return fallbackDurationMs(size);
            }
            long frames = dataSize / (channels * 2L);
            return frames * 1000L / sampleRate;
        } catch (Exception e) {
            return fallbackDurationMs(size);
        }
    }

    /** 解析失败时按 44.1kHz 立体声粗略估算。 */
    private static long fallbackDurationMs(long size) {
        long dataBytes = Math.max(0L, size - 44L);
        return dataBytes / 4L * 1000L / 44100L;
    }

    static void delete(Context context, Uri uri) {
        try {
            context.getContentResolver().delete(uri, null, null);
        } catch (Exception ignored) {
        }
    }
}
