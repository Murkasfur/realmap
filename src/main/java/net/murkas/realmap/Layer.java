package net.murkas.realmap;

/** The map pictures a player can choose from. Every built-in source allows use in apps with credit. */
public enum Layer {
    STREETS("https://tile.openstreetmap.org/{z}/{x}/{y}.png", 19,
            "\u00a9 OpenStreetMap contributors", "\u00a9 OpenStreetMap"),
    TOPO("https://tile.opentopomap.org/{z}/{x}/{y}.png", 17,
            "\u00a9 OpenStreetMap contributors, SRTM | Style: \u00a9 OpenTopoMap.org (CC-BY-SA)", "\u00a9 OSM, OpenTopoMap.org"),
    // The 2016 mosaic is CC BY 4.0; later years are non-commercial only. Its pixels are 10 m, so deeper zooms add nothing.
    SATELLITE("https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless_3857/default/g/{z}/{y}/{x}.jpg", 14,
            "Sentinel-2 cloudless - s2maps.eu by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2016 & 2017)",
            "s2maps.eu by EOX"),
    /** The player's own server from the config file. */
    CUSTOM("", 19, "", "");

    private final String url, credit, shortCredit;
    private final int maxZoom;

    Layer(String url, int maxZoom, String credit, String shortCredit) {
        this.url = url;
        this.maxZoom = maxZoom;
        this.credit = credit;
        this.shortCredit = shortCredit;
    }

    public String url() { return this == CUSTOM ? Config.CUSTOM_URL.get() : url; }
    public int maxZoom() { return this == CUSTOM ? Config.CUSTOM_MAX_ZOOM.get() : maxZoom; }
    public String credit() { return this == CUSTOM ? Config.CUSTOM_CREDIT.get() : credit; }
    public String shortCredit() { return this == CUSTOM ? Config.CUSTOM_CREDIT.get() : shortCredit; }
    public String key() { return "realmap.layer." + name().toLowerCase(java.util.Locale.ROOT); }

    /** Falls back to streets when a custom layer is selected but no address is set. */
    public static Layer current() {
        Layer l = Config.LAYER.get();
        return l == CUSTOM && l.url().isBlank() ? STREETS : l;
    }

    public Layer next() {
        Layer n = values()[(ordinal() + 1) % values().length];
        return n == CUSTOM && n.url().isBlank() ? STREETS : n;
    }
}
