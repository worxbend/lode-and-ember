package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.api.ShardsView;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Kind;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.cell.Materials;
import io.worxbend.lodeember.core.gen.Fork;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.meta.ContractTypes;
import io.worxbend.lodeember.core.meta.Novelty;
import io.worxbend.lodeember.core.phys.Body;
import io.worxbend.lodeember.core.util.Rng;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Embershards, the price on taking the nearest gate: game-design.md 15. When the Deep wakes, the heat opens up to three beside the
 * way home. One that is dug free and carried through the siege is paid for. Until then it makes the climb harder in three ways: a
 * smaller tank, company, and a tide that climbs faster while it is far behind.
 */
final class Shards {
    /** How far above the player they open, one in each. */
    private static final int[][] ABOVE = {{220, 460}, {470, 780}, {790, 1150}};
    /** Steps of 8 px from the way home: far enough to be a detour, near enough to be back soon. */
    private static final int ASIDE = 6;
    private static final int FAR_ASIDE = 24;
    /** Nobody finds one closer than this to the surface: the tide stops 256 px under it. */
    private static final int DEEP = 330;
    private static final int GATE = 200;
    private static final int APART = 160;
    /** Around the sign of an old work: the whole room, its shell and the crust of a shard. */
    private static final int WORKS_BEFORE = 46;
    private static final int WORKS_BEYOND = 200;
    private static final int WORKS_HIGH = 130;
    /** Gates tried as the beginning of the way home. */
    private static final int STARTS = 4;
    /** Places looked at for each, one a tick. */
    private static final int TRIES = 24;
    /** How deep the heat opens the wall where there is no cave beside the way, and how high. */
    private static final int POCKET = 56;
    private static final int POCKET_MORE = 40;
    private static final int POCKET_HIGH = 26;
    /** The soft crust around one, and what may be left of it when it comes loose. */
    static final int CRUST = 6;
    private static final float LOOSE = 0.35f;
    private static final int GRASP = 28;
    /** Points of the director for lifting one. */
    private static final int NOISE = 8;
    private static final float TANK = -0.05f;
    private static final int PING = 120;
    private static final int EARSHOT = 420;

    /** Where one is. */
    private enum State { SEALED, OPEN, CARRIED, LOST }

    /** The middle of the shard. */
    private static final class Shard {
        final int x;
        final int y;
        final int crust;
        State state = State.SEALED;
        float freed;

        Shard(int x, int y, int crust) {
            this.x = x;
            this.y = y;
            this.crust = crust;
        }

        boolean there() {
            return state == State.SEALED || state == State.OPEN;
        }
    }

    private final Expedition run;
    private final Rng rng;
    private final List<Shard> all = new ArrayList<>();
    private FlightMap map;
    private int startFoot;
    private boolean[] way;
    /** The places in question for the shard that is looked for now, and how many are left of them. */
    private int[] open;
    private int left;
    private int[] aside;
    private int[] parent;
    private int home;
    private int looking;
    private int starts;
    private int tries;
    private boolean pockets;

    Shards(Expedition run) {
        this.run = run;
        rng = run.rng("shards");
    }

    /** The Deep is awake. */
    void wake() {
        Body b = run.player().body();
        int ground = run.layout().groundY();
        startFoot = Math.round(b.footY());
        if (!run.spec().firstRun() && run.shows(Novelty.SHARDS) && startFoot - ABOVE[0][1] > ground + DEEP) {
            map = new FlightMap(run.world(), ground - 64, startFoot + 64);
        }
    }

    void tick() {
        if (map != null) {
            search();
        }
        for (Shard s : all) {
            if (s.there()) {
                watch(s);
            }
        }
        ping();
    }

    // ---- finding room for them

    private void search() {
        if (run.phase() != RunPhase.SURGE) {
            map = null;
        } else if (map.read()) {
            if (way == null) {
                route();
            } else if (looking == ABOVE.length) {
                map = null;
                if (!all.isEmpty()) {
                    run.notice("msg.shards_open");
                    run.events().cue("sfx.shard_open", run.player().body().centerX(), run.player().body().centerY() - 40);
                }
            } else {
                look();
            }
        }
    }

    /**
     * The way home from where the player is now, or from the nearest gate above if the player stands in a hole of their own: whoever dug in
     * digs out again, and all gates lie on the open way. One try a tick.
     */
    private void route() {
        Body b = run.player().body();
        home = map.near(run.layout().baseX() + Base.ASCENDER, run.layout().groundY());
        List<Place> gates = run.layout().places(Place.Type.GATE).stream().filter(g -> g.y() < startFoot)
                .sorted(Comparator.comparingInt(Place::y).reversed()).toList();
        if (home < 0 || starts > Math.min(gates.size(), STARTS)) {
            map = null;
            return;
        }
        int from = starts == 0 ? map.near(b.centerX(), startFoot) : map.near(gates.get(starts - 1).x(), gates.get(starts - 1).y());
        starts++;
        if (from < 0) {
            return;
        }
        int[] before = new int[map.w * map.h];
        map.climb(from, before, null);
        if (before[home] < 0) {
            return;
        }
        // From a gate further up they are further up as well.
        startFoot = Math.min(startFoot, map.foot(from));
        parent = before;
        way = new boolean[before.length];
        for (int at = home; at != from; at = parent[at]) {
            way[at] = true;
        }
        way[from] = true;
        aside = map.beside(way, FAR_ASIDE);
    }

    /** One place a tick: first in caves beside the way, then in the wall of the way itself, into which the heat opens a pocket. */
    private void look() {
        if (open == null) {
            gather();
        }
        if (left == 0 || tries == TRIES) {
            if (pockets) {
                next();
            } else {
                pockets = true;
                open = null;
                tries = 0;
            }
            return;
        }
        tries++;
        int k = rng.below(left);
        int node = open[k];
        open[k] = open[--left];
        int foot = map.foot(node);
        int first = rng.below(2) * 2 - 1;
        for (int side = first; Math.abs(side) == 1; side = side == first ? -first : 3) {
            int length = pockets ? POCKET + rng.below(POCKET_MORE) : 0;
            int x = map.x(node) + side * (length + 14);
            if (rock(x, foot - 9) && !inWorks(x, foot) && !inWorks(map.x(node), foot) && (!pockets || solid(map.x(node), foot, side, length)) && returns(node)) {
                carve(map.x(node), foot, side, length);
                all.add(new Shard(x, foot - 9, crust(x, foot - 9)));
                next();
                return;
            }
        }
    }

    private void next() {
        looking++;
        open = null;
        pockets = false;
        tries = 0;
    }

    private void gather() {
        int high = startFoot - ABOVE[looking][1];
        int low = startFoot - ABOVE[looking][0];
        int n = 0;
        int[] found = new int[way.length];
        for (int i = 0; i < found.length; i++) {
            boolean place = pockets ? way[i] : aside[i] >= ASIDE && aside[i] <= FAR_ASIDE && parent[i] >= 0;
            if (place && map.stands(i) && map.foot(i) >= high && map.foot(i) <= low && fits(map.x(i), map.foot(i))) {
                found[n++] = i;
            }
        }
        open = found;
        left = n;
    }

    /** Is there nothing but plain rock where a pocket would be, its floor and roof included? Close to the way it may be open already. */
    private boolean solid(int from, int foot, int side, int length) {
        for (int d = 6; d < length + 8; d++) {
            for (int y = foot - POCKET_HIGH - 4; y < foot + 5; y++) {
                int m = run.world().mat(from + side * d, y);
                boolean near = d < 32 && m == Mat.AIR && y < foot;
                if (!near && !plain(m)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void carve(int from, int foot, int side, int length) {
        for (int d = 6; d < length + 7; d++) {
            for (int y = foot - POCKET_HIGH; y < foot; y++) {
                if (plain(run.world().mat(from + side * d, y))) {
                    run.world().set(from + side * d, y, 0);
                }
            }
        }
    }

    private boolean fits(int x, int y) {
        if (y < run.layout().groundY() + DEEP) {
            return false;
        }
        for (Place g : run.layout().places(Place.Type.GATE)) {
            if (near(x - g.x(), y - g.y(), GATE)) {
                return false;
            }
        }
        for (Shard s : all) {
            if (near(x - s.x, y - s.y, APART)) {
                return false;
            }
        }
        for (Fork f : run.layout().forks()) {
            if (f.inHall(x, y - 4)) {
                return false;
            }
        }
        return true;
    }

    /** In an old work or its shell: a hole there would let out what the room holds back. */
    private boolean inWorks(int x, int y) {
        List<Place> prizes = run.layout().places(Place.Type.STORE);
        List<Place> signs = run.layout().places(Place.Type.WORKS);
        for (int i = 0; i < signs.size(); i++) {
            Place sign = signs.get(i);
            // From the sign, which stands just inside the door, towards the prize.
            int in = (x - sign.x()) * Integer.signum(prizes.get(i).x() - sign.x());
            if (in > -WORKS_BEFORE && in < WORKS_BEYOND && Math.abs(y - sign.y()) < WORKS_HIGH) {
                return true;
            }
        }
        return false;
    }

    private static boolean near(int dx, int dy, int reach) {
        return dx * dx + dy * dy < reach * reach;
    }

    /** Solid rock that nobody will miss: no ore, nothing built, nothing that burns. */
    private boolean rock(int x, int y) {
        CellWorld world = run.world();
        for (int dy = -CRUST - 1; dy <= CRUST + 1; dy++) {
            for (int dx = -CRUST - 1; dx <= CRUST + 1; dx++) {
                int m = world.mat(x + dx, y + dy);
                boolean corner = dx * dx + dy * dy > CRUST * CRUST;
                if (!corner && !plain(m)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean plain(int m) {
        return Materials.KIND[m] == Kind.SOLID && !Materials.is(m, Materials.ORE | Materials.INDESTRUCTIBLE) && m != Mat.BUILT_METAL && m != Mat.PLATFORM;
    }

    /** Whoever goes there gets home without digging. */
    private boolean returns(int node) {
        boolean[] stop = new boolean[way.length];
        stop[home] = true;
        return map.climb(node, new int[way.length], stop) >= 0;
    }

    private int crust(int x, int y) {
        CellWorld world = run.world();
        int n = 0;
        for (int dy = -CRUST; dy <= CRUST; dy++) {
            for (int dx = -CRUST; dx <= CRUST; dx++) {
                if (dx * dx + dy * dy <= CRUST * CRUST) {
                    world.put(x + dx, y + dy, Mat.CLAY);
                    n++;
                }
            }
        }
        return n;
    }

    // ---- once they are there

    private void watch(Shard s) {
        if (run.phases().tide().y() <= s.y + CRUST) {
            s.state = State.LOST;
            run.events().cue("sfx.shard_lost", s.x, s.y);
            if (run.phase() == RunPhase.SURGE) {
                run.notice("msg.shard_lost");
            }
            return;
        }
        if (run.phase() != RunPhase.SURGE || !run.near(s.x, s.y)) {
            return;
        }
        int held = 0;
        for (int dy = -CRUST; dy <= CRUST; dy++) {
            for (int dx = -CRUST; dx <= CRUST; dx++) {
                if (dx * dx + dy * dy <= CRUST * CRUST && Materials.blocks(run.world().mat(s.x + dx, s.y + dy))) {
                    held++;
                }
            }
        }
        s.freed = Math.max(s.freed, Math.clamp((1 - held / (float) s.crust) / (1 - LOOSE), 0, 1));
        if (s.freed >= 1) {
            s.state = State.OPEN;
        }
        Body b = run.player().body();
        if (s.state == State.OPEN && !run.player().dead() && near(Math.round(b.centerX()) - s.x, Math.round(b.centerY()) - s.y, GRASP)) {
            s.state = State.CARRIED;
            run.sheet().load(Stat.JET_FUEL, TANK * carried());
            run.phases().tide().wanted(carried());
            run.director().lure(NOISE);
            run.events().cue("sfx.shard_take", s.x, s.y);
            run.events().cue("vfx.shift_done", s.x, s.y);
            run.notice("msg.shard_taken");
        }
    }

    private void ping() {
        if (run.phase() != RunPhase.SURGE || run.tick() % PING != 0) {
            return;
        }
        Body b = run.player().body();
        Shard best = null;
        double least = EARSHOT;
        for (Shard s : all) {
            double d = StrictMath.hypot(s.x - b.centerX(), s.y - b.centerY());
            if (s.there() && d < least) {
                least = d;
                best = s;
            }
        }
        if (best != null) {
            run.events().cue("sfx.shard_ping", best.x, best.y);
        }
    }

    int carried() {
        return (int) all.stream().filter(s -> s.state == State.CARRIED).count();
    }

    ShardsView view() {
        int here = (int) all.stream().filter(Shard::there).count();
        // While they are still looked for nobody is told of a number that may change.
        return map != null || all.isEmpty() ? ShardsView.NONE
                : new ShardsView(all.size(), carried(), run.phase() == RunPhase.SURGE ? here : 0, ContractTypes.shardPay(run.spec(), carried()));
    }

    void markers(List<Marker> out) {
        if (map == null && run.phase() == RunPhase.SURGE) {
            all.stream().filter(Shard::there).forEach(s -> out.add(new Marker("shard", s.x, s.y)));
        }
    }

    void spots(List<Spot> out) {
        for (int i = 0; i < all.size(); i++) {
            Shard s = all.get(i);
            if (s.there()) {
                out.add(Spot.scenery(new Prop(70 + i, "prop.embershard", null, s.x, s.y + 7, 14, 14, s.state == State.OPEN ? "open" : "sealed",
                        s.freed, null)));
            }
        }
    }

    int hiddenState() {
        int h = ((looking * 31 + tries) * 31 + starts * 2 + (pockets ? 1 : 0)) * 31 + (map == null ? -1 : map.progress());
        for (Shard s : all) {
            h = (((h * 31 + s.x) * 31 + s.y) * 31 + s.state.ordinal()) * 31 + Float.floatToIntBits(s.freed);
        }
        return h;
    }
}
