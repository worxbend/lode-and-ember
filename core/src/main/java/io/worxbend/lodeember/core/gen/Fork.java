package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.meta.Conditions;

/**
 * A short way beside the long dry one: it leaves the main route and joins it again further down, with a hall in the
 * middle that holds the danger of the layer.
 *
 * @param x points of the way from its upper to its lower end, about 4 px apart, the hall included @param y the same
 * @param left the hall @param top the hall @param w the hall @param h the hall
 */
public record Fork(int tier, Hazard hazard, int[] x, int[] y, int left, int top, int w, int h) {
    /** Height of the floor above the bottom of the hall. */
    public static final int PIT = Branch.PIT;

    /** What waits in the middle. */
    public enum Hazard {
        /** Loose sand over a thin ceiling. */
        SAND("fork.sand", Mat.SAND),
        /** A trough of oil under a dome of methane. */
        OIL("fork.oil", Mat.OIL),
        /** A bend full of water. */
        WATER("fork.water", Mat.WATER),
        /** A pit of lava with a rock in its middle. */
        LAVA("fork.lava", Mat.LAVA);

        public final String ref;
        final int mat;

        Hazard(String ref, int mat) {
            this.ref = ref;
            this.mat = mat;
        }

        static Hazard of(int mat) {
            for (Hazard h : values()) {
                if (h.mat == mat) {
                    return h;
                }
            }
            throw new IllegalArgumentException("No hazard of material " + mat);
        }
    }

    /**
     * What the short way of a layer holds. Loose rock suits the Dust Galleries, gas and oil the Blackdamp Works, water the
     * Drowned Halls and lava the Glass Deep as well as the usual layers, so only the Flooded condition changes it.
     */
    static Hazard hazard(RunSpec spec, int tier) {
        if (tier == spec.tier() && Conditions.is(spec, Conditions.FLOODED)) {
            return Hazard.WATER;
        }
        return Hazard.values()[tier - 1];
    }

    /** The first expedition stays simple where everybody passes. */
    static boolean in(RunSpec spec, int tier) {
        return tier > 1 || !spec.firstRun();
    }

    public boolean inHall(float px, float py) {
        return px >= left && px < left + w && py >= top && py < top + h;
    }
}
