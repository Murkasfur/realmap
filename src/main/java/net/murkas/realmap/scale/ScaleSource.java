package net.murkas.realmap.scale;

import net.minecraft.server.level.ServerLevel;

/**
 * Reads the scale of a real-Earth world generator. The overlay expects the web Mercator projection with block 0, 0 at
 * latitude 0, longitude 0, so a generator that places the Earth differently needs its own conversion first.
 */
public interface ScaleSource {
    /** Metres per block, or 0 when this world was not made by the generator. */
    double metresPerBlock(ServerLevel overworld);
}
