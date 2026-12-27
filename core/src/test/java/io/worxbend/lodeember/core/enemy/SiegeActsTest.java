package io.worxbend.lodeember.core.enemy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.SiegeAct;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.run.Expedition;
import io.worxbend.lodeember.core.scenario.Arena;
import io.worxbend.lodeember.core.scenario.Scenario;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Nests, sappers and balloons, in the open base of the arena. */
class SiegeActsTest {
    private static Expedition begin(SiegeAct act) {
        Expedition run = Scenario.named("test", "").withWorld(new Arena())
                .withProfile(Profile.fresh(1).withBuildings(Map.of("bld.hearth", 3, "bld.drafting", 3))).withSpec(new RunSpec(1, "msn.haul", 2, "res.iron", 40, 1, false)).start(1);
        run.player().teleport(run.layout().baseX() + 168, run.layout().groundY());
        run.director().mode(Director.Mode.SIEGE);
        run.director().act(SiegeAct.ONE_SIDE, 1);
        run.director().act(act, 1);
        return run;
    }

    private static void step(Expedition run) {
        run.tick(new PlayerInput(0, 0, 0));
        run.player().heal(100);
        // A hand of cards would stop the run.
        while (!run.offer().isEmpty()) {
            run.command(new Command.SkipCards());
        }
    }

    private static List<? extends EnemyView> all(Expedition run, String type) {
        return run.enemies().stream().filter(e -> e.type().equals(type)).toList();
    }

    private static void kill(Expedition run, EnemyView e) {
        run.swarm().damage(e.id(), Damage.of(100_000, Damage.Kind.BULLET, 0));
    }

    @Test
    void nestsLandOnBothSidesAndHatchOnlySoMany() {
        try (Expedition run = begin(SiegeAct.NESTS)) {
            int[] glimmer = new int[1];
            Set<Integer> nests = new HashSet<>();
            run.events().on(GameEvent.EnemyKilled.class, k -> glimmer[0] += k.cost());
            for (int i = 0; i < 7 * 60; i++) {
                step(run);
                all(run, "enm.skitterling").forEach(e -> kill(run, e));
                all(run, "enm.nest").forEach(e -> nests.add(e.id()));
            }
            List<? extends EnemyView> landed = all(run, "enm.nest");
            assertEquals(3, landed.size());
            int base = run.layout().baseX();
            assertTrue(landed.stream().anyMatch(e -> e.body().centerX() < base - 80), "one on the left");
            assertTrue(landed.stream().anyMatch(e -> e.body().centerX() > base + 30), "one on the right");
            landed.forEach(e -> assertEquals(run.layout().groundY(), e.body().footY(), 2));
            // The director buys nothing any more: what comes now is hatched.
            run.director().slack(0);
            for (int i = 0; i < 8 * 60; i++) {
                step(run);
                all(run, "enm.skitterling").forEach(e -> kill(run, e));
            }
            int hatched = 0;
            int paid = 0;
            glimmer[0] = 0;
            for (int i = 0; i < 90 * 60; i++) {
                step(run);
                for (EnemyView e : all(run, "enm.skitterling")) {
                    kill(run, e);
                    hatched++;
                }
                paid = glimmer[0];
            }
            assertTrue(hatched > 6 && hatched <= Swarm.HATCH_MOST, "hatched " + hatched);
            assertTrue(paid <= Swarm.HATCH_PAID, "no farm: " + paid);
            assertEquals(3, all(run, "enm.nest").size(), "nobody touched them");
        }
    }

    @Test
    void fireHurtsANestTwice() {
        try (Expedition run = begin(SiegeAct.ALL)) {
            int id = run.swarm().spawn("enm.nest", run.layout().baseX(), run.layout().groundY());
            EnemyView nest = run.enemies().stream().filter(e -> e.id() == id).findFirst().orElseThrow();
            run.swarm().damage(id, Damage.of(10, Damage.Kind.BULLET, 0));
            float lost = 1 - nest.health01();
            run.swarm().damage(id, Damage.of(10, Damage.Kind.FIRE, 0));
            assertEquals(3 * lost, 1 - nest.health01(), 0.001f);
        }
    }

    @Test
    void sappersComeInPairsAndRunForTheWallFirst() {
        try (Expedition run = begin(SiegeAct.SAPPERS)) {
            run.player().teleport(run.layout().baseX(), run.layout().groundY());
            // To the left of the player: those from the right pass him by.
            int wall = run.layout().baseX() - 45;
            assertNull(build(run, wall));
            Set<Integer> seen = new HashSet<>();
            List<Float> ends = new ArrayList<>();
            run.events().on(GameEvent.EnemyKilled.class, k -> {
                if (k.type().equals("enm.cindertick")) {
                    ends.add(k.x());
                }
            });
            for (int i = 0; i < 26 * 60; i++) {
                step(run);
                all(run, "enm.skitterling").forEach(e -> kill(run, e));
                all(run, "enm.cindertick").forEach(e -> seen.add(e.id()));
            }
            assertEquals(8, seen.size());
            assertTrue(Math.abs(ends.getFirst() - wall) < 40, "the first goes off at the wall: " + ends + " wall " + wall);
        }
    }

    private static String build(Expedition run, int x) {
        RunContext ctx = run;
        ctx.loot().drop("res.iron", 20, run.player().body().centerX(), run.player().body().centerY());
        for (int i = 0; i < 60; i++) {
            step(run);
        }
        return run.builder().build("str.bulwark", x, run.layout().groundY() - 24, 0);
    }

    @Test
    void balloonsComeInTwoLinesSinkAndNeverGoOffTogether() {
        try (Expedition run = begin(SiegeAct.BALLOONS)) {
            Set<Integer> seen = new HashSet<>();
            Set<Integer> sides = new HashSet<>();
            List<Long> blasts = new ArrayList<>();
            List<Long> bangs = new ArrayList<>();
            run.events().on(GameEvent.Exploded.class, _ -> bangs.add(run.tick()));
            float[] worst = new float[1];
            run.events().on(GameEvent.EnemyKilled.class, k -> {
                if (k.type().equals("enm.gasbag")) {
                        blasts.add(run.tick());
                }
            });
            run.events().on(GameEvent.PlayerHurt.class, h -> worst[0] = Math.max(worst[0], h.amount()));
            float high = Float.MAX_VALUE;
            for (int i = 0; i < 45 * 60; i++) {
                step(run);
                all(run, "enm.skitterling").forEach(e -> kill(run, e));
                for (EnemyView e : all(run, "enm.gasbag")) {
                    if (seen.add(e.id())) {
                        sides.add(e.body().centerX() < run.layout().baseX() ? -1 : 1);
                        high = Math.min(high, run.layout().groundY() - e.body().centerY());
                    }
                }
            }
            assertEquals(8, seen.size());
            assertEquals(Set.of(-1, 1), sides);
            assertTrue(high >= 80, "over the roofs: " + high);
            assertEquals(8, blasts.size(), "left alone they all come down");
            for (int i = 1; i < bangs.size(); i++) {
                assertTrue(bangs.get(i) - bangs.get(i - 1) >= 30, bangs.toString());
            }
            assertTrue(worst[0] <= 0.3f * run.player().maxHealth() + 0.1f, "one blast took " + worst[0]);
        }
    }

    @Test
    void aBalloonShotEarlyDoesNothing() {
        try (Expedition run = begin(SiegeAct.BALLOONS)) {
            int shot = 0;
            boolean[] bang = new boolean[1];
            run.events().on(GameEvent.Exploded.class, _ -> bang[0] = true);
            for (int i = 0; i < 20 * 60; i++) {
                step(run);
                for (EnemyView e : all(run, "enm.gasbag")) {
                    assertEquals(0, e.status() & Status.BURNING);
                    kill(run, e);
                    shot++;
                }
            }
            assertEquals(8, shot);
            assertTrue(!bang[0]);
        }
    }
}
