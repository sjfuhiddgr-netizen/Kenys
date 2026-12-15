package skytunes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Letras sincronizadas en formato .lrc ([mm:ss.xx] texto). */
public final class Lrc {
    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");

    private record Entry(long t, String s) {}

    private final long[] times;
    private final String[] lines;

    private Lrc(long[] times, String[] lines) {
        this.times = times;
        this.lines = lines;
    }

    public static Lrc load(Path path) {
        if (!Files.isRegularFile(path)) return null;
        List<String> raw;
        try {
            raw = Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            try {
                raw = Files.readAllLines(path, StandardCharsets.ISO_8859_1);
            } catch (IOException e2) {
                return null;
            }
        }
        List<Entry> out = new ArrayList<>();
        for (String line : raw) {
            Matcher m = TIME.matcher(line);
            List<Long> stamps = new ArrayList<>();
            while (m.find()) {
                long min = Long.parseLong(m.group(1));
                long sec = Long.parseLong(m.group(2));
                long ms = 0;
                String f = m.group(3);
                if (f != null) {
                    ms = Long.parseLong(f);
                    if (f.length() == 1) ms *= 100;
                    else if (f.length() == 2) ms *= 10;
                }
                stamps.add(min * 60000 + sec * 1000 + ms);
            }
            if (stamps.isEmpty()) continue;
            String text = TIME.matcher(line).replaceAll("").trim();
            for (long t : stamps) out.add(new Entry(t, text));
        }
        if (out.isEmpty()) return null;
        out.sort(Comparator.comparingLong(Entry::t));
        long[] ts = new long[out.size()];
        String[] ls = new String[out.size()];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = out.get(i).t();
            ls[i] = out.get(i).s();
        }
        return new Lrc(ts, ls);
    }

    public int size() {
        return lines.length;
    }

    /** Índice de la última línea cuyo tiempo ya pasó, o -1 si aún no empieza. */
    public int indexAt(long ms) {
        int lo = 0, hi = times.length - 1, res = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (times[mid] <= ms) {
                res = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return res;
    }

    public String line(int i) {
        return (i < 0 || i >= lines.length) ? "" : lines[i];
    }
}
