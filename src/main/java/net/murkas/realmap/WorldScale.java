package net.murkas.realmap;

import com.mojang.logging.LogUtils;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Metres per block of the current world, or 0 when the world has no known place on Earth. */
public final class WorldScale {
    private static Object cachedFor;
    private static double cached;

    public static double get() {
        double manual = Config.WORLD_SCALE.get();
        if (manual > 0) return manual;
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return 0;
        if (cachedFor == server) return cached;
        ServerLevel level = server.overworld();
        if (level == null) return 0;
        double scale = 0;
        try {
            if (ModList.get().isLoaded("tellus")) scale = Tellus.scale(level);
        } catch (Throwable t) {
            LogUtils.getLogger().warn("[realmap] Could not read the Tellus world scale", t);
        }
        cachedFor = server;
        cached = scale;
        return scale;
    }

    private static final class Tellus {
        static double scale(ServerLevel level) {
            return level.getChunkSource().getGenerator() instanceof EarthChunkGenerator g ? g.settings().worldScale() : 0;
        }
    }

    private WorldScale() {}
}
