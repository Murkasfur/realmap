package net.murkas.realmap.scale;

import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import net.minecraft.server.level.ServerLevel;

/** Only load this class when Tellus is installed. */
public final class TellusScale implements ScaleSource {
    @Override public double metresPerBlock(ServerLevel overworld) {
        return overworld.getChunkSource().getGenerator() instanceof EarthChunkGenerator g ? g.settings().worldScale() : 0;
    }
}
