package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.cell.HeatZone;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.gen.VentBowl;
import io.worxbend.lodeember.core.scenario.Scenario;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Choke the Vents: every way to put one out, and none to get stuck. */
class VentsTest {
    private static Prop vent(Expedition run, int i) {
        return run.props().stream().filter(p -> p.type().equals("prop.vent")).toList().get(i);
    }

    private static void beside(Expedition run, int i) {
        run.player().teleport(vent(run, i).x() - 70, vent(run, i).y());
    }

    /** Stands there, unharmed and undisturbed. */
    private static void wait(Expedition run, int ticks) {
        for (int i = 0; i < ticks; i++) {
            run.command(new Command.SkipCards());
            RunRules.idle(run, 1);
            run.enemies().stream().map(EnemyView::id).toList()
                    .forEach(id -> run.swarm().damage(id, Damage.of(100_000, Damage.Kind.BULLET, 0)));
            run.player().heal(100);
        }
    }

    private static int secondsUntilChoked(Expedition run, int i, int most) {
        for (int s = 0; s < most; s++) {
            if (vent(run, i).state().equals("open")) {
                return s;
            }
            wait(run, 60);
        }
        throw new AssertionError("still burning after " + most + " s: " + run.mission().task());
    }

    private static void flood(Expedition run, int i, int cells) {
        Prop v = vent(run, i);
        for (int k = 0; k < cells; k++) {
            run.world().put(v.x() - 40 + k % 80, v.y() - 1 - k / 80, Mat.WATER);
        }
    }

    private static void breakTheGrate(Expedition run, int i) {
        Prop v = vent(run, i);
        for (int y = 0; y < 4; y++) {
            for (int x = -10; x < 10; x++) {
                run.world().put(v.x() + x, v.y() + v.h() + y, Mat.AIR);
            }
        }
    }

    @Test
    void waterChokesAVentForGood() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            RunRules.idle(run, 2);
            assertEquals("tool.siphon", run.player().utility(), "a loaner siphon");
            assertEquals(1, vent(run, 0).value01(), 0.01f);
            flood(run, 0, 900);
            int seconds = secondsUntilChoked(run, 0, 40);
            assertTrue(seconds >= 5, "it has to stay low for a while: " + seconds);
            assertEquals(1, run.mission().done());
            Prop v = vent(run, 0);
            assertTrue(run.world().mat(v.x(), v.y() + v.h() - 2) != Mat.LAVA, "all of it is cold");
            // Whatever comes later, the tide for example.
            for (int x = -30; x < 30; x++) {
                run.world().put(v.x() + x, v.y() - 2, Mat.LAVA);
            }
            wait(run, 120);
            assertEquals(1, run.mission().done());
        }
    }

    @Test
    void aHoleInTheBottomDrainsIt() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            RunRules.idle(run, 2);
            breakTheGrate(run, 0);
            secondsUntilChoked(run, 0, 40);
            Prop v = vent(run, 0);
            int below = 0;
            for (int y = v.y() + v.h() + 4; y < v.y() + v.h() + 40; y++) {
                for (int x = v.x() - 60; x < v.x() + 60; x++) {
                    below += run.world().mat(x, y) == Mat.LAVA ? 1 : 0;
                }
            }
            assertTrue(below > 400, "it lies in the sump: " + below);
        }
    }

    @Test
    void threeVentsInThreeWaysAreAFeat() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            RunRules.idle(run, 2);
            flood(run, 0, 900);
            secondsUntilChoked(run, 0, 40);
            beside(run, 1);
            breakTheGrate(run, 1);
            secondsUntilChoked(run, 1, 40);
            assertFalse(run.feats().stream().anyMatch(f -> f.id().equals("feat.vents") && f.finished()));
            beside(run, 2);
            Prop v = vent(run, 2);
            for (int t = 0; t < 60 * 30 && !vent(run, 2).state().equals("open"); t++) {
                run.heat(new HeatZone(v.x() + t % 60 - 30, v.y() + 6, 20, 60, true));
                if (t % 6 == 0) {
                    run.events().emit(new GameEvent.Beam("vfx.cryo", v.x() - 60, v.y() - 10, v.x(), v.y() + 4));
                }
                wait(run, 1);
            }
            assertEquals(3, run.mission().done());
            assertTrue(run.feats().stream().anyMatch(f -> f.id().equals("feat.vents") && f.finished()));
        }
    }

    @Test
    void coldChokesIt() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            Prop v = vent(run, 0);
            for (int t = 0; t < 60 * 30 && !vent(run, 0).state().equals("open"); t++) {
                run.heat(new HeatZone(v.x() + t % 60 - 30, v.y() + 6, 20, 60, true));
                wait(run, 1);
            }
            assertEquals(1, run.mission().done());
        }
    }

    @Test
    void whoOnlyStandsThereIsHelpedByTheAir() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            int seconds = secondsUntilChoked(run, 0, 240);
            assertTrue(seconds > 45, "but water is quicker: " + seconds);
        }
    }

    @Test
    void aLidOverTheBowlDoesNotLockTheContract() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 2);
            Prop v = vent(run, 2);
            for (int x = -VentBowl.HALF; x < VentBowl.HALF; x++) {
                run.world().put(v.x() + x, v.y() + 2, Mat.BUILT_METAL);
            }
            secondsUntilChoked(run, 2, 300);
        }
    }

    @Test
    void anOpenedLakeOfLavaCannotFeedAVentForEver() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 1);
            Prop v = vent(run, 1);
            flood(run, 1, 150);
            for (int s = 0; s < 240 && !vent(run, 1).state().equals("open"); s++) {
                for (int x = 0; x < 10; x++) {
                    run.world().put(v.x() + x, v.y() - 6, Mat.LAVA);
                }
                float before = vent(run, 1).value01();
                wait(run, 60);
                assertTrue(vent(run, 1).value01() < before + 0.03f, "never hotter again");
            }
            assertEquals(1, run.mission().done());
        }
    }

    @Test
    void itSpitsAFewTicksAndSaysSoBefore() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            List<Long> warned = new ArrayList<>();
            List<Long> spat = new ArrayList<>();
            run.events().on(GameEvent.Cue.class, c -> {
                if (c.y() != vent(run, 0).y()) {
                    return;
                }
                if (c.id().equals("sfx.vent_swell")) {
                    warned.add(run.tick());
                } else if (c.id().equals("vfx.vent_spit")) {
                    spat.add(run.tick());
                }
            });
            wait(run, 60 * 40);
            assertTrue(spat.size() == 1 || spat.size() == 2, "one in 25 s: " + spat);
            assertEquals(VentsContract.SPIT_WARNING * 60, spat.getFirst() - warned.getFirst(), 3);
            breakTheGrate(run, 0);
            secondsUntilChoked(run, 0, 40);
            spat.clear();
            run.player().teleport(vent(run, 0).x() + 70, vent(run, 0).y());
            wait(run, 60 * 30);
            assertTrue(vent(run, 0).state().equals("open") && spat.isEmpty(), "a dead vent is silent: " + spat);
        }
    }

    @Test
    void theThirdWakesTheDeep() {
        try (Expedition run = RunRules.scenario("vents")) {
            float before = 0;
            for (int i = 0; i < 3; i++) {
                beside(run, i);
                RunRules.idle(run, 2);
                assertEquals(RunPhase.OBJECTIVE, run.phase());
                breakTheGrate(run, i);
                flood(run, i, 500);
                secondsUntilChoked(run, i, 60);
                assertTrue(run.mission().progress01() > before);
                before = run.mission().progress01();
            }
            assertEquals(RunPhase.SURGE, run.phase());
            assertTrue(RunRules.noticed(run, "msg.wake_warning"));
        }
    }

    /** What is in the bowl has to be put out where it is; what has run into the sump may be carried anywhere. */
    @Test
    void theSiphonDoesNotCarryAVentAway() {
        try (Expedition run = RunRules.scenario("vents")) {
            Prop v = vent(run, 0);
            run.player().teleport(v.x() - VentBowl.HALF - 6, v.y());
            RunRules.idle(run, 30);
            while (run.player().utilityAmount() > 0) {
                run.tick(new PlayerInput(PlayerInput.UTILITY, v.x() - 200, v.y() - 60));
            }
            RunRules.idle(run, 5);
            float before = vent(run, 0).value01();
            List<String> said = new ArrayList<>();
            run.events().on(GameEvent.Notice.class, n -> said.add(n.id()));
            for (int i = 0; i < 90; i++) {
                run.player().heal(100);
                run.tick(new PlayerInput(PlayerInput.UTILITY, v.x() - 22, v.y() + 5));
            }
            assertEquals(0, run.player().utilityAmount(), "nothing in the tank");
            assertTrue(vent(run, 0).value01() > before - 0.05f, "the lava stays: " + vent(run, 0).value01());
            assertEquals(List.of("msg.vent_thick"), said.stream().filter("msg.vent_thick"::equals).toList(), "and it says why, once");
        }
    }

    /** A notch in the rim is no tap: the siphon would empty the whole bowl through it. */
    @Test
    void aNotchBesideTheBowlIsNoWayAroundThat() {
        try (Expedition run = RunRules.scenario("vents")) {
            Prop v = vent(run, 0);
            for (int x = 1; x <= 10; x++) {
                for (int y = 0; y < 10; y++) {
                    run.world().put(v.x() - VentBowl.HALF - x, v.y() + y, Mat.AIR);
                }
            }
            run.player().teleport(v.x() - VentBowl.HALF - 14, v.y());
            while (run.player().utilityAmount() > 0) {
                run.tick(new PlayerInput(PlayerInput.UTILITY, v.x() - 200, v.y() - 60));
            }
            RunRules.idle(run, 90);
            float before = vent(run, 0).value01();
            for (int i = 0; i < 90; i++) {
                run.player().heal(100);
                run.tick(new PlayerInput(PlayerInput.UTILITY, v.x() - VentBowl.HALF - 4, v.y() + 6));
            }
            assertEquals(0, run.player().utilityAmount(), "nothing in the tank");
            assertTrue(vent(run, 0).value01() > before - 0.1f, "from " + before + " to " + vent(run, 0).value01());
        }
    }

    /** First the water, then the grate: what has set must fall through and not close the way out. */
    @Test
    void crustDoesNotPlugTheHoleUnderTheGrate() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            flood(run, 0, 300);
            wait(run, 120);
            Prop v = vent(run, 0);
            for (int y = 0; y < 3; y++) {
                for (int x = -VentBowl.GRATE_HALF; x < VentBowl.GRATE_HALF; x++) {
                    run.world().put(v.x() + x, v.y() + v.h() + y, Mat.AIR);
                }
            }
            wait(run, 60 * 5);
            int neck = 0;
            for (int y = v.y() + v.h(); y < v.y() + v.h() + VentBowl.UNDER; y++) {
                for (int x = v.x() - 12; x < v.x() + 12; x++) {
                    int mat = run.world().mat(x, y);
                    neck += mat == Mat.BASALT || mat == Mat.OBSIDIAN ? 1 : 0;
                }
            }
            assertTrue(neck < 24, "crust hangs in the hole: " + neck);
        }
    }

    /** What the hint advises: from the side of the sump, with a tunnel behind, and off as soon as the lava comes. */
    @Test
    void whoCutsTheGrateAndStandsClearIsHardlyHurt() {
        try (Expedition run = RunRules.scenario("vents")) {
            Prop v = vent(run, 0);
            int grate = v.y() + v.h();
            int floor = grate + VentBowl.UNDER + 26;
            for (int d = 40; d < 140; d++) {
                int foot = floor - Math.max(0, (d - 55) / 2);
                for (int y = foot - 22; y < foot; y++) {
                    run.world().put(v.x() - d, y, Mat.AIR);
                }
            }
            run.player().teleport(v.x() - 26, floor);
            boolean runs = false;
            for (int t = 0; t < 60 * 20 && run.mission().done() == 0; t++) {
                for (int x = -58; x < 58; x++) {
                    runs |= run.world().mat(v.x() + x, grate + 11) == Mat.LAVA;
                }
                run.command(new Command.SkipCards());
                run.enemies().stream().map(EnemyView::id).toList()
                        .forEach(id -> run.swarm().damage(id, Damage.of(100_000, Damage.Kind.BULLET, 0)));
                run.tick(runs ? new PlayerInput(PlayerInput.LEFT | (t % 60 < 30 ? PlayerInput.JUMP : 0), v.x() - 200, floor - 60)
                        : new PlayerInput(PlayerInput.DRILL, v.x() - 9, grate + 1));
            }
            assertEquals(1, run.mission().done(), run.mission().task());
            assertTrue(run.player().health() > 60, "health " + run.player().health());
        }
    }

    /** Whoever cuts the grate from the sump stands under it. */
    @Test
    void crustThatFallsOnThePlayerDoesNotHoldHim() {
        try (Expedition run = RunRules.scenario("vents")) {
            beside(run, 0);
            flood(run, 0, 300);
            wait(run, 120);
            Prop v = vent(run, 0);
            int floor = v.y() + v.h() + VentBowl.UNDER + 26;
            run.player().teleport(v.x(), floor);
            breakTheGrate(run, 0);
            wait(run, 60 * 5);
            float x = run.player().body().centerX();
            for (int i = 0; i < 120; i++) {
                run.player().heal(100);
                run.tick(new PlayerInput(PlayerInput.RIGHT, x + 60, floor));
            }
            assertTrue(run.player().body().centerX() - x > 15, "free to walk");
        }
    }

    /** The second way to the water of a boiler: whoever breaks the crust gets it for nothing. */
    @Test
    @ResourceLock("big-world")
    void theWaterAboveABoilerComesDownByItself() {
        RunSpec spec = new RunSpec(4, "msn.boilers", 2, "res.coal", 3, 1, false);
        try (Expedition run = Scenario.named("test", "").withSpec(spec).start(4)) {
            List<Place> boilers = run.layout().places(Place.Type.BOILER);
            List<Place> water = run.layout().places(Place.Type.WATER_POCKET).stream().filter(p -> p.ref().equals("msn.boilers")).toList();
            int i = 0;
            while (water.get(i).x() != boilers.get(i).x()) {
                i++;
            }
            Place b = boilers.get(i);
            run.player().teleport(b.x() - 40, b.y());
            for (int x = -6; x < 6; x++) {
                for (int y = 48; y <= 60; y++) {
                    run.world().put(b.x() + x, b.y() - y, Mat.AIR);
                }
            }
            wait(run, 60 * 12);
            List<Prop> all = run.props().stream().filter(p -> p.type().equals("prop.boiler")).toList();
            assertTrue(all.get(i).value01() > 0.9f, "it runs into the tank: " + all.get(i).value01());
        }
    }
}
