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

        long durationMs() {
            long dataBytes = Math.max(0L, size - 44L);
            long frames = dataBytes / (2L * 2L);
            return frames * 1000L / AudioCapture.SAMPLE_RATE;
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
                items.add(item);
            }
        } catch (Exception ignored) {
            // 查询失败时返回空列表
        }
        return items;
    }

    static void delete(Context context, Uri uri) {
        try {
            context.getContentResolver().delete(uri, null, null);
        } catch (Exception ignored) {
        }
    }
}
