package skytunes;

import java.nio.file.Path;

public final class Track {
    public final Path file;
    public final String title;
    public final String artist;
    public volatile long durationMs = -1;
    public volatile Lrc lyrics;

    /** Nombre esperado: "Artista - Título.mp3" (si no, se usa el nombre completo como título). */
    public Track(Path file) {
        this.file = file;
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        int sep = name.indexOf(" - ");
        if (sep > 0) {
            this.artist = name.substring(0, sep).trim();
            this.title = name.substring(sep + 3).trim();
        } else {
            this.artist = "Desconocido";
            this.title = name.trim();
        }
    }

    public Path lrcPath() {
        String n = file.getFileName().toString();
        int dot = n.lastIndexOf('.');
        if (dot > 0) n = n.substring(0, dot);
        return file.resolveSibling(n + ".lrc");
    }
}
