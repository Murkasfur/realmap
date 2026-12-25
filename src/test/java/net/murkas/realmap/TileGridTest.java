package net.murkas.realmap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TileGridTest {
    private static final double METRES = 15, X = -589140, Z = -360645;

    private static TileGrid screen(int w, int h, double pxPerBlock) {
        return TileGrid.of(X, Z, w / 2.0 / pxPerBlock, h / 2.0 / pxPerBlock, pxPerBlock, METRES, 19);
    }

    @Test void neverNeedsMoreTilesThanTheLimit() {
        int[][] screens = {{1280, 720}, {2560, 1440}, {3840, 2160}, {7680, 4320}};
        for (int[] s : screens)
            for (double px = 0.05; px < 60; px *= 1.01) {
                TileGrid g = screen(s[0], s[1], px);
                assertTrue(g.count() > 0 && g.count() <= TileGrid.MAX_TILES, s[0] + " wide at " + px + ": " + g.count());
            }
    }

    @Test void fourKKeepsFullDetail() {
        double blocks = TileGrid.EQUATOR / METRES;
        for (double px = 0.05; px < 5; px *= 1.01) {
            long wanted = Math.min(19, Math.round(Math.log(blocks * px / 256) / Math.log(2)));
            assertEquals(wanted, screen(3840, 2160, px).zoom());
        }
    }

    @Test void coversTheWholeScreen() {
        TileGrid g = screen(3840, 2160, 3);
        assertTrue(g.edge(g.x0()) <= X - 640 && g.edge(g.x1() + 1) >= X + 640);
        assertTrue(g.edge(g.y0()) <= Z - 360 && g.edge(g.y1() + 1) >= Z + 360);
    }

    /** Tile 12/1144/1495 holds downtown Toronto in the standard web-map numbering. */
    @Test void matchesWebMapNumbering() {
        double blocks = TileGrid.EQUATOR / METRES;
        double lat = Math.toRadians(43.6385), x = -79.385 / 360 * blocks;
        double z = -Math.log(Math.tan(Math.PI / 4 + lat / 2)) / (2 * Math.PI) * blocks;
        TileGrid g = TileGrid.of(x, z, 0.1, 0.1, 256 * 4096 / blocks, METRES, 19);
        assertEquals(12, g.zoom());
        assertEquals((int) Math.floor((-79.385 + 180) / 360 * 4096), g.x0());
        assertEquals(1495, g.y0());
    }

    @Test void wrapsAroundTheEarth() {
        TileGrid g = screen(1280, 720, 1);
        assertEquals(g.tilesAcross() - 1, g.wrap(-1));
        assertEquals(0, g.wrap(g.tilesAcross()));
    }
}
