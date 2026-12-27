package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.SiegeAct;
import io.worxbend.lodeember.core.scenario.Arena;
import io.worxbend.lodeember.core.scenario.Scenario;
import io.worxbend.lodeember.core.scenario.Scenarios;
import io.worxbend.lodeember.core.util.Rng;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The three acts of the siege follow the charge of the Ascender, and its counterweights hold it up. */
class SiegeTest {
    private static List<String> hold(Expedition run, int ticks, boolean home) {
        List<String> said = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            if (home) {
                RunRules.guard(run);
            }
            RunRules.idle(run, 1);
            run.enemies().stream().map(EnemyView::id).toList()
                    .forEach(id -> run.swarm().damage(id, Damage.of(100_000, Damage.Kind.BULLET, 0)));
            run.player().heal(100);
            run.drain(e -> {
                if (e instanceof GameEvent.Notice n && n.id().startsWith("msg.siege_")) {
                    said.add(n.id());
                }
            });
        }
        return said;
    }

    private static List<String> hold(Expedition run, int ticks) {
        return hold(run, ticks, true);
    }

    /** The notices of an act; one side has two. */
    private static List<String> says(SiegeAct act) {
        return act == SiegeAct.ONE_SIDE ? List.of("msg.siege_left", "msg.siege_right") : List.of("msg.siege_" + act.name().toLowerCase(Locale.ROOT));
    }

    @Test
    void theActsFollowTheChargeAndWaitWhileNobodyIsHome() {
        try (Expedition run = RunRules.finale(false)) {
            List<SiegeAct> plan = run.siegePlan();
            List<String> first = hold(run, 240);
            assertEquals(RunPhase.SIEGE, run.phase());
            assertEquals(1, first.size());
            assertTrue(says(plan.getFirst()).contains(first.getFirst()), plan + " " + first);
            assertEquals(List.of(), hold(run, 25 * 60));
            run.player().teleport(run.layout().baseX() + 230, run.layout().groundY());
            assertEquals(List.of(), hold(run, 20 * 60, false), "held up while away");
            List<String> second = hold(run, 10 * 60);
            assertEquals(1, second.size());
            assertTrue(says(plan.get(1)).contains(second.getFirst()), plan + " " + second);
            assertEquals(List.of("msg.siege_all"), hold(run, 40 * 60));
        }
    }

    @Test
    void theSideIsDrawnFromTheSeed() {
        List<List<String>> said = new ArrayList<>();
        for (int seed = 1; seed <= 8; seed++) {
            try (Expedition run = Scenarios.all().get("finale").withWorld(new Arena()).start(seed)) {
                said.add(hold(run, 240));
            }
        }
        assertEquals(2, said.stream().distinct().count(), said.toString());
    }

    /** 60 s: a new act with 40 and with 20 left, and the lift is seen to fill to the top. */
    @Test
    void theFirstSiegeIsShorterAndItsActsFollow() {
        try (Expedition run = Scenario.named("test", "").withWorld(new Arena()).withSpec(new RunSpec(1, "msn.haul", 1, "res.iron", 40, 1, true)).start(1)) {
            RunRules.stand(run, 230);
            RunRules.idle(run, 2);
            run.loot().stow("res.iron", 40);
            RunRules.idle(run, 2);
            assertEquals(RunPhase.SURGE, run.phase());
            while (!run.offer().isEmpty()) {
                run.command(new Command.SkipCards());
            }
            RunRules.stand(run, Base.ASCENDER);
            RunRules.idle(run, 1);
            RunRules.hold(run, PlayerInput.INTERACT, 1);
            assertEquals(RunPhase.SIEGE, run.phase());
            assertEquals(60, run.siegeLeft(), 0.1f);
            assertEquals(0, lift(run), 0.01f);
            Map<String, Float> at = new HashMap<>();
            for (int i = 0; i < 70 * 60 && run.siegeLeft() > 0; i++) {
                while (!run.offer().isEmpty()) {
                    run.command(new Command.SkipCards());
                }
                hold(run, 1).forEach(id -> at.put(id, run.siegeLeft()));
                assertEquals(1 - run.siegeLeft() / 60, lift(run), 0.001f);
            }
            assertEquals(40, at.get("msg.siege_heavy"), 0.1f);
            assertEquals(20, at.get("msg.siege_all"), 0.1f);
            assertEquals(1, lift(run));
        }
    }

    private static float lift(Expedition run) {
        return run.props().stream().filter(p -> p.type().equals("prop.ascender")).findFirst().orElseThrow().value01();
    }

    @Test
    void aPlanHasTwoDifferentActsAndEndsWithAll() {
        Set<SiegeAct> seen = EnumSet.noneOf(SiegeAct.class);
        for (int seed = 1; seed <= 200; seed++) {
            List<SiegeAct> plan = PhaseSystem.plan(Rng.of(seed, "siege.acts"), false);
            assertEquals(3, Set.copyOf(plan).size(), plan.toString());
            assertEquals(SiegeAct.ALL, plan.getLast());
            seen.addAll(plan);
        }
        assertEquals(EnumSet.allOf(SiegeAct.class), seen);
        assertEquals(List.of(SiegeAct.ONE_SIDE, SiegeAct.HEAVY, SiegeAct.ALL), PhaseSystem.plan(Rng.of(1, "siege.acts"), true));
    }

    private static Prop stuck(Expedition run) {
        return run.props().stream().filter(p -> p.type().equals("prop.counterweight") && p.state().equals("jammed")).findFirst().orElse(null);
    }

    /** Ticks until a weight sticks, at the Ascender. */
    private static int untilStuck(Expedition run) {
        int i = 0;
        while (stuck(run) == null && i < 100 * 60) {
            hold(run, 1);
            i++;
        }
        return i;
    }

    @Test
    void aStuckWeightHalvesTheChargeUntilSomebodyHasStoodByIt() {
        try (Expedition run = RunRules.finale(false)) {
            assertTrue(untilStuck(run) > 200);
            float left = run.siegeLeft();
            hold(run, 60, false);
            assertEquals(left - 0.5f, run.siegeLeft(), 0.05f);
            assertTrue(run.mission().task().startsWith("Free the "));
            assertEquals(1, run.markers().stream().filter(m -> m.type().equals("weight")).count());
            // Two seconds, away for one, and the third.
            hold(run, 120);
            RunRules.stand(run, Base.ASCENDER);
            hold(run, 60, false);
            Prop p = stuck(run);
            assertEquals(2 / 3f, p.value01(), 0.05f);
            int under = run.swarm().spawn("enm.nest", p.x() + 14, p.y());
            int beside = run.swarm().spawn("enm.nest", p.x() + 70, p.y());
            for (int i = 0; i < 9; i++) {
                run.swarm().spawn("enm.nest", p.x() - 16 + 4 * i, p.y());
            }
            float before = health(run, under);
            float free = health(run, beside);
            run.player().teleport(p.x(), p.y());
            for (int i = 0; i < 61; i++) {
                RunRules.idle(run, 1);
                run.player().heal(100);
            }
            assertNull(stuck(run));
            RunRules.idle(run, 20);
            assertTrue(health(run, under) < before - 0.3f, "it fell on it");
            assertEquals(free, health(run, beside), 0.01f);
            assertTrue(run.feats().stream().anyMatch(f -> f.id().equals("feat.weight") && f.finished()), "ten below it");
            left = run.siegeLeft();
            hold(run, 60, false);
            assertEquals(left - 1, run.siegeLeft(), 0.05f);
        }
    }

    private static float health(Expedition run, int id) {
        return run.enemies().stream().filter(e -> e.id() == id).map(EnemyView::health01).findFirst().orElse(0f);
    }

    /** At the lift and at rest nobody frees one by chance. */
    @Test
    void neitherWeightIsInReachOfTheLift() {
        assertTrue(Base.ASCENDER - Counterweights.RIGHT > Counterweights.REACH + 20);
        assertTrue(Counterweights.LEFT < 0 && Counterweights.RIGHT > 0);
    }

    @Test
    void theFirstExpeditionHasOneAndIgnoringItOnlyTakesTime() {
        try (Expedition run = RunRules.finale(true)) {
            RunRules.stand(run, Base.ASCENDER);
            Set<Float> at = new HashSet<>();
            int ticks = 0;
            boolean was = false;
            while (run.siegeLeft() > 0 && ticks < 130 * 60 || ticks == 0) {
                hold(run, 1, false);
                RunRules.stand(run, Base.ASCENDER);
                boolean now = stuck(run) != null;
                if (now && !was) {
                    at.add(run.siegeLeft());
                }
                was = now;
                ticks++;
            }
            assertEquals(1, at.size());
            assertEquals(36, at.iterator().next(), 0.2f);
            assertEquals(0, run.siegeLeft());
            assertEquals(60 + 36, ticks / 60f, 1);
            assertNull(stuck(run));
        }
    }
}
