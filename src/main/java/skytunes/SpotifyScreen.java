package skytunes;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Menú simple con paleta oscura + verde, estilo reproductor de música moderno. */
public final class SpotifyScreen extends Screen {
    private static final int BG = 0xFF121212;
    private static final int SIDEBAR = 0xFF000000;
    private static final int CARD = 0xFF1F1F1F;
    private static final int HOVER = 0xFF2A2A2A;
    private static final int GREEN = 0xFF1DB954;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFB3B3B3;
    private static final int DIM = 0xFF535353;
    private static final int BARBG = 0xFF181818;

    private static final int SB = 150;
    private static final int BAR_H = 72;
    private static final int ROW = 28;
    private static final int LIST_TOP = 64;

    private static final String[] LABELS = {"Letra en el cielo", "HUD", "Aleatorio", "Repetir canci\u00f3n", "Actualizar biblioteca"};

    private int scroll = 0;
    private boolean dragVol = false;

    public SpotifyScreen() {
        super(Text.literal("SkyTunes"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ---------- geometría ----------
    private int listBottom() { return height - BAR_H - 6; }
    private int maxScroll() { return Math.max(0, MusicEngine.tracks.size() * ROW - (listBottom() - LIST_TOP)); }
    private int volX() { return width - 16 - 100; }
    private int volY() { return height - BAR_H + 34; }
    private int toggleY(int k) { return 76 + k * 28; }
    private int barY() { return height - BAR_H; }

    private static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean state(int k) {
        return switch (k) {
            case 0 -> Config.lyrics;
            case 1 -> Config.hud;
            case 2 -> Config.shuffle;
            case 3 -> Config.repeat;
            default -> false;
        };
    }

    private void toggle(int k) {
        switch (k) {
            case 0 -> Config.lyrics = !Config.lyrics;
            case 1 -> Config.hud = !Config.hud;
            case 2 -> Config.shuffle = !Config.shuffle;
            case 3 -> Config.repeat = !Config.repeat;
            case 4 -> {
                MusicEngine.scan();
                scroll = 0;
            }
            default -> {}
        }
        Config.save();
    }

    private void center(DrawContext ctx, String s, int x, int y, int w, int h, int color) {
        ctx.drawText(textRenderer, s, x + (w - textRenderer.getWidth(s)) / 2, y + (h - 8) / 2, color, false);
    }

    private void bigText(DrawContext ctx, String s, int x, int y, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.drawText(textRenderer, s, Math.round(x / scale), Math.round(y / scale), color, false);
        ctx.getMatrices().pop();
    }

    // ---------- dibujo ----------
    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        TextRenderer tr = textRenderer;
        List<Track> tracks = MusicEngine.tracks;
        Track cur = MusicEngine.currentTrack();

        ctx.fill(0, 0, width, height, BG);

        // barra lateral
        ctx.fill(0, 0, SB, height - BAR_H, SIDEBAR);
        bigText(ctx, "SkyTunes", 14, 14, 1.6f, GREEN);
        ctx.drawText(tr, "AJUSTES", 14, 58, GRAY, false);
        for (int k = 0; k < LABELS.length; k++) {
            int y = toggleY(k);
            boolean hov = hit(mx, my, 12, y, SB - 24, 22);
            ctx.fill(12, y, SB - 12, y + 22, hov ? HOVER : CARD);
            ctx.drawText(tr, LABELS[k], 20, y + 7, WHITE, false);
            if (k < 4) {
                boolean on = state(k);
                String s = on ? "ON" : "OFF";
                ctx.drawText(tr, s, SB - 20 - tr.getWidth(s), y + 7, on ? GREEN : DIM, false);
            }
        }
        ctx.drawTextWrapped(tr, Text.literal("Pon tus .mp3 en la carpeta skytunes. Para la letra, un .lrc con el mismo nombre."),
                12, height - BAR_H - 66, SB - 24, GRAY);

        // cabecera
        bigText(ctx, "Tus canciones", SB + 16, 16, 1.5f, WHITE);
        ctx.drawText(tr, tracks.size() + " canciones", SB + 16, 40, GRAY, false);

        // lista
        int x0 = SB + 16, x1 = width - 16;
        ctx.enableScissor(SB, LIST_TOP, width, listBottom());
        if (tracks.isEmpty()) {
            String msg = "No hay canciones. Copia .mp3 a la carpeta skytunes y pulsa Actualizar.";
            ctx.drawText(tr, msg, x0, LIST_TOP + 10, GRAY, false);
        }
        int titleW = Math.max(60, (x1 - x0) - 100);
        for (int i = 0; i < tracks.size(); i++) {
            int y = LIST_TOP + i * ROW - scroll;
            if (y + ROW < LIST_TOP || y > listBottom()) continue;
            Track t = tracks.get(i);
            boolean isCur = t == cur;
            boolean hov = hit(mx, my, x0, y, x1 - x0, ROW) && my >= LIST_TOP && my < listBottom();
            if (hov) ctx.fill(x0, y, x1, y + ROW, HOVER);
            String num = (isCur && MusicEngine.isPlaying()) ? "\u266A" : String.valueOf(i + 1);
            ctx.drawText(tr, num, x0 + 8, y + 10, isCur ? GREEN : GRAY, false);
            ctx.drawText(tr, tr.trimToWidth(t.title, titleW), x0 + 34, y + 5, isCur ? GREEN : WHITE, false);
            ctx.drawText(tr, tr.trimToWidth(t.artist, titleW), x0 + 34, y + 16, GRAY, false);
            if (t.durationMs > 0) {
                String d = Hud.fmt(t.durationMs);
                ctx.drawText(tr, d, x1 - 8 - tr.getWidth(d), y + 10, GRAY, false);
            }
        }
        ctx.disableScissor();

        // barra del reproductor
        int y0 = barY();
        ctx.fill(0, y0, width, height, BARBG);
        ctx.fill(0, y0, width, y0 + 1, 0xFF282828);

        if (cur != null) {
            ctx.fill(16, y0 + 14, 60, y0 + 58, 0xFF282828);
            bigText(ctx, "\u266A", 32, y0 + 30, 1.5f, GREEN);
            int maxW = Math.max(40, width / 2 - 180 - 70);
            ctx.drawText(tr, tr.trimToWidth(cur.title, maxW), 70, y0 + 24, WHITE, false);
            ctx.drawText(tr, tr.trimToWidth(cur.artist, maxW), 70, y0 + 37, GRAY, false);
        }

        int cx = width / 2;
        boolean running = MusicEngine.isPlaying() && !MusicEngine.isPaused();
        ctx.fill(cx - 54, y0 + 8, cx - 30, y0 + 32, hit(mx, my, cx - 54, y0 + 8, 24, 24) ? HOVER : BARBG);
        center(ctx, "<<", cx - 54, y0 + 8, 24, 24, WHITE);
        ctx.fill(cx - 14, y0 + 6, cx + 14, y0 + 34, GREEN);
        center(ctx, running ? "||" : ">", cx - 14, y0 + 6, 28, 28, 0xFF000000);
        ctx.fill(cx + 30, y0 + 8, cx + 54, y0 + 32, hit(mx, my, cx + 30, y0 + 8, 24, 24) ? HOVER : BARBG);
        center(ctx, ">>", cx + 30, y0 + 8, 24, 24, WHITE);

        // progreso
        int px = cx - 150, pw = 300, py = y0 + 48;
        long pos = cur != null && MusicEngine.isPlaying() ? MusicEngine.positionMs() : 0;
        long dur = cur != null ? cur.durationMs : 0;
        ctx.fill(px, py, px + pw, py + 4, DIM);
        if (dur > 0) ctx.fill(px, py, px + (int) (pw * Math.min(1.0, (double) pos / dur)), py + 4, GREEN);
        String l = Hud.fmt(pos);
        ctx.drawText(tr, l, px - 6 - tr.getWidth(l), py - 2, GRAY, false);
        ctx.drawText(tr, dur > 0 ? Hud.fmt(dur) : "--:--", px + pw + 6, py - 2, GRAY, false);

        // volumen
        int vx = volX(), vy = volY();
        ctx.drawText(tr, "Vol", vx - 24, vy - 2, GRAY, false);
        ctx.fill(vx, vy, vx + 100, vy + 4, DIM);
        int vf = Math.round(Config.volume * 100);
        ctx.fill(vx, vy, vx + vf, vy + 4, WHITE);
        ctx.fill(vx + vf - 2, vy - 2, vx + vf + 2, vy + 6, WHITE);
    }

    // ---------- entrada ----------
    private void setVol(int mx) {
        Config.volume = Math.max(0f, Math.min(1f, (mx - volX()) / 100f));
    }

    @Override
    public boolean mouseClicked(double mxD, double myD, int button) {
        if (button != 0) return super.mouseClicked(mxD, myD, button);
        int mx = (int) mxD, my = (int) myD;

        for (int k = 0; k < LABELS.length; k++) {
            if (hit(mx, my, 12, toggleY(k), SB - 24, 22)) {
                toggle(k);
                return true;
            }
        }

        int cx = width / 2, y0 = barY();
        if (hit(mx, my, cx - 54, y0 + 8, 24, 24)) { MusicEngine.prev(); return true; }
        if (hit(mx, my, cx - 14, y0 + 6, 28, 28)) { MusicEngine.togglePause(); return true; }
        if (hit(mx, my, cx + 30, y0 + 8, 24, 24)) { MusicEngine.next(); return true; }

        if (hit(mx, my, volX() - 4, volY() - 6, 108, 16)) {
            dragVol = true;
            setVol(mx);
            return true;
        }

        if (mx >= SB && my >= LIST_TOP && my < listBottom()) {
            int i = (my - LIST_TOP + scroll) / ROW;
            if (i >= 0 && i < MusicEngine.tracks.size()) {
                MusicEngine.play(i);
                return true;
            }
        }
        return super.mouseClicked(mxD, myD, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragVol) {
            setVol((int) mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragVol) {
            dragVol = false;
            Config.save();
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (vertical * ROW)));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_M) {
            close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE) {
            MusicEngine.togglePause();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        Config.save();
    }
}
