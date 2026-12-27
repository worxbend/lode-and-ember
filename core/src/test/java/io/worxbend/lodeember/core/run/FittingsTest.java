package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.player.Fittings;
import io.worxbend.lodeember.core.player.Loads;
import io.worxbend.lodeember.core.player.Weapons;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Buying, changing and saving fittings, and packing magazines at the Forge. */
class FittingsTest {
    private static final Profile SMITH = RunRules.RICH.withBuildings(Map.of("bld.hearth", 5, "bld.forge", 5));

    private static void act(Expedition run, Command c) {
        run.command(c);
        RunRules.idle(run, 1);
    }

    private static String fitted(Expedition run) {
        return run.player().weapons().getFirst().fitting();
    }

    @Test
    void everyWeaponHasOneFittingItCanPay() {
        assertTrue(Weapons.ALL.all().stream().allMatch(w -> Fittings.of(w.id()) != null));
        Fittings.ALL.all().forEach(f -> assertTrue(f.rounds() <= Weapons.ALL.get(f.weapon()).magazine() && !Weapons.ALL.has(f.id()), f.id()));
    }

    @Test
    void aFittingIsBoughtOnceAndChangedForNothing() {
        try (Expedition run = RunRules.arena(SMITH)) {
            act(run, new Command.Craft("fit.double"));
            assertTrue(!run.profile().unlocked().contains("fit.double"), "no Scattergun yet");
            act(run, new Command.Craft("fit.bolts"));
            assertEquals("fit.bolts", fitted(run));
            int iron = run.profile().banked("res.iron");
            act(run, new Command.Fit("wpn.rivet_gun", null));
            assertNull(fitted(run));
            assertNull(run.profile().loadout().get("fit.wpn.rivet_gun"));
            act(run, new Command.Fit("wpn.rivet_gun", "fit.bolts"));
            act(run, new Command.Fit("wpn.rivet_gun", "fit.air_fuse"));
            act(run, new Command.Craft("fit.bolts"));
            assertEquals("fit.bolts", fitted(run));
            assertEquals(iron, run.profile().banked("res.iron"));
            RunRules.stand(run, 300);
            act(run, new Command.Fit("wpn.rivet_gun", null));
            assertEquals("fit.bolts", fitted(run), "only at the base");
        }
    }

    @Test
    void theNextRunStartsWithItAndUnknownOnesCountAsPlain() {
        Profile p = SMITH.withUnlocked(Set.of("fit.bolts", "fit.star"));
        try (Expedition run = RunRules.arena(p.withLoadout(Map.of("slot.0", "wpn.rivet_gun", "fit.wpn.rivet_gun", "fit.bolts")))) {
            assertEquals("fit.bolts", fitted(run));
        }
        for (String odd : List.of("fit.star", "fit.double", "wpn.mortar")) {
            try (Expedition run = RunRules.arena(p.withLoadout(Map.of("slot.0", "wpn.rivet_gun", "fit.wpn.rivet_gun", odd)))) {
                assertNull(fitted(run), odd);
                assertEquals(odd, run.profile().loadout().get("fit.wpn.rivet_gun"), "kept for the version that knows it");
            }
        }
    }

    @Test
    void packingTakesFromTheVaultAndGivesBackInFull() {
        try (Expedition run = RunRules.arena(SMITH)) {
            // The feats pay for a rich start first.
            RunRules.idle(run, 2);
            Map<String, Integer> bank = run.profile().bank();
            act(run, new Command.Pack(0, Loads.FIRE));
            act(run, new Command.Pack(1, Loads.FROST));
            act(run, new Command.Pack(3, Loads.FROST));
            assertEquals(Arrays.asList(Loads.FIRE, Loads.FROST, null), run.player().pockets());
            assertEquals(bank.get("res.coal") - Loads.ALL.get(Loads.FIRE).units(), run.profile().banked("res.coal"));
            act(run, new Command.Pack(0, Loads.BURST));
            assertEquals(bank.get("res.coal"), run.profile().banked("res.coal"));
            int home = run.bank().broughtHome();
            act(run, new Command.Abandon());
            assertEquals(bank, run.profile().bank(), "what was not used goes back");
            assertEquals(home, run.bank().broughtHome(), "and counts for nothing");
        }
    }

    @Test
    void pocketsComeWithTheForge() {
        for (int level = 1; level <= 5; level++) {
            try (Expedition run = RunRules.arena(SMITH.withBuildings(Map.of("bld.forge", level)))) {
                assertEquals(List.of(0, 1, 2, 2, 3).get(level - 1), run.player().pockets().size());
            }
        }
        try (Expedition run = RunRules.arena(SMITH)) {
            RunRules.idle(run, 2);
            run.bank().change(run.profile().withBank(Map.of("res.coal", 3)));
            act(run, new Command.Pack(0, Loads.FIRE));
            assertTrue(RunRules.noticed(run, "msg.cannot_pay"));
            assertNull(run.player().pockets().getFirst());
        }
    }
}
