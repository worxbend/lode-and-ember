package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.meta.Conditions;
import io.worxbend.lodeember.core.util.Rng;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Step 1: where the route and the rooms go. No cells yet. */
final class Plan {
    static final int GROUND = 384;
    static final int BASE_X = 1024;
    static final int BASE_HALF = 210;
    static final int SHAFT_X = 1290;
    /** First row of the bedrock floor. */
    static final int FLOOR = 6000;
    /** Bedrock columns at each side. */
    static final int SIDE = 16;
    static final int ROUTE_END = 5950;
    /** Rock between the route and a gate room beside it. */
    private static final int GATE_ASIDE = 66;
    static final int ARENA_FLOOR = 5800;
    /** The route stays this far from the sides. */
    private static final int MARGIN = 230;
    /** Depth in its layer at which the route forks, unless the first gate is too near. */
    private static final float FORK_DEPTH = 0.38f;
    private static final float FORK_DEPTH_LAST = 0.3f;

    /** Where the route comes down in a landing, and where it leaves through the floor, from the side it comes in. */
    static final int LANDING_W = 260;
    static final int LANDING_H = 110;
    static final int LANDING_IN = 35;
    static final int LANDING_OUT = LANDING_IN + 166;
    private static final int LANDING_DEPTH = 124;

    /** px between the first gate and the first chest at most. */
    static final int CHEST_NEAR = 330;

    private static final int VENT_W = 196;
    private static final int VENT_H = 74;
    /** px from the middle of a vent to where one stands beside its bowl. */
    static final int VENT_LEDGE = 66;

    /** No room for something: the caller starts again with another seed. */
    static final class Failed extends RuntimeException {
        Failed(String what) {
            super("No room for " + what);
        }
    }

    final RunSpec spec;
    final Tube route;
    final List<Room> rooms = new ArrayList<>();
    private final Rng rng;
    private final List<Room> firstGates = new ArrayList<>();
    private final List<Room> landings = new ArrayList<>();
    private boolean arenaLeft;
    /** The short ways, from the top down. */
    final List<Branch> branches = new ArrayList<>();
    /** From the route into the old works. */
    final List<Tube> ways = new ArrayList<>();
    private final List<Start> starts = new ArrayList<>();
    /** Ordinal of the last {@link Water} drawn. */
    private int waterAt;

    /** Where a short way leaves the route. @param dir where the route swings to */
    private record Start(int tier, float x, int y, int dir) {}

    Plan(RunSpec spec, long seed) {
        this.spec = spec;
        rng = Rng.of(seed, "gen.route");
        route = route();
        for (Start s : starts) {
            branches.add(Branch.between(route, s.tier, Fork.hazard(spec, s.tier), s.x, s.y, s.dir));
        }
        rooms.addAll(firstGates);
        for (Room gate : rooms) {
            if (clearance(gate) < 24) {
                throw new Failed(gate.ref());
            }
        }
        rooms.addAll(landings);
        for (Branch b : branches) {
            if (clearance(route, b.hall()) < Branch.SHELL + 24) {
                throw new Failed("the short way of layer " + b.hall().tier());
            }
            rooms.add(b.hall());
        }
        rng.reseed(Rng.of(seed, "gen.rooms").next());
        if (spec.contractId().equals("msn.queen")) {
            int x = arenaLeft ? rng.between(300, 480) : CellWorld.DEFAULT_W - rng.between(300, 480);
            rooms.add(new Room(Room.Kind.ARENA, spec.contractId(), 4, x, ARENA_FLOOR, 380, 200, 44, arenaLeft ? 1 : -1, 0));
        }
        for (int tier = 1; tier <= 4; tier++) {
            BiomeDef b = Biomes.BY_TIER.get(tier);
            secondGate(b);
            if (spec.tier() == tier) {
                mission(b);
            }
        }
        for (int tier = 1; tier <= 4; tier++) {
            if (tier > 1 || !spec.firstRun()) {
                works(Biomes.BY_TIER.get(tier));
            }
        }
        for (int tier = 1; tier <= 4; tier++) {
            scenery(Biomes.BY_TIER.get(tier));
        }
        // Last, so that everything else is where it would be without the condition.
        BiomeDef own = Biomes.BY_TIER.get(spec.tier());
        if (Conditions.is(spec, Conditions.GASSY)) {
            more(own, Room.Kind.DOME, Mat.METHANE);
        } else if (Conditions.is(spec, Conditions.FLOODED)) {
            more(own, Room.Kind.LAKE, Mat.WATER);
        }
    }

    /** Three more, smaller each time there is no room; a layer that is full gets fewer. */
    private void more(BiomeDef b, Room.Kind kind, int inside) {
        for (int i = 0; i < Conditions.MORE_ROOMS; i++) {
            for (int shrink = 0; shrink < 3; shrink++) {
                int w = rng.between(150, 200) - shrink * 30;
                int h = 90 - shrink * 10;
                try {
                    place(b, 0.05f, 0.95f, "more of " + kind, (x, y) -> new Room(kind, "", b.tier(), x, y, w, h, 18, 0, inside), _ -> true);
                    break;
                } catch (Failed e) {
                    // Tight in here.
                }
            }
        }
    }

    /** Swings from side to side, passes the first gate of every layer, and leaves one side free for the arena. */
    private Tube route() {
        List<float[]> points = new ArrayList<>();
        points.add(new float[] {SHAFT_X, GROUND - 6});
        points.add(new float[] {SHAFT_X, spec.firstRun() ? 502 : 515});
        int dir = rng.chance(0.5f) ? 1 : -1;
        for (int tier = 1; tier <= 4; tier++) {
            BiomeDef b = Biomes.BY_TIER.get(tier);
            int height = b.y1() - b.y0();
            if (tier > 1) {
                dir = landing(points, b, dir);
            }
            int gateY = tier > 1 ? b.y0() + rng.between(LANDING_DEPTH + 200, height * 3 / 10)
                    : spec.firstRun() ? rng.between(612, 636) : rng.between(650, 820);
            dir = wander(points, gateY - 98, dir);
            float[] last = points.getLast();
            boolean first = tier == 1 && spec.firstRun();
            float reach = first ? 30 : (gateY - 98 - last[1]) * 1.3f;
            float x = clampX(last[0] + dir * rng.range(reach * 0.3f, reach), gateY);
            points.add(new float[] {x, gateY - 98});
            points.add(new float[] {x, gateY + 56});
            // On the far side of the bend, so that the way in does not cut the room. The first one stays near the shaft.
            int side = first ? -dir : dir;
            firstGates.add(new Room(Room.Kind.GATE, "gate.t" + tier + "_a", tier, Math.round(x) + side * GATE_ASIDE, gateY,
                    64, 64, 16, -side, 0));
            if (Fork.in(spec, tier)) {
                dir = fork(points, tier, Math.max(b.y0() + Math.round(height * (tier == 4 ? FORK_DEPTH_LAST : FORK_DEPTH)), gateY + 166), dir);
            }
        }
        wander(points, ROUTE_END, dir);
        points.add(new float[] {points.getLast()[0], ROUTE_END});
        float[] px = new float[points.size()];
        float[] py = new float[points.size()];
        for (int i = 0; i < px.length; i++) {
            px[i] = points.get(i)[0];
            py[i] = points.get(i)[1];
        }
        return Tube.through(px, py, 3);
    }

    /** A hall right below the border of a layer: the route comes in through the ceiling at one end and leaves through the floor at the other. */
    private int landing(List<float[]> points, BiomeDef b, int dir) {
        int floor = b.y0() + LANDING_DEPTH;
        dir = wander(points, floor - LANDING_H - 34, dir);
        float last = points.getLast()[0];
        int across = LANDING_OUT - LANDING_IN;
        if (last + dir * (across + 40) < MARGIN || last + dir * (across + 40) > CellWorld.DEFAULT_W - MARGIN) {
            dir = -dir;
        }
        float x = clampX(last + dir * rng.range(0, 30), floor);
        float out = x + dir * (across + 22);
        for (float[] p : new float[][] {{x, floor - LANDING_H - 10}, {x, floor - 48}, {x + dir * 24, floor - 18}, {out - dir * 24, floor - 17},
            {out, floor - 14}, {out + dir * 2, floor + 14}, {out + dir * 6, floor + 56}}) {
            points.add(p);
        }
        landings.add(new Room(Room.Kind.LANDING, "poi.lectern", b.tier(), Math.round(x) + dir * (LANDING_W / 2 - LANDING_IN), floor, LANDING_W,
                LANDING_H, 14, dir, 0));
        return dir;
    }

    /** The route swings far out and back, so that a way straight on is much shorter. Returns where it is heading then. */
    private int fork(List<float[]> points, int tier, int y, int dir) {
        dir = wander(points, y - 130, dir);
        int reach = rng.between(310, 370);
        float x = points.getLast()[0];
        // To the side with more room.
        float right = Math.clamp(x, MARGIN + Branch.ASIDE, CellWorld.DEFAULT_W - MARGIN - reach);
        float left = Math.clamp(x, MARGIN + reach, CellWorld.DEFAULT_W - MARGIN - Branch.ASIDE);
        int out = Math.abs(right - x) == Math.abs(left - x) ? -dir : Math.abs(right - x) < Math.abs(left - x) ? 1 : -1;
        x = out > 0 ? right : left;
        points.add(new float[] {x, y});
        points.add(new float[] {x + out * reach, y + 130});
        points.add(new float[] {x + out * reach, y + 190});
        int end = y + Branch.DROP;
        points.add(new float[] {x - out * Branch.ASIDE, end});
        if (y < 5200 && end >= 5200) {
            arenaLeft = points.getLast()[0] > CellWorld.DEFAULT_W / 2f;
        }
        starts.add(new Start(tier, x, y, out));
        return -out;
    }

    /** Adds turns until less than 60 px of height are left above {@code goalY}. */
    private int wander(List<float[]> points, int goalY, int dir) {
        while (goalY - points.getLast()[1] > 120) {
            float[] last = points.getLast();
            float drop = Math.min(rng.range(60, 135), goalY - last[1] - 60);
            float y = last[1] + drop;
            if (last[1] < 5200 && y >= 5200) {
                arenaLeft = last[0] > CellWorld.DEFAULT_W / 2f;
            }
            if (rng.chance(0.4f)) {
                dir = -dir;
            }
            float want = last[0] + dir * rng.range(30, 1.75f * drop);
            float x = clampX(want, y);
            if (x != want) {
                dir = -dir;
            }
            points.add(new float[] {x, y});
        }
        return dir;
    }

    private float clampX(float x, float y) {
        boolean boss = spec.contractId().equals("msn.queen") && y >= 5200;
        float lo = boss && arenaLeft ? 800 : MARGIN;
        float hi = CellWorld.DEFAULT_W - (boss && !arenaLeft ? 800 : MARGIN);
        return Math.clamp(x, lo, hi);
    }

    /** Right beside the route, with a straight and level way in, so that it is seen in passing. */
    private void works(BiomeDef b) {
        int height = b.y1() - b.y0();
        int from = routeIndex(b.y0() + height * 0.26f);
        int to = routeIndex(b.y0() + height * 0.92f);
        for (int tries = 0; tries < 900; tries++) {
            int i = rng.between(from, to);
            int side = rng.chance(0.5f) ? 1 : -1;
            // Wider when nothing else is left.
            int way = rng.between(32, 60 + tries / 15);
            int floor = Math.round(route.y()[i]) + 14;
            Room r = Works.room(b.tier(), Math.round(route.x()[i]) + side * (way + Works.W / 2), floor, side);
            if (inside(b, r) && free(r)) {
                rooms.add(r);
                float door = r.x() - side * (Works.W / 2f - 4);
                ways.add(Tube.through(new float[] {route.x()[i], door}, new float[] {floor - 14, floor - 15}, 0));
                return;
            }
        }
        throw new Failed("the old works of " + b.id());
    }

    /** Off the route, at least 500 px to the side of it. */
    private void secondGate(BiomeDef b) {
        int height = b.y1() - b.y0();
        for (int tries = 0; tries < 60; tries++) {
            int y = b.y0() + rng.between(height * 7 / 10, height * 9 / 10);
            float rx = routeX(y);
            int side = rx < CellWorld.DEFAULT_W / 2f ? 1 : -1;
            int x = Math.round(rx) + side * rng.between(520, 760);
            Room gate = new Room(Room.Kind.GATE, "gate.t" + b.tier() + "_b", b.tier(), x, y, 64, 64, 16, -side, 0);
            if (free(gate)) {
                rooms.add(gate);
                return;
            }
        }
        throw new Failed("the second gate of " + b.id());
    }

    private void mission(BiomeDef b) {
        String id = spec.contractId();
        int tier = b.tier();
        if (id.equals("msn.crucible")) {
            place(b, 0.55f, 0.92f, "crucible", (x, y) -> new Room(Room.Kind.CRUCIBLE, id, tier, x, y, 216, 116, 24, 0, 0),
                    _ -> true);
        } else if (id.equals("msn.boilers")) {
            three("boilers", Room.Kind.BOILER, others -> boiler(b, others));
        } else if (id.equals("msn.vents")) {
            three("vents", Room.Kind.VENT, others -> vent(b, others));
        }
    }

    /** Three sites of a contract, each placed with a look at those before it; all again if one finds no room. */
    private void three(String what, Room.Kind kind, Consumer<List<Room>> site) {
        for (int tries = 0; tries < 40; tries++) {
            int before = rooms.size();
            try {
                for (int i = 0; i < 3; i++) {
                    site.accept(rooms.subList(before, rooms.size()).stream().filter(r -> r.kind() == kind).toList());
                }
                return;
            } catch (Failed e) {
                rooms.subList(before, rooms.size()).clear();
            }
        }
        throw new Failed("three " + what);
    }

    private static boolean apart(Room r, List<Room> others) {
        return others.stream().allMatch(o -> o.distance(r) > 420 && o.distance(r) < 820);
    }

    /** Where the closed water of a boiler lies. */
    private enum Water {
        /** To one side and a little higher, so a channel runs downhill. */
        BESIDE,
        /** Straight above, with a shaft of sand in between: open it from below and step aside. */
        ABOVE,
        /** Under the floor: dig down and bring it up with the siphon. */
        BELOW
    }

    /** The first layout is drawn, the others follow, so that no two boilers of a contract have the same answer. */
    private void boiler(BiomeDef b, List<Room> others) {
        waterAt = others.isEmpty() ? rng.below(Water.values().length) : (waterAt + 1) % Water.values().length;
        int side = rng.chance(0.5f) ? 1 : -1;
        String id = spec.contractId();
        int tier = b.tier();
        switch (Water.values()[waterAt]) {
            case BESIDE -> {
                Room both = find(b, 0.12f, 0.92f, "a boiler", (x, y) -> new Room(Room.Kind.BOILER, "", tier, x, y, 204, 74, 18, side, 0),
                        r -> apart(r, others));
                int x = both.x() - side * 50;
                rooms.add(new Room(Room.Kind.BOILER, id, tier, x, both.y(), 104, 66, 18, side, 0));
                rooms.add(new Room(Room.Kind.POCKET, id, tier, x + side * 104, both.y() - 24, 72, 36, 12, -side, Mat.WATER));
            }
            case ABOVE -> {
                Room both = find(b, 0.12f, 0.92f, "a boiler", (x, y) -> new Room(Room.Kind.BOILER, "", tier, x, y, 104, 126, 18, side, 0),
                        r -> apart(r, others));
                rooms.add(new Room(Room.Kind.BOILER, id, tier, both.x(), both.y(), 104, 66, 18, side, 0));
                rooms.add(new Room(Room.Kind.POCKET, id, tier, both.x(), both.y() - 90, 72, 36, 12, side, Mat.WATER));
                rooms.add(new Room(Room.Kind.PLUG, id, tier, both.x(), both.y() - 60, 14, 30, 8, 0, Mat.SAND));
            }
            case BELOW -> {
                int down = 70;
                Room both = find(b, 0.12f, 0.92f, "a boiler", (x, y) -> new Room(Room.Kind.BOILER, "", tier, x, y, 116, 66 + down, 18, side, 0),
                        r -> apart(r, others));
                int x = both.x() - side * 6;
                rooms.add(new Room(Room.Kind.BOILER, id, tier, x, both.y() - down, 104, 66, 18, side, 0));
                rooms.add(new Room(Room.Kind.POCKET, id, tier, x + side * 22, both.y(), 72, 36, 12, side, Mat.WATER));
            }
        }
    }

    /** A hall with a bowl of lava in its floor, and a closed water pocket above it, further or nearer to the side each time. */
    private void vent(BiomeDef b, List<Room> others) {
        String id = spec.contractId();
        int tier = b.tier();
        int below = VentBowl.height(tier);
        for (int tries = 0; tries < 300; tries++) {
            int x = rng.between(160, CellWorld.DEFAULT_W - 160);
            int y = b.y0() + Math.round((b.y1() - b.y0()) * rng.range(0.14f, 0.9f));
            int side = rng.chance(0.5f) ? 1 : -1;
            Room hall = new Room(Room.Kind.VENT, id, tier, x, y, VENT_W, VENT_H, 18, side, Mat.LAVA);
            Room basin = new Room(Room.Kind.BASIN, id, tier, x, y + below, 2 * VentBowl.REACH, below, 12, 0, Mat.LAVA);
            Room pocket = new Room(Room.Kind.POCKET, id, tier, x + side * rng.between(40, 140), y - VENT_H - rng.between(14, 34), 74, 32, 12,
                    -side, Mat.WATER);
            if (apart(hall, others) && inside(b, hall) && inside(b, basin) && inside(b, pocket) && free(hall) && free(basin) && free(pocket)) {
                rooms.addAll(List.of(hall, basin, pocket));
                return;
            }
        }
        throw new Failed("a vent in " + b.id());
    }

    private void scenery(BiomeDef b) {
        int tier = b.tier();
        if (tier == 4) {
            for (int i = 0; i < 2; i++) {
                place(b, 0.05f, 0.24f, "a water pocket",
                        (x, y) -> new Room(Room.Kind.POCKET, "mat.water", tier, x, y, 96, 40, 16, 0, Mat.WATER), _ -> true);
            }
        }
        int[] lakes = switch (tier) {
            case 1 -> new int[] {Mat.WATER, Mat.WATER, Mat.WATER};
            case 2 -> new int[] {Mat.WATER, Mat.WATER, Mat.WATER, Mat.OIL, Mat.OIL, Mat.OIL};
            case 3 -> new int[] {Mat.WATER, Mat.WATER, Mat.WATER, Mat.WATER};
            default -> new int[] {Mat.LAVA, Mat.LAVA, Mat.LAVA, Mat.LAVA, Mat.LAVA};
        };
        for (int liquid : lakes) {
            int w = tier == 1 ? rng.between(190, 260) : rng.between(200, 320);
            int h = tier == 3 ? rng.between(130, 200) : rng.between(90, 130);
            place(b, 0.08f, 0.95f, "a lake", (x, y) -> new Room(Room.Kind.LAKE, "", tier, x, y, w, h, 18, 0, liquid), _ -> true);
        }
        if (tier == 2) {
            for (int i = 0; i < 4; i++) {
                int w = rng.between(130, 210);
                place(b, 0.05f, 0.95f, "a dome", (x, y) -> new Room(Room.Kind.DOME, "", tier, x, y, w, 100, 18, 0, Mat.METHANE),
                        _ -> true);
            }
        }
        place(b, 0.3f, 0.92f, "a shrine", (x, y) -> new Room(Room.Kind.SHRINE, "poi.shrine", tier, x, y, 92, 66, 16, 0, 0), _ -> true);
        for (int i = 0; i < 3; i++) {
            if (i == 0 && tier == 1 && spec.firstRun() && firstChest(b)) {
                continue;
            }
            // One cache per third of the layer.
            float from = 0.06f + i * 0.3f;
            place(b, from, from + 0.28f, "a cache",
                    (x, y) -> new Room(Room.Kind.CACHE, "poi.cache", tier, x, y, 44, 32, 14, 0, 0), _ -> true);
        }
    }

    /** Those who play for the first time find a chest where they find their first gate. False if there is no room. */
    private boolean firstChest(BiomeDef b) {
        Room gate = firstGates.getFirst();
        for (int tries = 0; tries < 300; tries++) {
            int x = gate.x() + rng.between(-CHEST_NEAR, CHEST_NEAR);
            Room r = new Room(Room.Kind.CACHE, "poi.cache", b.tier(), x, gate.y() + rng.between(-CHEST_NEAR, CHEST_NEAR), 44, 32, 14, 0, 0);
            if (r.distance(gate) <= CHEST_NEAR && inside(b, r) && free(r)) {
                rooms.add(r);
                return true;
            }
        }
        return false;
    }

    private interface Shape {
        Room at(int x, int y);
    }

    private void place(BiomeDef b, float from, float to, String what, Shape shape, Predicate<Room> fits) {
        rooms.add(find(b, from, to, what, shape, fits));
    }

    private Room find(BiomeDef b, float from, float to, String what, Shape shape, Predicate<Room> fits) {
        int height = b.y1() - b.y0();
        for (int tries = 0; tries < 300; tries++) {
            int y = b.y0() + Math.round(height * rng.range(from, to));
            Room r = shape.at(rng.between(40, CellWorld.DEFAULT_W - 40), y);
            if (inside(b, r) && fits.test(r) && free(r)) {
                return r;
            }
        }
        throw new Failed(what + " in " + b.id());
    }

    private static boolean inside(BiomeDef b, Room r) {
        return r.left() - r.shell() >= SIDE + 8 && r.right() + r.shell() <= CellWorld.DEFAULT_W - SIDE - 8
                && r.top() - r.shell() >= b.y0() + 24 && r.y() + r.shell() <= b.y1() - 24;
    }

    private boolean free(Room r) {
        for (Room o : rooms) {
            if (r.near(o.left(), o.top(), o.right(), o.y(), r.shell() + o.shell())) {
                return false;
            }
        }
        return clearance(r) >= r.shell() + 24;
    }

    /** Distance from the edge of a room to the middle of the route or of a short way. */
    float clearance(Room r) {
        float best = clearance(route, r);
        for (Branch b : branches) {
            best = Math.min(best, Math.min(clearance(b.in(), r), clearance(b.out(), r)));
        }
        return best;
    }

    private static float clearance(Tube t, Room r) {
        float best = Float.MAX_VALUE;
        for (int i = 0; i < t.size(); i++) {
            float dx = Math.max(0, Math.max(r.left() - t.x()[i], t.x()[i] - r.right()));
            float dy = Math.max(0, Math.max(r.top() - t.y()[i], t.y()[i] - r.y()));
            best = Math.min(best, Tube.dist(dx, dy));
        }
        return best;
    }

    /** Is this point less than {@code r} px from the middle of the route? */
    boolean onRoute(float x, float y, float r) {
        for (int i = routeIndex(y - r); i < route.size() && route.y()[i] <= y + r; i++) {
            float dx = route.x()[i] - x;
            float dy = route.y()[i] - y;
            if (dx * dx + dy * dy < r * r) {
                return true;
            }
        }
        return false;
    }

    float routeX(float y) {
        return route.x()[routeIndex(y)];
    }

    /** First route point at or below a row. */
    int routeIndex(float y) {
        return route.routeIndex(y);
    }

    List<Room> rooms(Room.Kind kind) {
        return Collections.unmodifiableList(rooms.stream().filter(r -> r.kind() == kind).toList());
    }
}
