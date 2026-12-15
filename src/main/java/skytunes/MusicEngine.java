package skytunes;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/** Biblioteca + reproducción de MP3 en un hilo aparte. */
public final class MusicEngine {
    private static final Logger LOG = LoggerFactory.getLogger("skytunes");
    private static final Random RNG = new Random();

    public static final List<Track> tracks = new CopyOnWriteArrayList<>();

    private static volatile int current = -1;
    private static volatile boolean playing = false;
    private static volatile boolean paused = false;
    private static volatile int generation = 0;
    private static volatile SourceDataLine activeLine;

    private MusicEngine() {}

    public static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("skytunes");
    }

    public static boolean isPlaying() { return playing; }
    public static boolean isPaused() { return paused; }

    public static Track currentTrack() {
        int i = current;
        return (i >= 0 && i < tracks.size()) ? tracks.get(i) : null;
    }

    public static long positionMs() {
        SourceDataLine l = activeLine;
        return l == null ? 0 : l.getMicrosecondPosition() / 1000;
    }

    /** Lee la carpeta .minecraft/skytunes (la crea si no existe). */
    public static synchronized void scan() {
        Track cur = currentTrack();
        Map<Path, Track> old = new HashMap<>();
        for (Track t : tracks) old.put(t.file, t);

        List<Track> found = new ArrayList<>();
        try {
            Files.createDirectories(dir());
            try (Stream<Path> s = Files.list(dir())) {
                s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".mp3"))
                        .sorted(Comparator.comparing((Path p) -> p.getFileName().toString().toLowerCase()))
                        .forEach(p -> found.add(old.getOrDefault(p, new Track(p))));
            }
        } catch (IOException e) {
            LOG.warn("No se pudo leer la carpeta de música", e);
        }
        tracks.clear();
        tracks.addAll(found);

        current = -1;
        if (cur != null) {
            for (int i = 0; i < tracks.size(); i++) {
                if (tracks.get(i).file.equals(cur.file)) current = i;
            }
        }
        if (current == -1 && playing) stop();
    }

    public static synchronized void play(int index) {
        if (index < 0 || index >= tracks.size()) return;
        int gen = ++generation;
        closeActive();
        current = index;
        playing = true;
        paused = false;
        Track t = tracks.get(index);
        Thread th = new Thread(() -> run(t, gen), "SkyTunes-Player");
        th.setDaemon(true);
        th.start();
    }

    public static synchronized void stop() {
        generation++;
        closeActive();
        playing = false;
        paused = false;
    }

    public static synchronized void togglePause() {
        if (!playing) {
            if (current >= 0) play(current);
            else if (!tracks.isEmpty()) play(Config.shuffle ? RNG.nextInt(tracks.size()) : 0);
            return;
        }
        paused = !paused;
    }

    public static synchronized void next() {
        int n = tracks.size();
        if (n == 0) return;
        int idx;
        if (Config.shuffle && n > 1) {
            do { idx = RNG.nextInt(n); } while (idx == current);
        } else {
            idx = (current + 1) % n;
        }
        play(idx);
    }

    public static synchronized void prev() {
        int n = tracks.size();
        if (n == 0) return;
        if (current >= 0 && positionMs() > 3000) {
            play(current);
            return;
        }
        play(current <= 0 ? n - 1 : current - 1);
    }

    private static void closeActive() {
        SourceDataLine l = activeLine;
        activeLine = null;
        if (l != null) {
            try { l.flush(); } catch (Exception ignored) {}
            try { l.close(); } catch (Exception ignored) {}
        }
    }

    private static synchronized void advance(int gen) {
        if (gen != generation) return;
        if (Config.repeat) play(current);
        else next();
    }

    private static void run(Track t, int gen) {
        SourceDataLine out = null;
        boolean finished = false;
        try (InputStream in = new BufferedInputStream(Files.newInputStream(t.file), 1 << 16)) {
            if (t.lyrics == null) t.lyrics = Lrc.load(t.lrcPath());
            measureDuration(t);

            Bitstream bs = new Bitstream(in);
            Decoder dec = new Decoder();
            Header h;
            byte[] buf = new byte[0];

            while (gen == generation && (h = bs.readFrame()) != null) {
                SampleBuffer sb;
                try {
                    sb = (SampleBuffer) dec.decodeFrame(h, bs);
                } catch (Exception e) { // frame corrupto: se salta
                    bs.closeFrame();
                    continue;
                }
                if (out == null) {
                    AudioFormat fmt = new AudioFormat(dec.getOutputFrequency(), 16, dec.getOutputChannels(), true, false);
                    out = AudioSystem.getSourceDataLine(fmt);
                    out.open(fmt, 16384);
                    out.start();
                    activeLine = out;
                    if (gen != generation) break;
                }

                while (paused && gen == generation) {
                    if (out.isRunning()) out.stop();
                    Thread.sleep(40);
                }
                if (gen != generation) break;
                if (!out.isRunning()) out.start();

                short[] s = sb.getBuffer();
                int n = sb.getBufferLength();
                if (buf.length < n * 2) buf = new byte[n * 2];
                float g = Config.volume * Config.volume;
                for (int i = 0; i < n; i++) {
                    int v = (int) (s[i] * g);
                    buf[2 * i] = (byte) v;
                    buf[2 * i + 1] = (byte) (v >> 8);
                }
                out.write(buf, 0, n * 2);
                bs.closeFrame();
            }
            if (out != null && gen == generation) out.drain();
            finished = gen == generation;
        } catch (Exception e) {
            if (gen == generation) {
                LOG.warn("Error reproduciendo {}", t.file.getFileName(), e);
                playing = false;
            }
        } finally {
            if (out != null) {
                try { out.close(); } catch (Exception ignored) {}
                if (activeLine == out) activeLine = null;
            }
        }
        if (finished) advance(gen);
    }

    /** Calcula la duración sumando la duración de cada frame (en otro hilo). */
    private static void measureDuration(Track t) {
        if (t.durationMs >= 0) return;
        Thread th = new Thread(() -> {
            try (InputStream in = new BufferedInputStream(Files.newInputStream(t.file), 1 << 16)) {
                Bitstream bs = new Bitstream(in);
                float ms = 0;
                Header h;
                while ((h = bs.readFrame()) != null) {
                    ms += h.ms_per_frame();
                    bs.closeFrame();
                }
                t.durationMs = (long) ms;
            } catch (Exception e) {
                t.durationMs = 0;
            }
        }, "SkyTunes-Duration");
        th.setDaemon(true);
        th.start();
    }
}
