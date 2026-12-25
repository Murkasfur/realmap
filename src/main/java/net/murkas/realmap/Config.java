package net.murkas.realmap;

/** All options, independent of how a loader stores them. */
public final class Config {
    /** Creates options in the loader's own config file. */
    public interface Store {
        Setting<Boolean> flag(String name, boolean def, String comment);
        Setting<Integer> number(String name, int def, int min, int max, String comment);
        Setting<Double> decimal(String name, double def, double min, double max, String comment);
        Setting<String> text(String name, String def, String comment);
        <E extends Enum<E>> Setting<E> choice(String name, E def, String comment);
    }

    public static Setting<Boolean> WORLD_MAP, MINIMAP;
    public static Setting<Integer> OPACITY, CUSTOM_MAX_ZOOM;
    public static Setting<Double> WORLD_SCALE;
    public static Setting<Layer> LAYER;
    public static Setting<String> CUSTOM_URL, CUSTOM_CREDIT;

    static void define(Store s) {
        WORLD_MAP = s.flag("worldMap", true, "Show the real map on Xaero's World Map");
        MINIMAP = s.flag("minimap", true, "Show the real map on Xaero's Minimap");
        OPACITY = s.number("opacity", 60, 5, 100, "How strongly the real map covers Xaero's map, in percent");
        WORLD_SCALE = s.decimal("worldScale", 0.0, 0.0, 40000.0,
                "Metres per block. 0 = read it from the Tellus world (single player). Set it by hand on servers.");
        LAYER = s.choice("layer", Layer.STREETS, "Which map picture to show");
        CUSTOM_URL = s.text("customTileUrl", "",
                "Your own tile server for the CUSTOM layer; {z} {x} {y} are replaced. Only use servers that allow it.");
        CUSTOM_CREDIT = s.text("customCredit", "", "Credit line your tile server asks for");
        CUSTOM_MAX_ZOOM = s.number("customMaxZoom", 19, 1, 22, "Deepest zoom your tile server has");
    }

    static void toggle(Setting<Boolean> v) {
        v.set(!v.get());
        v.save();
    }

    private Config() {}
}
