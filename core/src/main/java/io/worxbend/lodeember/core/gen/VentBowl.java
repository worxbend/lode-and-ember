package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.cell.Mat;

/**
 * The shape of a vent of {@code msn.vents}: a bowl of lava let into the floor of its hall, a metal grate in its bottom, and
 * below that an old empty sump that has room for all of the lava.
 */
public final class VentBowl {
    /** Of the open bowl; {@link Place#x} is its middle. */
    public static final int HALF = 43;
    /** Half of the bowl and everything around it. */
    public static final int REACH = 66;
    /** Rows between the floor and the lava, so that it never spills by itself. */
    private static final int BRIM = 3;
    private static final int LINING = 5;
    private static final int GRATE = 3;
    /** Half of the grate and of the hole under it. */
    public static final int GRATE_HALF = 14;
    /** Half of the hole between the grate and the sump. */
    public static final int NECK_HALF = GRATE_HALF - 2;
    private static final int NECK = 6;
    /** Rows from the bottom of the bowl to the sump. */
    public static final int UNDER = GRATE + NECK;
    private static final int SUMP = 26;
    private static final int SUMP_HALF = 58;
    /** Rows from the bottom of the bowl to the floor of the sump. */
    public static final int FALL = UNDER + SUMP;
    /** In the middle, for tiers 2 to 4. That makes about 700, 900 and 1100 cells. */
    private static final int[] LAVA_ROWS = {9, 9, 12, 14};
    /** The bottom falls one row in so many px towards the grate, so that a hole there empties the bowl. */
    private static final int SLOPE = 14;

    private VentBowl() {}

    /** Writes one cell. */
    public interface Pen {
        void put(int x, int y, int mat);
    }

    /** Rows of the open bowl below the floor. */
    public static int depth(int tier) {
        return BRIM + LAVA_ROWS[Math.clamp(tier, 1, 4) - 1];
    }

    /** From the floor down to the last row that is written. */
    static int height(int tier) {
        return depth(tier) + GRATE + NECK + SUMP + LINING;
    }

    /** @param x the middle @param floor first row of the floor of the hall */
    public static void carve(Pen pen, int x, int floor, int tier) {
        int deep = depth(tier);
        for (int v = 0; v < height(tier); v++) {
            for (int dx = -REACH; dx < REACH; dx++) {
                pen.put(x + dx, floor + v, at(2 * dx + 1, v, deep, tier));
            }
        }
    }

    /** @param u twice the distance from the middle */
    private static int at(int u, int v, int deep, int tier) {
        int side = Math.abs(u) / 2;
        if (side < HALF && v < deep - side / SLOPE) {
            return v < BRIM ? Mat.AIR : Mat.LAVA;
        }
        int sump = v - deep - GRATE - NECK;
        if (v >= deep && v < deep + GRATE && side < GRATE_HALF) {
            return Mat.BUILT_METAL;
        }
        if (v >= deep + GRATE && sump < 0 && side < NECK_HALF) {
            return Mat.AIR;
        }
        if (sump >= 0 && sump < SUMP && side < SUMP_HALF - 3 * Math.max(0, Math.max(4 - sump, sump - SUMP + 5))) {
            return Mat.AIR;
        }
        return v < deep + LINING && side < HALF + LINING ? Mat.BASALT : Builder.wall(tier);
    }
}
