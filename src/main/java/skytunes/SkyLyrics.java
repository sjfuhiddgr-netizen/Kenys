package skytunes;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Dibuja la letra de la canción flotando en el cielo, delante del jugador. */
public final class SkyLyrics {
    // Ajusta estos valores a tu gusto
    private static final double DIST = 40.0;        // distancia al texto (bloques)
    private static final double HEIGHT = 20.0;      // altura sobre la cámara
    private static final float SCALE_CUR = 0.22f;   // tamaño de la línea actual
    private static final float SCALE_OTHER = 0.15f; // tamaño de la anterior/siguiente
    private static final double SPACING = 3.2;      // separación entre líneas
    private static final float FOLLOW_LIMIT = 50f;  // grados que puedes girar antes de que la letra te siga

    private static Track lastTrack;
    private static int lastIdx = -2;
    private static long changedAt;
    private static float anchorYaw;
    private static boolean anchored;

    private SkyLyrics() {}

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(SkyLyrics::render);
    }

    private static void render(WorldRenderContext ctx) {
        if (!Config.lyrics || !MusicEngine.isPlaying()) return;
        Track t = MusicEngine.currentTrack();
        if (t == null) return;
        Lrc lrc = t.lyrics;
        if (lrc == null) return;
        VertexConsumerProvider consumers = ctx.consumers();
        MatrixStack m = ctx.matrixStack();
        if (consumers == null || m == null) return;

        Camera cam = ctx.camera();
        Vec3d cp = cam.getPos();
        int idx = lrc.indexAt(MusicEngine.positionMs());

        if (t != lastTrack) {
            lastTrack = t;
            lastIdx = -2;
            anchored = false;
        }
        if (idx != lastIdx) {
            lastIdx = idx;
            changedAt = System.currentTimeMillis();
        }

        float yaw = cam.getYaw();
        if (!anchored) {
            anchorYaw = yaw;
            anchored = true;
        }
        float diff = MathHelper.wrapDegrees(yaw - anchorYaw);
        if (diff > FOLLOW_LIMIT) anchorYaw += diff - FOLLOW_LIMIT;
        else if (diff < -FOLLOW_LIMIT) anchorYaw += diff + FOLLOW_LIMIT;

        double rad = Math.toRadians(anchorYaw);
        double ax = cp.x - Math.sin(rad) * DIST;
        double az = cp.z + Math.cos(rad) * DIST;
        double ay = cp.y + HEIGHT;

        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        float fade = Math.min(1f, (System.currentTimeMillis() - changedAt) / 300f);

        if (idx - 1 >= 0) {
            drawLine(tr, m, consumers, cam, ax, ay + SPACING, az, note(lrc.line(idx - 1)), SCALE_OTHER, argb(0xB3B3B3, 0.55f));
        }
        String current = idx < 0 ? "\u266A" : note(lrc.line(idx));
        drawLine(tr, m, consumers, cam, ax, ay, az, current, SCALE_CUR, argb(0x1DB954, Math.max(0.1f, fade)));
        if (idx + 1 < lrc.size()) {
            drawLine(tr, m, consumers, cam, ax, ay - SPACING, az, note(lrc.line(idx + 1)), SCALE_OTHER, argb(0xB3B3B3, 0.55f));
        }

        if (consumers instanceof VertexConsumerProvider.Immediate imm) imm.draw();
    }

    private static String note(String s) {
        return s.isBlank() ? "\u266A" : s;
    }

    private static int argb(int rgb, float alpha) {
        int a = Math.max(8, Math.min(255, (int) (alpha * 255)));
        return (a << 24) | rgb;
    }

    private static void drawLine(TextRenderer tr, MatrixStack m, VertexConsumerProvider consumers, Camera cam,
                                 double x, double y, double z, String text, float scale, int color) {
        Vec3d cp = cam.getPos();
        m.push();
        m.translate(x - cp.x, y - cp.y, z - cp.z);
        m.multiply(cam.getRotation());
        m.scale(-scale, -scale, scale);
        Matrix4f mat = m.peek().getPositionMatrix();
        float w = tr.getWidth(text);
        tr.draw(text, -w / 2f, 0f, color, false, mat, consumers, TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
        m.pop();
    }
}
