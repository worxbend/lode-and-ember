package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.cell.Materials;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.phys.Body;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** {@code msn.queen}: the Mother Furnace has to die. She and her arena belong to the enemy workstream. */
final class QueenContract implements Contract {
    static final String BOSS = "boss.mother_furnace";

    /** Variant of a queen whose plates are hot, and of one who vents. */
    private static final int HOT = 0;
    private static final int VENTING = 2;
    /** Seconds the nearest ice is marked. */
    static final float POINT = 6;
    /** After so many times in words the mark has to do. */
    private static final int TELL = 2;
    /** Ticks between two looks at the reservoirs, and between two drops of each. */
    private static final int LOOK = 15;
    private static final int DROP = 24;
    private static final int DRIP = 0x9fe0ffff;
    /** The size of a reservoir, and how much of its ice must be left for it to count. */
    private static final int WIDE = 34;
    private static final int HIGH = 15;
    private static final int ENOUGH = WIDE * HIGH / 3;
    /** Her heat lets the ice through the ceiling: half the width of that plug, and how thick the ceiling may be. */
    private static final int PLUG = 11;
    private static final int THICK = 60;
    /** So many cells knocked out of a block, and all of it comes down as water. */
    static final int CRACK = 8;
    private static final int BLOCKS = 6;

    private final Expedition run;
    private boolean complete;
    /** Seconds the nearest reservoir is still marked. */
    private float point;
    private int look = -1;
    private int told;
    /** Cells of every block of ice when she woke; 0 is a block that has come down. */
    private int[] whole;
    /** Middle and lower edge of every reservoir with ice in it, while she is near. */
    private List<int[]> ice = List.of();

    QueenContract(Expedition run) {
        this.run = run;
        run.events().on(GameEvent.EnemyKilled.class, k -> complete |= k.type().equals(BOSS));
    }

    /** The clever answer hangs above the ceiling, where nobody looks: it drips while it would help, and now and then it is pointed at. */
    @Override
    public void tick() {
        EnemyView boss = boss();
        Body b = run.player().body();
        Place arena = run.layout().places(Place.Type.BOSS_ARENA).stream().findFirst().orElse(null);
        if (boss == null || arena == null || Math.abs(b.centerX() - arena.x()) > arena.w() / 2f + 10 || Math.abs(b.centerY() - arena.y()) > arena.h()) {
            point = 0;
            ice = List.of();
            look = -1;
            return;
        }
        int now = boss.variant();
        if (whole == null) {
            whole = new int[BLOCKS];
            for (int i = 0; i < BLOCKS; i++) {
                sink(middle(arena, i), arena);
                whole[i] = count(middle(arena, i), arena)[0];
            }
        }
        if (run.tick() % LOOK == 0) {
            ice = reservoirs(arena);
        }
        if (now == HOT && look != HOT && (look < 0 || look == VENTING) && !ice.isEmpty()) {
            point = POINT;
            if (told++ < TELL) {
                run.notice("msg.ice_above");
            }
        }
        // Seen for the first time only once there has been a look at the ice.
        look = ice.isEmpty() && look < 0 ? -1 : now;
        point = now == HOT ? Math.max(0, point - RunContext.DT) : 0;
        if (now != HOT) {
            return;
        }
        for (int i = 0; i < ice.size(); i++) {
            if ((run.tick() + i * 7) % DROP == 0) {
                int[] at = ice.get(i);
                int x = at[0] + (int) ((run.tick() / DROP * 11 + i * 5) % 25) - 12;
                int y = ceiling(x, at[1]) + 1;
                // A thread of drops, so that it is seen from the floor.
                for (int d = 0; d < 3; d++) {
                    run.debris().spark(DRIP, x, y + d * 2, 0, 10, 130);
                }
            }
        }
    }

    /** The first open px below the ice. */
    private int ceiling(int x, int from) {
        int y = from;
        while (y < from + 60 && Materials.blocks(run.world().mat(x, y))) {
            y++;
        }
        return y;
    }

    private static int middle(Place arena, int block) {
        return arena.x() - 135 + block * 54;
    }

    /** The rock under a block of ice turns into ice too, so that it can be seen and hit from the arena. */
    private void sink(int x, Place arena) {
        int[] found = count(x, arena);
        if (found[0] < ENOUGH) {
            return;
        }
        for (int dx = -PLUG; dx <= PLUG; dx++) {
            for (int y = found[1] + 1; y < found[1] + THICK && Materials.blocks(run.world().mat(x + dx, y)); y++) {
                run.world().put(x + dx, y, Mat.ICE);
            }
        }
    }

    /** Cells and lowest row of the ice around a block. */
    private int[] count(int x, Place arena) {
        int cells = 0;
        int low = 0;
        for (int y = arena.y() - arena.h() - 40; y < arena.y() - 60; y++) {
            for (int dx = -WIDE / 2; dx < WIDE / 2; dx++) {
                if (run.world().mat(x + dx, y) == Mat.ICE) {
                    cells++;
                    low = y;
                }
            }
        }
        return new int[] {cells, low};
    }

    /** What is left of the six blocks of ice over the arena, which {@code Builder} puts there. A cracked one comes down, whoever cracked it. */
    private List<int[]> reservoirs(Place arena) {
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < BLOCKS; i++) {
            int x = middle(arena, i);
            if (whole[i] < ENOUGH) {
                continue;
            }
            int[] found = count(x, arena);
            if (found[0] <= whole[i] - CRACK) {
                whole[i] = 0;
                comeDown(x, arena);
            } else {
                out.add(new int[] {x, found[1]});
            }
        }
        return out;
    }

    private void comeDown(int x, Place arena) {
        int low = count(x, arena)[1];
        for (int y = arena.y() - arena.h() - 40; y < arena.y() - 60; y++) {
            for (int dx = -WIDE / 2; dx < WIDE / 2; dx++) {
                if (run.world().mat(x + dx, y) == Mat.ICE) {
                    run.world().put(x + dx, y, Mat.WATER);
                }
            }
        }
        run.events().cue("sfx.shatter", x, low);
    }

    @Override
    public int hiddenState() {
        return (complete ? 1 : 0) + Float.floatToIntBits(point) * 31 + look * 7 + told + 17 * Arrays.hashCode(whole);
    }

    @Override
    public boolean complete() {
        return complete;
    }

    @Override
    public String title() {
        return "Quench the Mother";
    }

    @Override
    public String task() {
        return boss() == null ? "Find the furnace in the depths" : "Quench her with water, then strike";
    }

    private EnemyView boss() {
        for (EnemyView e : run.enemies()) {
            if (e.type().equals(BOSS)) {
                return e;
            }
        }
        return null;
    }

    @Override
    public int done() {
        return complete ? 1 : 0;
    }

    @Override
    public int target() {
        return 1;
    }

    @Override
    public float progress01() {
        EnemyView boss = boss();
        return complete ? 1 : boss == null ? 0 : 1 - boss.health01();
    }

    @Override
    public void markers(List<Marker> out) {
        if (point > 0) {
            float x = run.player().body().centerX();
            int[] near = ice.stream().min(Comparator.comparingDouble(at -> Math.abs(at[0] - x))).orElse(null);
            if (near != null) {
                out.add(new Marker("ice", near[0], near[1]));
                return;
            }
        }
        for (Place p : run.layout().places(Place.Type.BOSS_ARENA)) {
            out.add(new Marker("objective", p.x(), p.y()));
        }
    }
}
