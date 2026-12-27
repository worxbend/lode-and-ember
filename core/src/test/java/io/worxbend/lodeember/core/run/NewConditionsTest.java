package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.meta.Conditions;
import io.worxbend.lodeember.core.phys.Blast;
import io.worxbend.lodeember.core.scenario.Arena;
import io.worxbend.lodeember.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

/** Conditions that change a rule: game-design.md section 7. What they do in whole contracts is for the bench. */
class NewConditionsTest {
    private static Expedition arena(String condition) {
        RunSpec spec = new RunSpec(1, "msn.haul", 2, "res.gold", 180, 1, false, condition);
        return Scenario.named("test", "").withWorld(new Arena()).withSpec(spec).start(1);
    }

    private static int hole(String condition) {
        try (Expedition run = arena(condition)) {
            int x = run.layout().baseX() + 300;
            int y = run.layout().groundY() + 60;
            for (int dy = -50; dy <= 50; dy++) {
                for (int dx = -50; dx <= 50; dx++) {
                    run.world().put(x + dx, y + dy, Mat.STONE);
                }
            }
            run.blast(new Blast(x, y, 16, 40, 0, TargetGroup.PLAYER, false));
            RunRules.idle(run, 1);
            int r = 0;
            while (run.world().mat(x + r, y) != Mat.STONE) {
                r++;
            }
            return r;
        }
    }

    @Test
    void brittleRockBreaksTwiceAsFar() {
        int usual = hole(null);
        assertEquals(2 * usual, hole(Conditions.BRITTLE), 4, "usual " + usual);
    }

    @Test
    void heavyOreSlowsAndTheVaultAddsAQuarter() {
        try (Expedition run = arena(Conditions.HEAVY_BAG)) {
            RunRules.stand(run, 0);
            float light = run.stats().get(Stat.WALK_SPEED);
            run.loot().stow("res.iron", run.bag().capacity());
            RunRules.idle(run, 1);
            assertEquals(light * (1 - Conditions.HEAVY_SLOWS), run.stats().get(Stat.WALK_SPEED), 0.01f);
            int units = run.bag().count("res.iron");
            int had = run.profile().banked("res.iron");
            run.base().deposit();
            assertEquals(had + units + units / 4, run.profile().banked("res.iron"));
            assertEquals(units, run.bank().broughtHome("res.iron"), "the share counts for no quota");
            RunRules.idle(run, 1);
            assertEquals(light, run.stats().get(Stat.WALK_SPEED), 0.01f);
            // Three and one: small bags lose nothing against a big one.
            run.loot().stow("res.gold", 3);
            run.base().deposit();
            int gold = run.profile().banked("res.gold");
            run.loot().stow("res.gold", 1);
            run.base().deposit();
            assertEquals(gold + 2, run.profile().banked("res.gold"));
        }
    }

    @Test
    void restlessHasWeightsThatNeverStick() {
        assertTrue(jams(null) > 0);
        assertEquals(0, jams(Conditions.RESTLESS));
    }

    private static int jams(String condition) {
        RunSpec spec = new RunSpec(3, "msn.haul", 2, "res.iron", 60, 1, false, condition);
        try (Expedition run = Scenario.named("test", "").withSpec(spec).start(3)) {
            run.loot().stow("res.iron", 60);
            int n = 0;
            for (int i = 0; i < 60 * 60; i++) {
                run.player().heal(200);
                run.player().shield(1);
                RunRules.guard(run);
                RunRules.idle(run, 1);
                while (!run.offer().isEmpty()) {
                    run.command(new io.worxbend.lodeember.core.api.Command.PickCard(0));
                }
                n += run.markers().stream().anyMatch(m -> m.type().equals("weight")) ? 1 : 0;
            }
            return n;
        }
    }

    @Test
    void noCardForWhatTheDarkGivesAnyway() {
        try (Expedition run = arena(Conditions.LIGHTS_OUT)) {
            for (int i = 0; i < 60; i++) {
                run.levels().freeChoice(io.worxbend.lodeember.core.meta.UpgradeDef.Rarity.RARE);
                RunRules.idle(run, 1);
                assertTrue(run.offer().stream().noneMatch(c -> c.upgradeId().equals("up.prospector")));
                run.levels().dealAgain();
            }
        }
    }
}
