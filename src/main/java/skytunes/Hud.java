package skytunes;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** Tarjeta "reproduciendo ahora" en la esquina superior izquierda. */
public final class Hud {
    private static final int GREEN = 0xFF1DB954;

    private Hud() {}

    public static String fmt(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        if (!Config.hud || !MusicEngine.isPlaying()) return;
        Track t = MusicEngine.currentTrack();
        if (t == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;

        TextRenderer tr = mc.textRenderer;
        int x = 8, y = 8, w = 190, h = 52;

        ctx.fill(x, y, x + w, y + h, 0xD0121212);
        ctx.fill(x, y, x + 2, y + h, GREEN);

        // "portada" (marcador de posición)
        ctx.fill(x + 8, y + 8, x + 42, y + 42, 0xFF282828);
        ctx.drawText(tr, "\u266A", x + 22, y + 21, GREEN, false);

        int tx = x + 50;
        int tw = w - 58;
        ctx.drawText(tr, tr.trimToWidth(t.title, tw), tx, y + 8, 0xFFFFFFFF, false);
        ctx.drawText(tr, tr.trimToWidth(t.artist, tw), tx, y + 19, 0xFFB3B3B3, false);

        long pos = MusicEngine.positionMs();
        long dur = t.durationMs;
        int by = y + 33;
        ctx.fill(tx, by, tx + tw, by + 3, 0xFF535353);
        if (dur > 0) {
            int filled = (int) (tw * Math.min(1.0, (double) pos / dur));
            ctx.fill(tx, by, tx + filled, by + 3, GREEN);
        }
        ctx.drawText(tr, fmt(pos), tx, by + 7, 0xFFB3B3B3, false);
        String right = MusicEngine.isPaused() ? "Pausado" : (dur > 0 ? fmt(dur) : "--:--");
        ctx.drawText(tr, right, tx + tw - tr.getWidth(right), by + 7, 0xFFB3B3B3, false);
    }
}
