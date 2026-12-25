package net.murkas.realmap;

import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** Loader-independent start of the mod. */
public final class RealMap {
    public static final String ID = "realmap";
    public static final KeyMapping KEY_WORLD = new KeyMapping("key.realmap.toggle_world", GLFW.GLFW_KEY_UNKNOWN, "key.categories.realmap");
    public static final KeyMapping KEY_MINIMAP = new KeyMapping("key.realmap.toggle_minimap", GLFW.GLFW_KEY_UNKNOWN, "key.categories.realmap");
    private static Platform platform;

    /** Called once by the loader's entry point, before anything is drawn. */
    public static void init(Platform p, Config.Store store) {
        platform = p;
        Config.define(store);
    }

    /** Called by the loader after every client tick. */
    public static void clientTick() {
        while (KEY_WORLD.consumeClick()) Config.toggle(Config.WORLD_MAP);
        while (KEY_MINIMAP.consumeClick()) Config.toggle(Config.MINIMAP);
    }

    static Platform platform() { return platform; }

    private RealMap() {}
}
