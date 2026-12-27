package io.worxbend.lodeember.core.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.cell.Materials;
import io.worxbend.lodeember.core.util.Rng;
import org.junit.jupiter.api.Test;

/** The checker itself: a check that never fails would prove nothing. */
class WalkGridTest {
    /** A hall at the top and one at the bottom, joined by a shaft of the given width. */
    private static CellWorld halls(int width) {
        CellWorld w = new CellWorld(256, 512);
        for (int y = 0; y < 512; y++) {
            for (int x = 0; x < 256; x++) {
                boolean hall = x >= 32 && x < 224 && (y >= 32 && y < 72 || y >= 440 && y < 480);
                boolean shaft = Math.abs(x - 128) < width / 2 && y >= 72 && y < 440;
                w.put(x, y, hall || shaft ? Mat.AIR : Mat.STONE);
            }
        }
        return w;
    }

    private static final int TOP_X = 60;

    private static boolean falls(CellWorld w) {
        WalkGrid g = new WalkGrid(w);
        return g.reach(g.node(TOP_X, 60))[g.node(TOP_X, 468)];
    }

    private static boolean climbs(CellWorld w) {
        WalkGrid g = new WalkGrid(w);
        return g.climb(g.openNode(TOP_X, 468), null).gets(g.openNode(TOP_X, 60));
    }

    @Test
    void aNarrowShaftIsClosedAndAWideOneOpen() {
        assertFalse(falls(halls(8)));
        assertTrue(falls(halls(26)));
    }

    @Test
    void aLongClimbNeedsLedges() {
        CellWorld w = halls(40);
        assertFalse(climbs(w), "368 px without a rest");
        for (int y = 170; y < 440; y += 100) {
            for (int x = 108; x < 122; x++) {
                w.put(x, y, Mat.STONE);
            }
        }
        assertTrue(climbs(w));
        assertTrue(falls(w));
    }

    @Test
    void lavaAndAcidAreNoWayThroughButWaterIs() {
        for (int mat : new int[] {Mat.LAVA, Mat.ACID, Mat.WATER}) {
            CellWorld w = halls(30);
            for (int y = 200; y < 230; y++) {
                for (int x = 113; x < 143; x++) {
                    w.put(x, y, mat);
                }
            }
            assertEquals(mat == Mat.WATER, falls(w));
        }
    }

    /** The grid is made from bits of columns. This asks cell by cell instead. */
    @Test
    void theFastGridSaysTheSameAsAskingEveryCell() {
        CellWorld w = new CellWorld(256, 640);
        Rng rng = Rng.of(7, "test.grid");
        int[] mats = {Mat.STONE, Mat.LAVA, Mat.ACID, Mat.WATER, Mat.SAND};
        for (int k = 0; k < 420; k++) {
            int mat = mats[rng.below(mats.length)];
            int x0 = rng.below(256);
            int y0 = rng.below(640);
            int bw = 1 + rng.below(24);
            int bh = 1 + rng.below(12);
            for (int y = y0; y < Math.min(640, y0 + bh); y++) {
                for (int x = x0; x < Math.min(256, x0 + bw); x++) {
                    w.put(x, y, mat);
                }
            }
        }
        WalkGrid g = new WalkGrid(w);
        int seen = 0;
        for (int j = 0; j < g.h; j++) {
            // The first and the last column hang over the edge of the world, where the frame is.
            for (int i = 1; i < g.w - 1; i++) {
                boolean open = false;
                for (int k = 0; k < 9; k++) {
                    open |= empty(w, i * 8 - 1 + (k % 3 - 1) * 2, j * 8 - 10 + (k / 3 - 1) * 2, 18, true);
                }
                assertEquals(open, g.open[j * g.w + i], "open " + i + ", " + j);
                assertEquals(open && !empty(w, i * 8 - 1, j * 8 + 8, 8, false), g.stand[j * g.w + i], "stand " + i + ", " + j);
                seen += open ? 1 : 0;
            }
        }
        assertTrue(seen > 300 && seen < g.w * g.h - 300, "both kinds: " + seen);
    }

    private static boolean empty(CellWorld w, int x, int y, int bh, boolean harm) {
        for (int yy = y; yy < y + bh; yy++) {
            for (int xx = x; xx < x + 10; xx++) {
                boolean out = xx < 0 || yy < 0 || xx >= w.w || yy >= w.h;
                int mat = out ? Mat.STONE : w.mat(xx, yy);
                if (Materials.blocks(mat) || harm && (mat == Mat.LAVA || mat == Mat.ACID)) {
                    return false;
                }
            }
        }
        return true;
    }
}
