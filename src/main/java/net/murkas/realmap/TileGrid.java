package net.murkas.realmap;

/** Which tiles cover the screen. Tile x may run past the map's edge; wrap it with {@link #wrap}. No Minecraft classes, so it can be unit tested. */
record TileGrid(int zoom, double blocks, int x0, int x1, int y0, int y1) {
    static final double EQUATOR = 4.0075017E7;
    /** Enough for a 4K screen, where up to 299 tiles are needed. Larger views use coarser tiles instead. */
    static final int MAX_TILES = 400;

    static TileGrid of(double originX, double originZ, double halfW, double halfH, double pxPerBlock, double metres, int maxZoom) {
        double blocks = EQUATOR / metres;
        int zoom = (int) Math.max(0, Math.min(maxZoom, Math.round(Math.log(blocks * pxPerBlock / 256.0) / Math.log(2))));
        TileGrid grid = at(zoom, blocks, originX, originZ, halfW, halfH);
        while (grid.count() > MAX_TILES && zoom > 0) grid = at(--zoom, blocks, originX, originZ, halfW, halfH);
        return grid;
    }

    private static TileGrid at(int zoom, double blocks, double originX, double originZ, double halfW, double halfH) {
        int n = 1 << zoom;
        double size = blocks / n;
        return new TileGrid(zoom, blocks,
                (int) Math.floor((originX - halfW + blocks / 2) / size), (int) Math.floor((originX + halfW + blocks / 2) / size),
                Math.max(0, (int) Math.floor((originZ - halfH + blocks / 2) / size)),
                Math.min(n - 1, (int) Math.floor((originZ + halfH + blocks / 2) / size)));
    }

    long count() { return Math.max(0L, (long) x1 - x0 + 1) * Math.max(0L, (long) y1 - y0 + 1); }
    int tilesAcross() { return 1 << zoom; }
    int wrap(int x) { return Math.floorMod(x, tilesAcross()); }
    /** Block coordinate of a tile's west or north edge. */
    double edge(int tile) { return tile * (blocks / tilesAcross()) - blocks / 2; }
}
