package net.murkas.realmap.neoforge;

import java.nio.file.Path;
import net.murkas.realmap.Platform;
import net.murkas.realmap.RealMap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = RealMap.ID, dist = Dist.CLIENT)
public final class RealMapNeoForge implements Platform {
    private final ModContainer container;

    public RealMapNeoForge(IEventBus bus, ModContainer container) {
        this.container = container;
        NeoForgeStore store = new NeoForgeStore();
        RealMap.init(this, store);
        container.registerConfig(ModConfig.Type.CLIENT, store.build());
        bus.addListener((RegisterKeyMappingsEvent e) -> { e.register(RealMap.KEY_WORLD); e.register(RealMap.KEY_MINIMAP); });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> RealMap.clientTick());
    }

    @Override public Path gameDir() { return FMLPaths.GAMEDIR.get(); }
    @Override public boolean isModLoaded(String id) { return ModList.get().isLoaded(id); }
    @Override public String modVersion() { return container.getModInfo().getVersion().toString(); }
}
