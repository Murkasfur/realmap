package net.murkas.realmap;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue WORLD_MAP;
    public static final ModConfigSpec.BooleanValue MINIMAP;
    public static final ModConfigSpec.IntValue OPACITY;
    public static final ModConfigSpec.DoubleValue WORLD_SCALE;
    public static final ModConfigSpec.EnumValue<Layer> LAYER;
    public static final ModConfigSpec.ConfigValue<String> CUSTOM_URL;
    public static final ModConfigSpec.ConfigValue<String> CUSTOM_CREDIT;
    public static final ModConfigSpec.IntValue CUSTOM_MAX_ZOOM;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        WORLD_MAP = b.comment("Show the real map on Xaero's World Map").define("worldMap", true);
        MINIMAP = b.comment("Show the real map on Xaero's Minimap").define("minimap", true);
        OPACITY = b.comment("How strongly the real map covers Xaero's map, in percent").defineInRange("opacity", 60, 5, 100);
        WORLD_SCALE = b.comment("Metres per block. 0 = read it from the Tellus world (single player). Set it by hand on servers.")
                .defineInRange("worldScale", 0.0, 0.0, 40000.0);
        LAYER = b.comment("Which map picture to show").defineEnum("layer", Layer.STREETS);
        CUSTOM_URL = b.comment("Your own tile server for the CUSTOM layer; {z} {x} {y} are replaced. Only use servers that allow it.")
                .define("customTileUrl", "");
        CUSTOM_CREDIT = b.comment("Credit line your tile server asks for").define("customCredit", "");
        CUSTOM_MAX_ZOOM = b.comment("Deepest zoom your tile server has").defineInRange("customMaxZoom", 19, 1, 22);
        SPEC = b.build();
    }

    static void toggle(ModConfigSpec.BooleanValue v) {
        v.set(!v.get());
        v.save();
    }

    private Config() {}
}
