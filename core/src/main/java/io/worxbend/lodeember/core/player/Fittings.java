package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Cost;
import io.worxbend.lodeember.core.api.Unlock;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.util.Registry;

/**
 * Forge fittings, game-design.md section 11.2: one place on each weapon, plain or with its fitting. Bought ones stand among
 * the recipes of the profile, the one in use in the loadout under {@link #key}; both are text that older versions skip.
 */
public final class Fittings {
    public static final Registry<FittingDef> ALL = new Registry<>("fitting", FittingDef::id);

    static {
        add("fit.bolts", "wpn.rivet_gun", "Through Bolts", "Heavy bolts that pass through two bodies", "half the shots, so slower on a single giant", 2, 3,
                2, "120 Fe 60 Co");
        add("fit.double", "wpn.scattergun", "Double Trigger", "Both barrels at once. The kick throws you", "half the shots of a magazine", 2,
                0.75f, 2, "120 Fe 60 Co");
        add("fit.air_fuse", "wpn.mortar", "Air Fuse", "Bursts wide in the air, never hurts you", "digging: it breaks no rock", 1, 1,
                2, "150 Fe 60 Co 20 Au");
        add("fit.nozzle", "wpn.flamer", "Raw Nozzle", "Pours raw oil. Let go to light it", "flame while it pours. The oil burns you too", 1, 10,
                3, "160 Fe 80 Co 30 Au");
        add("fit.icicle", "wpn.cryo_lance", "Icicle Press", "Shoots icicles that freeze a pool from afar", "the stream, so weak against a crowd", 8, 1.25f,
                3, "180 Fe 80 Co 40 Rg");
        add("fit.fence", "wpn.arc_coil", "Fence Rods", "Shoot rock twice: a live fence between two rods", "a third of the shots", 1, 2,
                4, "220 Fe 100 Co 40 Rg");
    }

    private Fittings() {}

    private static void add(String id, String weapon, String name, String about, String price, int rounds, float rate, int level,
            String cost) {
        ALL.add(new FittingDef(id, weapon, name, about, price, rounds, rate, new Unlock("bld.forge", level, Cost.of(cost))));
    }

    /** Where the loadout of a profile keeps the fitting of a weapon. */
    public static String key(String weapon) {
        return "fit." + weapon;
    }

    /** What a weapon carries, or null for the plain one. Whatever is not bought or not known counts as plain. */
    public static FittingDef on(Profile p, String weapon) {
        String id = p.loadout().get(key(weapon));
        FittingDef f = id != null && ALL.has(id) ? ALL.get(id) : null;
        return f != null && f.weapon().equals(weapon) && p.owns(id, f.unlock()) ? f : null;
    }

    /** The fitting made for a weapon, or null. */
    public static FittingDef of(String weapon) {
        return ALL.all().stream().filter(f -> f.weapon().equals(weapon)).findFirst().orElse(null);
    }
}
