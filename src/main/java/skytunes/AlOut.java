package skytunes;

import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.function.BooleanSupplier;

final class AlOut {
    private static final int BUFFERS = 6;

    private final int source;
    private final int[] buffers = new int[BUFFERS];
    private final ArrayDeque<Integer> free = new ArrayDeque<>();
    private final ArrayDeque<Integer> queuedFrames = new ArrayDeque<>();
    private final int format;
    private final int rate;
    private final int channels;
    private ByteBuffer direct = ByteBuffer.allocateDirect(1 << 16).order(ByteOrder.nativeOrder());
    private long framesDone = 0;
    private boolean pausedFlag = false;
    private boolean closed = false;

    AlOut(int rate, int channels) {
        this.rate = rate;
        this.channels = channels;
        this.format = channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
        source = AL10.alGenSources();
        for (int i = 0; i < BUFFERS; i++) {
            buffers[i] = AL10.alGenBuffers();
            free.add(buffers[i]);
        }
        AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(source, AL10.AL_POSITION, 0f, 0f, 0f);
        AL10.alSourcei(source, AL10.AL_LOOPING, AL10.AL_FALSE);
    }

    synchronized void setGain(float gain) {
        if (!closed) AL10.alSourcef(source, AL10.AL_GAIN, gain);
    }

    synchronized void setPaused(boolean p) {
        if (closed || p == pausedFlag) return;
        pausedFlag = p;
        int st = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
        if (p) {
            if (st == AL10.AL_PLAYING) AL10.alSourcePause(source);
        } else {
            if (st == AL10.AL_PAUSED || (st == AL10.AL_INITIAL && !queuedFrames.isEmpty())) {
                AL10.alSourcePlay(source);
            }
        }
    }

    private void reclaim() {
        int processed = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED);
        while (processed-- > 0) {
            int b = AL10.alSourceUnqueueBuffers(source);
            free.add(b);
            Integer n = queuedFrames.pollFirst();
            if (n != null) framesDone += n;
        }
    }

    boolean write(byte[] pcm, int len, BooleanSupplier cancelled) throws InterruptedException {
        while (true) {
            synchronized (this) {
                if (closed) return false;
                reclaim();
                Integer b = free.pollFirst();
                if (b != null) {
                    if (direct.capacity() < len) {
                        direct = ByteBuffer.allocateDirect(len).order(ByteOrder.nativeOrder());
                    }
                    direct.clear();
                    direct.put(pcm, 0, len);
                    direct.flip();
                    AL10.alBufferData(b, format, direct, rate);
                    AL10.alSourceQueueBuffers(source, b);
                    queuedFrames.addLast(len / (2 * channels));
                    int st = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
                    if (st != AL10.AL_PLAYING && !pausedFlag) AL10.alSourcePlay(source);
                    return true;
                }
            }
            if (cancelled.getAsBoolean()) return false;
            setPaused(MusicEngine.isPaused());
            Thread.sleep(10);
        }
    }

    void awaitEnd(BooleanSupplier cancelled) throws InterruptedException {
        while (!cancelled.getAsBoolean()) {
            setPaused(MusicEngine.isPaused());
            synchronized (this) {
                if (closed) return;
                int st = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
                if (st == AL10.AL_STOPPED || (st == AL10.AL_INITIAL && queuedFrames.isEmpty())) return;
            }
            Thread.sleep(50);
        }
    }

    synchronized long positionMs() {
        if (closed) return 0;
        float off = AL10.alGetSourcef(source, AL11.AL_SEC_OFFSET);
        return (long) (framesDone * 1000.0 / rate + off * 1000.0);
    }

    synchronized void close() {
        if (closed) return;
        closed = true;
        try {
            AL10.alSourceStop(source);
            AL10.alSourcei(source, AL10.AL_BUFFER, 0);
            AL10.alDeleteSources(source);
            for (int b : buffers) AL10.alDeleteBuffers(b);
        } catch (Throwable ignored) {
        }
    }
}
