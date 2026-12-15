package skytunes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    public static float volume = 0.6f;
    public static boolean hud = true;
    public static boolean lyrics = true;
    public static boolean shuffle = false;
    public static boolean repeat = false; // repetir la canción actual

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skytunes.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Config() {}

    public static void load() {
        try {
            if (!Files.exists(FILE)) return;
            JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            if (o.has("volume")) volume = Math.max(0f, Math.min(1f, o.get("volume").getAsFloat()));
            if (o.has("hud")) hud = o.get("hud").getAsBoolean();
            if (o.has("lyrics")) lyrics = o.get("lyrics").getAsBoolean();
            if (o.has("shuffle")) shuffle = o.get("shuffle").getAsBoolean();
            if (o.has("repeat")) repeat = o.get("repeat").getAsBoolean();
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("volume", volume);
            o.addProperty("hud", hud);
            o.addProperty("lyrics", lyrics);
            o.addProperty("shuffle", shuffle);
            o.addProperty("repeat", repeat);
            Files.writeString(FILE, GSON.toJson(o));
        } catch (Exception ignored) {
        }
    }
}
