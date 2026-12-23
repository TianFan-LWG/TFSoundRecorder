package com.tf.soundrecorder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * 极简 WAV（PCM 16bit）写入器，录音过程中会定期刷新文件头，
 * 这样即使进程被意外杀掉，已录到的内容也能正常播放。
 */
final class WavWriter {

    private static final int HEADER_SIZE = 44;
    private static final long HEADER_REFRESH_BYTES = 512 * 1024;

    private final RandomAccessFile file;
    private final int sampleRate;
    private final int channels;

    private long dataSize;
    private long lastRefresh;

    WavWriter(File target, int sampleRate, int channels) throws IOException {
        this.file = new RandomAccessFile(target, "rw");
        this.file.setLength(0);
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.dataSize = 0;
        this.lastRefresh = 0;
        writeHeader();
    }

    synchronized void write(short[] samples, int count) throws IOException {
        byte[] bytes = new byte[count * 2];
        for (int i = 0; i < count; i++) {
            short s = samples[i];
            bytes[i * 2] = (byte) (s & 0xff);
            bytes[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
        }
        file.seek(HEADER_SIZE + dataSize);
        file.write(bytes);
        dataSize += bytes.length;
        if (dataSize - lastRefresh >= HEADER_REFRESH_BYTES) {
            long end = HEADER_SIZE + dataSize;
            writeHeader();
            file.seek(end);
            lastRefresh = dataSize;
        }
    }

    synchronized void close() {
        try {
            long end = HEADER_SIZE + dataSize;
            file.seek(0);
            writeHeader();
            file.setLength(end);
            file.close();
        } catch (IOException ignored) {
            // 关闭失败无需处理
        }
    }

    private void writeHeader() throws IOException {
        int byteRate = sampleRate * channels * 2;
        long riffSize = 36 + dataSize;

        file.seek(0);
        file.writeBytes("RIFF");
        writeIntLE((int) riffSize);
        file.writeBytes("WAVE");
        file.writeBytes("fmt ");
        writeIntLE(16);
        writeShortLE((short) 1);
        writeShortLE((short) channels);
        writeIntLE(sampleRate);
        writeIntLE(byteRate);
        writeShortLE((short) (channels * 2));
        writeShortLE((short) 16);
        file.writeBytes("data");
        writeIntLE((int) dataSize);
    }

    private void writeIntLE(int value) throws IOException {
        file.write(value & 0xff);
        file.write((value >> 8) & 0xff);
        file.write((value >> 16) & 0xff);
        file.write((value >> 24) & 0xff);
    }

    private void writeShortLE(short value) throws IOException {
        file.write(value & 0xff);
        file.write((value >> 8) & 0xff);
    }
}
