package io.worxbend.lodeember.client.gfx;

import io.worxbend.lodeember.core.player.Loads;

/** The colours and signs of ore loads, the same on shots, sparks and in the HUD. */
public final class LoadInk {
    /** The rim around {@link Glyph#COAL}: x, y, width, height. */
    private static final int[][] GLOW = {{2, 0, 4, 1}, {1, 1, 1, 1}, {6, 1, 1, 4}, {0, 2, 1, 2}, {-1, 4, 1, 2}, {7, 5, 1, 1}, {0, 6, 7, 1}};

    private LoadInk() {}

    /** @param load id, or null for plain rounds, which glow like embers as coal does */
    public static int[] ramp(String load) {
        return switch (load) {
            case Loads.JUMP -> Palette.BRASS;
            case Loads.BURST -> Palette.BLAST;
            case Loads.FROST -> Palette.RIME;
            case null, default -> Palette.EMBER;
        };
    }

    /** One bright colour that reads on dark ground. */
    public static int color(String load) {
        return switch (load) {
            case Loads.JUMP -> Palette.BRASS[5];
            case Loads.BURST -> Palette.BLAST[4];
            case Loads.FROST -> Palette.RIME[3];
            case null, default -> Palette.EMBER[4];
        };
    }

    /** The picture of its ore. */
    public static Glyph glyph(String load) {
        return Glyph.ofResource(Loads.ALL.get(load).resource());
    }

    /** Draws that picture. Coal is nearly black, so here it glows at the rim. */
    public static void sign(Canvas c, String load, float x, float y) {
        if (load.equals(Loads.FIRE)) {
            for (int[] r : GLOW) {
                c.fill(x + r[0], y + r[1], r[2], r[3], Palette.EMBER[4], 1);
            }
        }
        c.glyph(glyph(load), x, y);
    }
}
