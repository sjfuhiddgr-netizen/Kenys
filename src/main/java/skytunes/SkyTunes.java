package skytunes;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class SkyTunes implements ClientModInitializer {
    private static KeyBinding openMenu, playPause, next, prev;

    @Override
    public void onInitializeClient() {
        Config.load();
        MusicEngine.scan();

        String cat = "key.categories.skytunes";
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.skytunes.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_M, cat));
        playPause = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.skytunes.playpause", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, cat));
        next = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.skytunes.next", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, cat));
        prev = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.skytunes.prev", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, cat));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.wasPressed()) client.setScreen(new SpotifyScreen());
            while (playPause.wasPressed()) MusicEngine.togglePause();
            while (next.wasPressed()) MusicEngine.next();
            while (prev.wasPressed()) MusicEngine.prev();
        });

        HudRenderCallback.EVENT.register(Hud::render);
        SkyLyrics.register();

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            MusicEngine.stop();
            Config.save();
        });
    }
}
