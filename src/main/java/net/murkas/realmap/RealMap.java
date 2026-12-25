package net.murkas.realmap;

import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = RealMap.ID, dist = Dist.CLIENT)
public final class RealMap {
    public static final String ID = "realmap";
    static final KeyMapping KEY_WORLD = new KeyMapping("key.realmap.toggle_world", GLFW.GLFW_KEY_UNKNOWN, "key.categories.realmap");
    static final KeyMapping KEY_MINIMAP = new KeyMapping("key.realmap.toggle_minimap", GLFW.GLFW_KEY_UNKNOWN, "key.categories.realmap");

    static String version() {
        return ModList.get().getModContainerById(ID).map(c -> c.getModInfo().getVersion().toString()).orElse("dev");
    }

    public RealMap(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        bus.addListener((RegisterKeyMappingsEvent e) -> { e.register(KEY_WORLD); e.register(KEY_MINIMAP); });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (KEY_WORLD.consumeClick()) Config.toggle(Config.WORLD_MAP);
            while (KEY_MINIMAP.consumeClick()) Config.toggle(Config.MINIMAP);
        });
    }
}
