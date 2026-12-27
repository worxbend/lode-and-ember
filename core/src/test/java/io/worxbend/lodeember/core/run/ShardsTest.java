package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Cost;
import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.meta.Conditions;
import io.worxbend.lodeember.core.meta.ContractTypes;
import io.worxbend.lodeember.core.scenario.Scenario;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Embershards, the price on taking the nearest gate. */
@ResourceLock("big-world")
class ShardsTest {
    /** At the lowest gate of a layer the quota is met. */
    private static Expedition woken(long seed, int tier, boolean first) {
        RunSpec spec = new RunSpec(seed, "msn.haul", tier, "res.gold", 40, 1, first);
        Expedition run = Scenario.named("shards_test", "").withSpec(spec).start(seed);
        Place gate = run.layout().places(Place.Type.GATE).stream().filter(g -> g.tier() == tier).max(Comparator.comparingInt(Place::y)).orElseThrow();
        run.player().teleport(gate.x(), gate.y());
        run.loot().stow("res.gold", 40);
        return run;
    }

    private static void safely(Expedition run, int buttons, float x, float y) {
        run.player().heal(200);
        run.player().shield(1);
        run.tick(new PlayerInput(buttons, x, y));
        while (!run.offer().isEmpty()) {
            run.command(new io.worxbend.lodeember.core.api.Command.PickCard(0));
        }
    }

    private static void look(Expedition run) {
        for (int i = 0; i < 400 && run.shards().opened() == 0; i++) {
            safely(run, 0, 0, 0);
        }
    }

    private static List<Marker> open(Expedition run) {
        return run.markers().stream().filter(m -> m.type().equals("shard")).toList();
    }

    /** Beside it, on the side that is open. */
    private static void take(Expedition run, Marker s) {
        int side = run.terrain().isFree(s.x() - 19, s.y() - 9, 8, 16) ? -14 : 14;
        run.player().teleport(s.x() + side, s.y() + 9);
        int before = run.shards().carried();
        for (int i = 0; i < 600 && run.shards().carried() == before; i++) {
            if (run.player().body().footY() > s.y() + 12) {
                // Over a drop a player hovers.
                run.player().teleport(s.x() + side, s.y() + 9);
            }
            safely(run, PlayerInput.DRILL, s.x(), s.y());
        }
        assertEquals(before + 1, run.shards().carried(), "dug free with the drill of a beginner");
    }

    @Test
    void theyOpenAboveBesideTheWayAndPayOnlyAfterTheSiege() {
        try (Expedition run = woken(2, 3, false)) {
            int start = Math.round(run.player().body().footY());
            safely(run, 0, 0, 0);
            assertEquals(RunPhase.SURGE, run.phase());
            look(run);
            List<Marker> all = open(run);
            assertEquals(3, all.size());
            for (Marker m : all) {
                assertTrue(m.y() < start - 200 && m.y() > run.layout().groundY() + 300, "above and not at the surface: " + m);
                for (Place g : run.layout().places(Place.Type.GATE)) {
                    assertTrue(StrictMath.hypot(g.x() - m.x(), g.y() - m.y()) > 170, "not at a gate");
                }
            }
            float tank = run.stats().get(Stat.JET_FUEL);
            take(run, all.get(0));
            take(run, all.get(1));
            assertEquals(0.90f * tank, run.stats().get(Stat.JET_FUEL), 1e-3f);
            Cost pay = ContractTypes.shardPay(run.spec(), 2);
            assertEquals(pay, run.shards().pay());
            assertEquals(Cost.FREE, run.summary().reward(), "nothing yet");
            RunRules.stand(run, Base.ASCENDER);
            safely(run, 0, 0, 0);
            safely(run, PlayerInput.INTERACT, 0, 0);
            assertEquals(RunPhase.SIEGE, run.phase());
            assertTrue(open(run).isEmpty(), "what was left behind is gone");
            for (int i = 0; i < 100 * 60 && run.siegeLeft() > 0; i++) {
                RunRules.guard(run);
                safely(run, 0, 0, 0);
            }
            RunRules.guard(run);
            safely(run, 0, 0, 0);
            safely(run, PlayerInput.INTERACT, 0, 0);
            assertEquals(RunPhase.EXTRACTED, run.phase());
            assertEquals(ContractTypes.reward(run.spec()).plus(pay), run.summary().reward());
            assertEquals(2, run.marks().get("shards"));
            assertEquals(2, run.profile().records().get("top.shards"), "for the feat, once they are home");
        }
    }

    @Test
    void theLavaTakesThoseThatAreLeftAndDeathPaysNothing() {
        try (Expedition run = woken(3, 2, false)) {
            look(run);
            int n = open(run).size();
            assertTrue(n > 0);
            take(run, open(run).getFirst());
            RunRules.events(run);
            // Far up, so that the tide runs.
            run.player().teleport(run.layout().shaftX(), run.layout().groundY());
            boolean told = false;
            for (int i = 0; i < 200 * 60 && !open(run).isEmpty(); i++) {
                run.player().teleport(run.layout().baseX() + 60, run.layout().groundY());
                safely(run, 0, 0, 0);
                told |= RunRules.events(run).contains(new GameEvent.Notice("msg.shard_lost"));
            }
            assertTrue(open(run).isEmpty(), "under the lava");
            assertTrue(told || n == 1);
            assertEquals(1, run.shards().carried(), "the one on the back stays");
            // Until the shield of this test is down.
            RunRules.idle(run, 90);
            run.targets().damage(TargetGroup.PLAYER, Damage.of(9999, Damage.Kind.CRUSH, TargetGroup.NONE));
            for (int i = 0; i < 120 && !run.phase().ended(); i++) {
                run.tick(PlayerInput.NONE);
            }
            assertEquals(RunPhase.FAILED, run.phase());
            assertEquals(Cost.FREE, run.summary().reward());
        }
    }

    @Test
    void noneOnTheFirstExpedition() {
        try (Expedition run = woken(2, 2, true)) {
            look(run);
            assertEquals(0, run.shards().opened());
        }
    }

    /** Every one is beside a place where one can stand and from which the way home needs no digging, even with all of them on the back. */
    @Test
    void fromEachOfThemThereIsAWayHome() {
        int found = 0;
        for (long seed = 21; seed <= 24; seed++) {
            for (int tier = 2; tier <= 3; tier += 1) {
                if (seed % 2 != tier % 2) {
                    continue;
                }
                try (Expedition run = woken(seed, tier, false)) {
                    look(run);
                    FlightMap map = new FlightMap(run.world(), run.layout().groundY() - 64, run.world().h);
                    while (!map.read()) {
                        Thread.onSpinWait();
                    }
                    int home = map.near(run.layout().baseX() + Base.ASCENDER, run.layout().groundY());
                    for (Marker m : open(run)) {
                        found++;
                        assertEquals(Mat.CLAY, run.world().mat(m.x(), m.y()), "a soft crust");
                        boolean out = false;
                        for (int side = -1; side <= 1; side += 2) {
                            int from = map.near(m.x() + side * 14, m.y() + 9);
                            int[] parent = new int[map.w * map.h];
                            if (from >= 0) {
                                map.climb(from, parent, null);
                                out |= parent[home] >= 0;
                            }
                        }
                        assertTrue(out, "seed " + seed + " tier " + tier + ": no way home from " + m);
                    }
                }
            }
        }
        assertTrue(found >= 6, "found " + found);
    }

    @Test
    void theyPayAQuarterOfTheTableEachLessThanOvertimeAndLessThanABuilding() {
        for (int tier = 1; tier <= 4; tier++) {
            RunSpec spec = new RunSpec(1, "msn.haul", tier, "res.gold", 40, 1, false);
            int one = sum(ContractTypes.shardPay(spec, 1));
            int three = sum(ContractTypes.shardPay(spec, 3));
            assertTrue(one > 0 && three < sum(ContractTypes.shiftPay(spec, 2)), "tier " + tier + ": " + three);
            assertTrue(three < sum(ContractTypes.reward(spec)));
            assertTrue(sum(ContractTypes.shardPay(spec.withCondition(Conditions.BROKEN_GATES), 3)) > three);
        }
        assertFalse(sum(ContractTypes.shardPay(new RunSpec(1, "msn.haul", 1, "res.iron", 40, 1, false), 0)) > 0);
    }

    private static int sum(Cost c) {
        return c.units().values().stream().mapToInt(Integer::intValue).sum();
    }
}
