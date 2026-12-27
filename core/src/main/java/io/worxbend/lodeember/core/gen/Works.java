package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.cell.Mat;

/**
 * The Old Works, one room in each layer: both halves of an ore puzzle side by side, at rest. The shape of each is a rule
 * from a spot to a material, with {@code u} from the door inwards and {@code v} down from the walking level.
 */
final class Works {
    static final int W = 200;
    static final int H = 114;
    static final int SHELL = 12;
    /** Height of the door, and how far behind it one can stand and look before anything begins. */
    static final int DOOR = 34;
    static final int LEDGE = 34;
    /** Rows from the walking level to the bottom of the box, by tier. */
    private static final int[] PIT = {0, 68, 36, 40, 36};
    /** Where the prize is, from the door. */
    private static final int[] PRIZE = {0, 98, 120, 116, 118};

    private Works() {}

    static Room room(int tier, int x, int floor, int side) {
        return new Room(Room.Kind.WORKS, "works.t" + tier, tier, x, floor + PIT[tier], W, H, SHELL, side, 0);
    }

    static int floor(Room r) {
        return r.y() - PIT[r.tier()];
    }

    /** World column of a distance from the door. */
    private static int column(Room r, int u) {
        return r.x() + r.side() * (u - W / 2);
    }

    /** Where one stands on entering. */
    static int door(Room r) {
        return column(r, 14);
    }

    /** The prize: a chest in layers 1 and 4, else the gold. */
    static Place prize(Room r) {
        int x = column(r, PRIZE[r.tier()]);
        return switch (r.tier()) {
            case 1 -> new Place(Place.Type.STORE, "poi.cache", 1, x, floor(r) + 28, 44, 32);
            case 4 -> new Place(Place.Type.STORE, "poi.cache", 4, x, floor(r), 44, 32);
            default -> new Place(Place.Type.STORE, "mat.gold", r.tier(), x, r.y(), 80, H);
        };
    }

    static Place sign(Room r) {
        return new Place(Place.Type.WORKS, r.ref(), r.tier(), column(r, 24), floor(r), 16, 26);
    }

    /** What does not react with anything in the room. */
    static int lining(int tier) {
        return switch (tier) {
            case 1 -> Mat.CLAY;
            case 3 -> Mat.QUARTZ;
            default -> Builder.wall(tier);
        };
    }

    private static boolean in(int a, int from, int to) {
        return a >= from && a < to;
    }

    private static boolean oval(int u, int v, int cu, int cv, float a, float b) {
        float x = (u - cu) / a;
        float y = (v - cv) / b;
        return x * x + y * y < 1;
    }

    /** @param bump 0 to 3, for uneven walls @return the material, or -1 for rock */
    static int at(int tier, int u, int v, float bump) {
        if (u >= W) {
            return -1;
        }
        if (u < LEDGE) {
            return in(v, -DOOR + Math.round(bump), 0) ? Mat.AIR : -1;
        }
        return switch (tier) {
            case 1 -> store(u, v, bump);
            case 2 -> magazine(u, v, bump);
            case 3 -> foundry(u, v, bump);
            default -> dam(u, v, bump);
        };
    }

    /** A chest on the ground of a bowl of water, and below its clay floor an empty sump that holds all of it. */
    private static int store(int u, int v, float bump) {
        int mid = Math.abs(u - 98);
        if (in(v, -40 + Math.round(bump) + mid / 12, 0)) {
            return mid < 65 ? Mat.AIR : -1;
        }
        // Steps at the sides, to walk out again.
        if (in(v, 0, 28 - Math.max(0, mid - 26))) {
            return v < 3 ? Mat.AIR : Mat.WATER;
        }
        return in(v, 35, 62 - Math.max(0, mid - 48) / 2) && mid < 54 ? Mat.AIR : -1;
    }

    /** Gold in a shell of blastspar at the bottom of a pit, and a clay tank of water above it. */
    private static int magazine(int u, int v, float bump) {
        if (oval(u, v, 120, 18, 16, 6.8f)) {
            return Mat.GOLD;
        }
        if (oval(u, v, 120, 18, 27, 12)) {
            return Mat.BLASTSPAR;
        }
        if (in(u, 88, 152) && in(v, 0, 30)) {
            return Mat.AIR;
        }
        int mid = Math.abs(u - 120);
        if (mid < 38 && in(v, -73, -45)) {
            boolean wall = mid >= 33 || v < -70 || v >= -50;
            return wall ? Mat.CLAY : v < -66 ? Mat.AIR : Mat.WATER;
        }
        return u < 172 && in(v, -45 + (mid < 38 ? 0 : Math.round(bump)), 0) ? Mat.AIR : -1;
    }

    /** Gold on a bed of coal in a trough of quartz, and water behind a wall of ice. */
    private static int foundry(int u, int v, float bump) {
        // The seam comes to the surface at the front: there it is lit.
        if (in(u, 78, 150) && in(v, 24, 32) || in(u, 78, 86) && in(v, 12, 24)) {
            return Mat.COAL;
        }
        if (in(u, 88, 148) && in(v, 24 - 9 + Math.abs(u - 118) / 8, 24)) {
            return Mat.GOLD;
        }
        if (in(u, 74, 154) && in(v, 0, 32)) {
            return in(u, 78, 150) || v < 12 ? Mat.AIR : -1;
        }
        if (in(u, 158, 190) && in(v, -30, -4)) {
            return u < 163 ? Mat.ICE : v < -25 ? Mat.AIR : Mat.WATER;
        }
        return u < 158 && in(v, -44 + Math.round(bump), 0) ? Mat.AIR : -1;
    }

    /** A chest on an island in lava, and a closed pocket of water over it. */
    private static int dam(int u, int v, float bump) {
        int mid = Math.abs(u - 118);
        // Its near end hangs over the ledge, so that it can be opened from there.
        if (in(u, 48, 146) && in(v, -74, -54)) {
            return v < -70 ? Mat.AIR : Mat.WATER;
        }
        if (in(v, 0, 28 - Math.max(0, mid - 60)) && mid < 72 && mid >= 13 + v / 5) {
            return v < 8 ? Mat.AIR : Mat.LAVA;
        }
        return u < 194 && in(v, -48 + (in(u, 42, 152) ? 0 : Math.round(bump)), 0) ? Mat.AIR : -1;
    }
}
