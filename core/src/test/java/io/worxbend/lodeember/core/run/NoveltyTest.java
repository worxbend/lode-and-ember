package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.SiegeAct;
import io.worxbend.lodeember.core.gen.Fork;
import io.worxbend.lodeember.core.gen.LayeredWorldGen;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.meta.Novelty;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.SaveStores;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Nobody meets everything at once, and what a short way is good for on the way up. */
@ResourceLock("big-world")
class NoveltyTest {
    /** At the lowest gate of layer 2, with the quota in the bag and so many contracts behind. */
    private static Expedition woken(int practice) {
        Profile p = Profile.fresh(1);
        Expedition run = Expedition.start(new RunSetup(new RunSpec(2, "msn.haul", 2, "res.gold", 40, 1, false), p, SaveStores.memory(p),
                new LayeredWorldGen(), 1, practice), _ -> { });
        Place gate = run.layout().places(Place.Type.GATE).stream().filter(g -> g.tier() == 2).max(Comparator.comparingInt(Place::y)).orElseThrow();
        run.player().teleport(gate.x(), gate.y());
        run.loot().stow("res.gold", 40);
        return run;
    }

    private static void idle(Expedition run, int ticks) {
        for (int i = 0; i < ticks; i++) {
            run.player().heal(200);
            run.tick(PlayerInput.NONE);
            while (!run.offer().isEmpty()) {
                run.command(new io.worxbend.lodeember.core.api.Command.PickCard(0));
            }
        }
    }

    @Test
    void theSecondContractHasNeitherShardsNorNewActs() {
        try (Expedition run = woken(1)) {
            idle(run, 400);
            assertEquals(RunPhase.SURGE, run.phase());
            assertEquals(0, run.shards().opened());
            assertTrue(run.siegePlan().isEmpty());
            assertEquals(List.of(SiegeAct.ONE_SIDE, SiegeAct.HEAVY, SiegeAct.ALL), run.phases().plan());
            assertFalse(RunRules.events(run).contains(new GameEvent.Notice("msg.siege_plan")));
        }
    }

    @Test
    void thingsComeInSteps() {
        for (int done = 0; done < 5; done++) {
            int n = done;
            long shown = List.of(Novelty.values()).stream().filter(v -> v.shownAfter(n)).count();
            assertEquals(done < 2 ? 0 : done == 2 ? 4 : 6, shown, "after " + done);
        }
        assertTrue(List.of(Novelty.values()).stream().allMatch(v -> v.shownAfter(Novelty.VETERAN)));
    }

    @Test
    void upAShortWayIsAnEscapeAndDownIsNot() {
        try (Expedition run = woken(Novelty.VETERAN)) {
            idle(run, 2);
            assertEquals(RunPhase.SURGE, run.phase());
            Fork f = run.layout().forks().stream().filter(o -> o.tier() == 2).findFirst().orElseThrow();
            int last = f.x().length - 1;
            int[][] way = {{f.x()[0], f.y()[0]}, {f.left() + f.w() / 2, f.top() + f.h() / 2}, {f.x()[last], f.y()[last]}};
            for (int i = 0; i < 3; i++) {
                go(run, way[i]);
            }
            assertFalse(earned(run), "that was down");
            go(run, way[0]);
            assertFalse(earned(run), "past the hall, by a gate for example");
            go(run, way[2]);
            go(run, way[1]);
            go(run, way[0]);
            assertTrue(earned(run));
        }
    }

    private static void go(Expedition run, int[] to) {
        run.player().teleport(to[0], to[1]);
        idle(run, 1);
    }

    private static boolean earned(Expedition run) {
        return run.feats().stream().anyMatch(v -> v.id().equals("feat.short_way") && v.finished());
    }
}
