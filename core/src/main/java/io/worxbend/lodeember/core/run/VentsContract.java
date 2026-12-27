package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.Enemies;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.gen.VentBowl;
import io.worxbend.lodeember.core.phys.Body;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code msn.vents}: put out three bowls of lava. How is up to the player: water, cold, or a hole in the bottom. Only what
 * lies in the bowl counts, and a vent that is choked stays choked.
 */
final class VentsContract implements Contract {
    static final int COUNT = 3;
    /** Share of its lava below which a vent goes out. */
    private static final float LITTLE = 0.2f;
    /** Seconds it has to stay below that. */
    private static final float SMOTHER = 5;
    private static final int LOOK = 6;
    /** Cells that may leave the bowl for a moment and fall back. */
    private static final int SPLASH = 12;
    /** Ticks in which a crust sinks by one row. */
    private static final int SINK = 3;
    /** Rows above the floor in which a crust is still pulled down. */
    private static final int ABOVE = 5;

    private static final int CONDENSE_X = 110;
    private static final int CONDENSE_Y = 80;
    /** Cells of water per second that the air gives to a vent while the player is there. Never nothing: no vent can become impossible. */
    private static final float CONDENSE = 2;
    private static final float CONDENSE_DRY = 5;
    private static final int DRY = 300;
    private static final int WATER_REACH = 150;

    private static final int SPIT_REACH = 300;
    private static final float SPIT_EVERY = 25;
    /** Seconds in which the column swells before something comes out. */
    static final float SPIT_WARNING = 1.5f;
    private static final int SPIT_ALIVE = 4;
    /** From the middle of the bowl to where it lands, on the ledge beside it. */
    private static final int SPIT_ASIDE = VentBowl.HALF + 12;
    private static final int BREATH = 240;
    /** px from which the task line speaks of one vent. */
    private static final int KNOWN = 220;
    private static final int CHOKED_HEAL = 20;
    private static final int CHOKED_GLIMMER = 10;

    /** What a vent went out by, for the feat. */
    private enum Way { WATER, COLD, DRAINED }

    /** Ticks of the cryo lance, ten a second, from which the cold did it. */
    private static final int COLD_WORK = 20;

    private static final class Vent {
        final Place at;
        final int depth;
        final List<Integer> spat = new ArrayList<>();
        /** Lava at the start, 0 until it was measured. */
        int full;
        int lava;
        /** The least there has been: a vent never gets hotter again. */
        int least;
        float low;
        float condensed;
        boolean dry;
        float spit;
        boolean done;
        /** Ticks in which the cryo lance hit the bowl, and what put it out in the end. */
        int cold;
        Way way;

        Vent(Place at) {
            this.at = at;
            depth = VentBowl.depth(at.tier());
        }

        float left() {
            return done ? 0 : Math.min(1, lava / (float) full);
        }

        boolean dying() {
            return lava < LITTLE * full;
        }

        boolean swells() {
            return !done && spit > SPIT_EVERY - SPIT_WARNING;
        }
    }

    private final Expedition run;
    private final List<Vent> vents = new ArrayList<>();
    private boolean started;

    VentsContract(Expedition run) {
        this.run = run;
        List<Place> places = run.layout().places(Place.Type.VENT);
        if (places.size() < COUNT) {
            throw new IllegalStateException("The world has " + places.size() + " vents for msn.vents, seed " + run.spec().seed());
        }
        places.subList(0, COUNT).forEach(p -> vents.add(new Vent(p)));
        for (Vent v : vents) {
            v.lava = count(v);
            v.full = Math.max(1, v.lava);
            v.least = v.lava;
        }
    }

    @Override
    public void tick() {
        if (!started) {
            started = true;
            run.base().lendSiphon();
            run.events().on(GameEvent.Beam.class, b -> {
                if (b.id().equals("vfx.cryo")) {
                    chill(b);
                }
            });
        }
        for (Vent v : vents) {
            if (!v.done && run.near(v.at.x(), v.at.y())) {
                burn(v);
            }
        }
    }

    private void burn(Vent v) {
        if (run.tick() % SINK == 0) {
            sink(v);
        }
        if (run.tick() % LOOK == 0) {
            v.lava = count(v);
            if (v.lava > v.least + SPLASH) {
                skin(v, v.lava - v.least);
                v.lava = v.least;
            }
            v.least = Math.min(v.least, v.lava);
        }
        if (run.tick() % 60 == 0) {
            v.dry = waterNear(v) < DRY;
        }
        v.low = v.dying() ? v.low + RunContext.DT : 0;
        if (v.low >= SMOTHER) {
            choke(v);
            return;
        }
        condense(v);
        if (run.tick() % BREATH == 0) {
            run.events().cue("sfx.vent_breath", v.at.x(), v.at.y());
        }
        spit(v);
    }

    /**
     * What cools is heavier than the melt and goes down in it. Otherwise the first water would lay a lid of basalt over the
     * bowl, and all the rest would stay hot below.
     */
    private void sink(Vent v) {
        CellWorld world = run.world();
        for (int x = v.at.x() - VentBowl.HALF; x < v.at.x() + VentBowl.HALF; x++) {
            // Through the hole of a broken grate it falls, down to the floor of the sump, and so never plugs it.
            boolean hole = x >= v.at.x() - VentBowl.NECK_HALF && x < v.at.x() + VentBowl.NECK_HALF;
            for (int y = v.at.y() + v.depth - 1 + (hole ? VentBowl.FALL : 0); y > v.at.y() - ABOVE; y--) {
                int above = world.get(x, y - 1);
                int here = world.mat(x, y);
                if ((here == Mat.LAVA || hole && (here == Mat.AIR || here == Mat.STEAM)) && crust(world.mat(x, y - 1))) {
                    world.set(x, y - 1, world.get(x, y));
                    world.set(x, y, above);
                }
            }
        }
    }

    /** Lava that runs in from elsewhere sets as it arrives. A lake that somebody opened could otherwise feed a vent for ever. */
    private void skin(Vent v, int cells) {
        CellWorld world = run.world();
        for (int y = v.at.y(); y < v.at.y() + v.depth && cells > 0; y++) {
            for (int x = v.at.x() - VentBowl.HALF; x < v.at.x() + VentBowl.HALF && cells > 0; x++) {
                if (world.mat(x, y) == Mat.LAVA) {
                    world.put(x, y, Mat.BASALT);
                    cells--;
                }
            }
        }
    }

    private static boolean crust(int mat) {
        return mat == Mat.BASALT || mat == Mat.OBSIDIAN || mat == Mat.QUARTZ;
    }

    private int count(Vent v) {
        int n = 0;
        for (int y = v.at.y(); y < v.at.y() + v.depth; y++) {
            for (int x = v.at.x() - VentBowl.HALF; x < v.at.x() + VentBowl.HALF; x++) {
                n += run.world().mat(x, y) == Mat.LAVA ? 1 : 0;
            }
        }
        return n;
    }

    /** Cells of water around the vent, or in the siphon. */
    private int waterNear(Vent v) {
        int n = run.player().utilityMat() == Mat.WATER ? run.player().utilityAmount() : 0;
        for (int y = v.at.y() - WATER_REACH; y <= v.at.y() + WATER_REACH; y += 2) {
            for (int x = v.at.x() - WATER_REACH; x <= v.at.x() + WATER_REACH; x += 2) {
                n += run.world().mat(x, y) == Mat.WATER ? 4 : 0;
            }
        }
        return n;
    }

    private void condense(Vent v) {
        Body p = run.player().body();
        if (Math.abs(p.centerX() - v.at.x()) > CONDENSE_X || Math.abs(p.centerY() - v.at.y()) > CONDENSE_Y) {
            return;
        }
        v.condensed += (v.dry ? CONDENSE_DRY : CONDENSE) * RunContext.DT;
        if (v.condensed >= 1 && v.lava > 0) {
            v.condensed--;
            drip(v);
        }
    }

    /** One drop on the open lava, or under whatever covers it: then a cell simply goes cold. */
    private void drip(Vent v) {
        CellWorld world = run.world();
        // A step that shares no factor with the width, so that the drops fall all over the bowl.
        int from = (int) (run.tick() * 31 % (2 * VentBowl.HALF));
        int coverX = -1;
        int coverY = -1;
        for (int k = 0; k < 2 * VentBowl.HALF; k++) {
            int x = v.at.x() - VentBowl.HALF + (from + k) % (2 * VentBowl.HALF);
            int y = v.at.y();
            while (y < v.at.y() + v.depth && world.mat(x, y) != Mat.LAVA) {
                y++;
            }
            if (y == v.at.y() + v.depth) {
                continue;
            }
            int over = world.mat(x, y - 1);
            if (over == Mat.AIR || over == Mat.STEAM) {
                world.put(x, y - 1, Mat.WATER);
                return;
            }
            if (coverX < 0) {
                coverX = x;
                coverY = y;
            }
        }
        if (coverX >= 0) {
            world.put(coverX, coverY, Mat.BASALT);
        }
    }

    private void choke(Vent v) {
        v.done = true;
        v.way = open(v) ? Way.DRAINED : v.cold >= COLD_WORK ? Way.COLD : Way.WATER;
        CellWorld world = run.world();
        for (int y = v.at.y(); y < v.at.y() + v.depth; y++) {
            for (int x = v.at.x() - VentBowl.HALF; x < v.at.x() + VentBowl.HALF; x++) {
                if (world.mat(x, y) == Mat.LAVA) {
                    world.put(x, y, Mat.OBSIDIAN);
                }
            }
        }
        if (complete() && vents.stream().map(o -> o.way).distinct().count() == Way.values().length) {
            run.featTracker().ventsAllWays();
        }
        run.events().cue("sfx.vent_choked", v.at.x(), v.at.y());
        run.events().cue("vfx.vent_choked", v.at.x(), v.at.y());
        run.player().heal(CHOKED_HEAL);
        run.events().cue("vfx.heal", run.player().body().centerX(), run.player().body().centerY());
        run.loot().drop(LootSystem.GLIMMER, CHOKED_GLIMMER, v.at.x() + side(v) * SPIT_ASIDE, v.at.y() - 8);
    }

    /** Is there a hole in the grate? */
    private boolean open(Vent v) {
        int holes = 0;
        for (int x = v.at.x() - VentBowl.NECK_HALF; x < v.at.x() + VentBowl.NECK_HALF; x++) {
            holes += run.world().mat(x, v.at.y() + v.depth + 1) == Mat.BUILT_METAL ? 0 : 1;
        }
        return holes > 2;
    }

    private void chill(GameEvent.Beam b) {
        for (Vent v : vents) {
            // The beam ends below the surface or in it; what matters is that it was pointed at the bowl.
            if (!v.done && Math.abs(b.x1() - v.at.x()) < VentBowl.HALF + 20 && b.y1() > v.at.y() - 20 && b.y1() < v.at.y() + 90) {
                v.cold++;
            }
        }
    }

    /** The side of the bowl where the player is. */
    private int side(Vent v) {
        return run.player().body().centerX() < v.at.x() ? -1 : 1;
    }

    /** A cindertick now and then, never without a warning, and never more than a few. */
    private void spit(Vent v) {
        if (distance(v) > SPIT_REACH) {
            v.spit = Math.min(v.spit, SPIT_EVERY / 2);
            return;
        }
        boolean before = v.swells();
        v.spat.removeIf(id -> run.enemies().stream().noneMatch(e -> e.id() == id));
        if (!before && v.spat.size() >= SPIT_ALIVE) {
            return;
        }
        v.spit += RunContext.DT;
        if (v.swells() && !before) {
            run.events().cue("sfx.vent_swell", v.at.x(), v.at.y());
        }
        if (v.spit < SPIT_EVERY) {
            return;
        }
        v.spit = 0;
        // On the far side, not on the player's feet.
        int far = -side(v);
        int id = run.swarm().spawn("enm.cindertick", v.at.x() + far * SPIT_ASIDE, v.at.y() - 1);
        if (id == Enemies.NONE) {
            id = run.swarm().spawn("enm.cindertick", v.at.x() - far * SPIT_ASIDE, v.at.y() - 1);
        }
        if (id != Enemies.NONE) {
            v.spat.add(id);
            run.events().cue("vfx.vent_spit", v.at.x(), v.at.y());
        }
    }

    private float distance(Vent v) {
        Body p = run.player().body();
        float dx = p.centerX() - v.at.x();
        float dy = p.centerY() - v.at.y();
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public boolean complete() {
        return done() == COUNT;
    }

    @Override
    public String title() {
        return "Choke the Vents";
    }

    @Override
    public String task() {
        Vent near = null;
        for (Vent v : vents) {
            if (!v.done && distance(v) <= KNOWN && (near == null || distance(v) < distance(near))) {
                near = v;
            }
        }
        if (near == null) {
            return done() == 0 ? "Find the vents and put them out" : "Vents choked: " + done() + " of " + COUNT;
        }
        return near.dying() ? "It is going out: " + (int) Math.ceil(SMOTHER - near.low) + " s"
                : "Drown, freeze or drain the lava: " + Math.round(100 * near.left()) + "% left";
    }

    @Override
    public int done() {
        int n = 0;
        for (Vent v : vents) {
            n += v.done ? 1 : 0;
        }
        return n;
    }

    @Override
    public int target() {
        return COUNT;
    }

    @Override
    public float progress01() {
        float sum = 0;
        for (Vent v : vents) {
            sum += v.done ? 1 : 0.9f * Math.min(1, (1 - v.left()) / (1 - LITTLE));
        }
        return Math.min(1, sum / COUNT);
    }

    @Override
    public void spots(List<Spot> out) {
        for (int i = 0; i < COUNT; i++) {
            Vent v = vents.get(i);
            String state = v.done ? "open" : v.dying() ? "broken" : v.swells() ? "swell" : "idle";
            out.add(Spot.scenery(new Prop(5000 + i, "prop.vent", null, v.at.x(), v.at.y(), 2 * VentBowl.HALF, v.depth, state, v.left(), null)));
        }
    }

    @Override
    public void markers(List<Marker> out) {
        for (Vent v : vents) {
            if (!v.done) {
                out.add(new Marker("objective", v.at.x(), v.at.y()));
            }
        }
    }

    @Override
    public int hiddenState() {
        int h = 0;
        for (Vent v : vents) {
            h = h * 31 + v.lava;
            h = h * 31 + v.least;
            h = h * 31 + v.cold * 4 + (v.way == null ? 3 : v.way.ordinal());
            h = h * 31 + (v.done ? 1 : 0) + (v.dry ? 2 : 0);
            h = h * 31 + Float.floatToIntBits(v.low);
            h = h * 31 + Float.floatToIntBits(v.condensed);
            h = h * 31 + Float.floatToIntBits(v.spit);
            h = h * 31 + v.spat.hashCode();
        }
        return h;
    }
}
