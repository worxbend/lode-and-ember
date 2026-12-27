package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.util.Registry;
import java.util.List;

/** Ore loads, game-design.md section 11.1. The order is that of the key which steps through them. */
public final class Loads {
    public static final String FIRE = "load.coal";
    public static final String JUMP = "load.gold";
    public static final String BURST = "load.blastspar";
    public static final String FROST = "load.rimeglass";

    /** Seconds to put in a magazine that was packed at home. */
    public static final float PACKED_RELOAD = 0.5f;
    /** Most magazines that can be packed, whatever the Forge says. */
    public static final int MOST_PACKED = 3;

    public static final Registry<LoadDef> ALL = new Registry<>("load", LoadDef::id);

    static {
        add(FIRE, "Fire", "Sets alight and drips burning oil", "res.coal", 8, "wpn.rivet_gun", "wpn.scattergun", "wpn.mortar",
                "wpn.arc_coil", "wpn.flamer");
        add(JUMP, "Jump", "Leaps on to two more enemies", "res.gold", 5, "wpn.rivet_gun", "wpn.scattergun", "wpn.mortar", "wpn.arc_coil");
        add(BURST, "Burst", "Explodes, sets off blastspar", "res.blastspar", 6, "wpn.rivet_gun", "wpn.scattergun", "wpn.mortar");
        add(FROST, "Frost", "Freezes bodies, water and lava", "res.rimeglass", 6, "wpn.rivet_gun", "wpn.scattergun", "wpn.mortar",
                "wpn.arc_coil", "wpn.cryo_lance");
    }

    private Loads() {}

    private static void add(String id, String name, String about, String ore, int units, String... guns) {
        ALL.add(new LoadDef(id, name, about, ore, units, List.of(guns)));
    }
}
