package com.tf.soundrecorder;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;

import java.io.File;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 采集引擎：系统声音（AudioPlaybackCapture）、麦克风，以及两者的混音。
 * 输出 16bit PCM 的 WAV 文件，采样率与声道数由「录制质量」设置决定。
 */
final class AudioCapture {

    private static final int FRAMES_PER_READ = 1024;
    private static final float MIX_GAIN = 0.85f;
    private static final int QUEUE_CAPACITY = 64;

    private final Context context;
    private final int mode;
    private final MediaProjection projection;
    private final File outputFile;
    private final int sampleRate;
    private final int outChannels;

    private final ArrayBlockingQueue<short[]> systemQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final ArrayBlockingQueue<short[]> micQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final AtomicInteger activePumps = new AtomicInteger();

    private AudioRecord systemRecord;
    private AudioRecord micRecord;
    private Thread systemThread;
    private Thread micThread;
    private Thread writerThread;
    private WavWriter writer;

    private volatile boolean running;
    private volatile long framesWritten;

    AudioCapture(Context context, int mode, MediaProjection projection, File outputFile,
                 int sampleRate, int outChannels) {
        this.context = context;
        this.mode = mode;
        this.projection = projection;
        this.outputFile = outputFile;
        this.sampleRate = sampleRate;
        this.outChannels = outChannels;
    }

    boolean needsSystem() {
        return mode == RecorderState.MODE_SYSTEM || mode == RecorderState.MODE_MIX || mode == RecorderState.MODE_APP;
    }

    boolean needsMic() {
        return mode == RecorderState.MODE_MIC || mode == RecorderState.MODE_MIX;
    }

    long getFramesWritten() {
        return framesWritten;
    }

    void start() throws Exception {
        try {
            if (needsSystem()) {
                systemRecord = createSystemRecord();
                if (systemRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                    throw new IllegalStateException(context.getString(R.string.err_system_capture_init));
                }
            }
            if (needsMic()) {
                micRecord = createMicRecord();
                if (micRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                    throw new IllegalStateException(context.getString(R.string.err_mic_init));
                }
            }
            writer = new WavWriter(outputFile, sampleRate, outChannels);
        } catch (Exception e) {
            releaseRecorders();
            if (writer != null) {
                writer.close();
                writer = null;
            }
            throw e;
        }

        running = true;

        writerThread = new Thread(this::writeLoop, "wav-writer");
        writerThread.start();

        if (systemRecord != null) {
            systemRecord.startRecording();
            systemThread = new Thread(() -> pump(systemRecord, systemQueue, 2), "pump-system");
            systemThread.start();
        }
        if (micRecord != null) {
            micRecord.startRecording();
            micThread = new Thread(() -> pump(micRecord, micQueue, 1), "pump-mic");
            micThread.start();
        }
    }

    void stop() {
        if (!running && writer == null) {
            return;
        }
        running = false;

        // 停止 AudioRecord 以解除读取阻塞
        try {
            if (systemRecord != null) {
                systemRecord.stop();
            }
        } catch (Exception ignored) {
        }
        try {
            if (micRecord != null) {
                micRecord.stop();
            }
        } catch (Exception ignored) {
        }

        join(systemThread, 2000);
        join(micThread, 2000);
        join(writerThread, 5000);

        releaseRecorders();
    }

    private void join(Thread thread, long timeoutMs) {
        if (thread == null || thread == Thread.currentThread()) {
            return;
        }
        try {
            thread.join(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private AudioRecord createSystemRecord() {
        AudioPlaybackCaptureConfiguration config = new AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build();

        AudioFormat format = new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                .build();

        int bufferSize = bufferSize(AudioFormat.CHANNEL_IN_STEREO);

        return new AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setAudioPlaybackCaptureConfig(config)
                .build();
    }

    private AudioRecord createMicRecord() {
        AudioFormat format = new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build();

        int bufferSize = bufferSize(AudioFormat.CHANNEL_IN_MONO);

        return new AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .build();
    }

    private int bufferSize(int channelMask) {
        int min = AudioRecord.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) {
            min = sampleRate;
        }
        return Math.max(min * 2, FRAMES_PER_READ * 4 * 2);
    }

    private void pump(AudioRecord record, ArrayBlockingQueue<short[]> queue, int channels) {
        activePumps.incrementAndGet();
        try {
            short[] buffer = new short[FRAMES_PER_READ * channels];
            while (running) {
                int read = record.read(buffer, 0, buffer.length);
                if (read > 0) {
                    if (!queue.offer(Arrays.copyOf(buffer, read))) {
                        // 写入端落后时丢弃，避免采集线程被阻塞
                    }
                } else if (read < 0) {
                    break;
                }
            }
        } catch (Exception ignored) {
            // 录制被中断时读操作可能抛异常，直接结束采集线程
        } finally {
            activePumps.decrementAndGet();
        }
    }

    private void writeLoop() {
        boolean useSystem = needsSystem();
        boolean useMic = needsMic();
        short[] out = new short[FRAMES_PER_READ * outChannels];
        try {
            while (true) {
                boolean drained = !running && activePumps.get() == 0 && systemQueue.isEmpty() && micQueue.isEmpty();
                if (drained) {
                    break;
                }

                short[] sys = null;
                short[] mic = null;
                try {
                    if (useSystem) {
                        sys = systemQueue.poll(4, TimeUnit.MILLISECONDS);
                    } else if (useMic) {
                        mic = micQueue.poll(4, TimeUnit.MILLISECONDS);
                    }
                    if (useSystem && useMic) {
                        mic = micQueue.poll();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }

                if (sys == null && mic == null) {
                    continue;
                }

                int sysFrames = sys == null ? 0 : sys.length / 2;
                int micFrames = mic == null ? 0 : mic.length;
                int frames = Math.max(sysFrames, micFrames);
                if (frames <= 0) {
                    continue;
                }
                if (out.length < frames * outChannels) {
                    out = new short[frames * outChannels];
                }

                for (int f = 0; f < frames; f++) {
                    float left = 0f;
                    float right = 0f;
                    if (f < sysFrames) {
                        left += sys[f * 2] / 32768f * MIX_GAIN;
                        right += sys[f * 2 + 1] / 32768f * MIX_GAIN;
                    }
                    if (f < micFrames) {
                        float m = mic[f] / 32768f * MIX_GAIN;
                        left += m;
                        right += m;
                    }
                    if (outChannels == 1) {
                        // 单声道：左右声道取平均，避免下混后削波
                        out[f] = toPcm16((left + right) * 0.5f);
                    } else {
                        out[f * 2] = toPcm16(left);
                        out[f * 2 + 1] = toPcm16(right);
                    }
                }

                writer.write(out, frames * outChannels);
                framesWritten += frames;
            }
        } catch (Exception ignored) {
            // 写文件失败（如空间不足）时结束录制
        } finally {
            if (writer != null) {
                writer.close();
            }
        }
    }

    private short toPcm16(float sample) {
        if (sample > 0.999f) {
            sample = 0.999f;
        } else if (sample < -0.999f) {
            sample = -0.999f;
        }
        return (short) (sample * 32767f);
    }

    private void releaseRecorders() {
        if (systemRecord != null) {
            try {
                systemRecord.release();
            } catch (Exception ignored) {
            }
            systemRecord = null;
        }
        if (micRecord != null) {
            try {
                micRecord.release();
            } catch (Exception ignored) {
            }
            micRecord = null;
        }
    }
}
