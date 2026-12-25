package net.murkas.realmap;

import com.mojang.logging.LogUtils;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerLevel;
import net.murkas.realmap.scale.ScaleSource;
import net.murkas.realmap.scale.TellusScale;

/** Metres per block of the current world, or 0 when the world has no known place on Earth. */
public final class WorldScale {
    private record Generator(String modId, Supplier<ScaleSource> source) {}

    /** Supported Earth generators; the first one that knows the world wins. Suppliers keep absent mods' classes unloaded. */
    private static final List<Generator> GENERATORS = List.of(
            new Generator("tellus", () -> new TellusScale()));

    /** Weak, so a closed world is not kept in memory. */
    private static WeakReference<IntegratedServer> cachedFor = new WeakReference<>(null);
    private static double cached;

    public static double get() {
        double manual = Config.WORLD_SCALE.get();
        if (manual > 0) return manual;
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return 0;
        if (cachedFor.get() == server) return cached;
        ServerLevel level = server.overworld();
        if (level == null) return 0;
        cached = detect(level);
        cachedFor = new WeakReference<>(server);
        return cached;
    }

    private static double detect(ServerLevel level) {
        for (Generator g : GENERATORS) {
            if (!RealMap.platform().isModLoaded(g.modId)) continue;
            try {
                double metres = g.source.get().metresPerBlock(level);
                if (metres > 0) return metres;
            } catch (Throwable t) {
                LogUtils.getLogger().warn("[realmap] Could not read the world scale from {}", g.modId, t);
            }
        }
        return 0;
    }

    private WorldScale() {}
}
