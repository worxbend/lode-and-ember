package io.worxbend.lodeember.core.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.PlayerView.WeaponView;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.SaveStores;
import io.worxbend.lodeember.core.run.Expedition;
import io.worxbend.lodeember.core.run.RunSetup;
import io.worxbend.lodeember.core.scenario.Arena;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Ore loads: what the key does, when the ore is paid, and that plain rounds are always there. */
class LoadsTest {
    private static final int COAL = Loads.ALL.get(Loads.FIRE).units();

    private static Stage with(String weapon, String... ores) {
        Stage s = new Stage();
        s.run.player().equip(0, weapon);
        for (String ore : ores) {
            s.ctx.loot().stow(ore, 20);
        }
        return s.aim(0, -100);
    }

    private static WeaponView hand(Stage s) {
        return s.run.player().weapons().get(s.run.player().weaponSlot());
    }

    private static Stage press(Stage s) {
        return s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(1);
    }

    private static int bag(Stage s, String ore) {
        return s.ctx.loot().bag().count(ore);
    }

    private static boolean told(Stage s, String notice) {
        return s.events.contains(new GameEvent.Notice(notice));
    }

    @Test
    void oreIsPaidOnceAndOnlyWhenTheMagazineIsIn() {
        try (Stage s = with("wpn.rivet_gun", "res.coal")) {
            press(s);
            assertEquals(Loads.FIRE, hand(s).next());
            assertTrue(hand(s).choosing() && hand(s).reload01() > 0);
            assertEquals(20, bag(s, "res.coal"));
            s.ticks(70);
            assertEquals(Loads.FIRE, hand(s).load());
            assertNull(hand(s).next());
            assertEquals(20 - COAL, bag(s, "res.coal"));
            // The next magazine is plain again: spending stays a deed.
            s.hold(PlayerInput.FIRE).ticks(245).hold(0).ticks(80);
            assertNull(hand(s).load());
            assertEquals(24, hand(s).ammo());
            assertEquals(20 - COAL, bag(s, "res.coal"));
        }
    }

    @Test
    void everyPressTakesTheNextOreAndTheLastOneNone() {
        try (Stage s = with("wpn.rivet_gun", "res.rimeglass", "res.coal", "res.blastspar", "res.gold")) {
            for (String load : List.of(Loads.FIRE, Loads.JUMP, Loads.BURST, Loads.FROST)) {
                press(s);
                assertEquals(load, hand(s).next());
            }
            press(s);
            assertEquals(0, hand(s).reload01(), "a full plain magazine needs nothing");
            press(s).ticks(80);
            assertEquals(Loads.FIRE, hand(s).load());
            assertEquals(60, bag(s, "res.rimeglass") + bag(s, "res.blastspar") + bag(s, "res.gold"), "looking is free");
        }
    }

    @Test
    void theOreOfTheContractComesLast() {
        try (Stage s = new Stage(new RunSpec(1, "msn.haul", 2, "res.coal", 60, 1, false), java.util.Map.of())) {
            s.ctx.loot().stow("res.coal", 20);
            s.ctx.loot().stow("res.blastspar", 20);
            press(s);
            assertEquals(Loads.BURST, hand(s).next());
            press(s);
            assertEquals(Loads.FIRE, hand(s).next());
        }
    }

    @Test
    void withoutOreTheGunStaysReady() {
        try (Stage s = with("wpn.rivet_gun")) {
            press(s);
            assertTrue(told(s, "msg.no_load"));
            assertEquals(0, hand(s).reload01());
            s.ctx.loot().stow("res.coal", 20);
            press(s);
            assertTrue(s.ctx.loot().pay(Loads.ALL.get(Loads.FIRE).cost().times(2)), "spent on something else meanwhile");
            s.ticks(80);
            assertTrue(told(s, "msg.load_gone"));
            assertNull(hand(s).load());
            assertEquals(24, hand(s).ammo(), "plain, but full");
        }
    }

    @Test
    void oreRoundsAreNeverThrownAwayByHabit() {
        try (Stage s = with("wpn.rivet_gun", "res.coal")) {
            press(s).ticks(70);
            s.hold(PlayerInput.FIRE).ticks(60).hold(0).ticks(1);
            int left = hand(s).ammo();
            s.hold(PlayerInput.RELOAD).ticks(1).hold(0).ticks(300);
            assertTrue(told(s, "msg.load_in"));
            assertEquals(left, hand(s).ammo(), "nor topped up with plain ones");
            // Put away and taken out again it is still the same magazine.
            s.run.player().equip(0, "wpn.mortar");
            s.run.player().equip(0, "wpn.rivet_gun");
            assertEquals(left, hand(s).ammo());
            assertEquals(Loads.FIRE, hand(s).load());
            // Thinking about another load and leaving it keeps them too.
            s.ctx.loot().stow("res.gold", 5);
            press(s);
            assertEquals(Loads.FIRE, hand(s).next());
            press(s);
            assertEquals(Loads.JUMP, hand(s).next());
            press(s);
            assertEquals(left, hand(s).ammo());
            assertEquals(Loads.FIRE, hand(s).load());
        }
    }

    @Test
    void aPackedMagazineIsQuickAndGoesFirst() {
        try (Stage s = with("wpn.rivet_gun", "res.coal")) {
            s.run.player().pack(1, Loads.FIRE);
            press(s).ticks(30);
            assertEquals(Loads.FIRE, hand(s).load());
            assertEquals(20, bag(s, "res.coal"));
            // Now the pocket is empty, and the usual time and price count again.
            s.hold(PlayerInput.FIRE).ticks(20).hold(0);
            press(s).ticks(30);
            assertTrue(hand(s).reload01() > 0);
            s.ticks(40);
            assertEquals(20 - COAL, bag(s, "res.coal"));
        }
    }

    @Test
    void aGunTakesOnlyWhatFeedsIt() {
        try (Stage s = with("wpn.cryo_lance", "res.coal")) {
            press(s);
            assertTrue(told(s, "msg.no_load"));
            s.ctx.loot().stow("res.rimeglass", 20);
            press(s);
            assertEquals(Loads.FROST, hand(s).next());
        }
        Loads.ALL.all().forEach(l -> l.guns().forEach(g -> assertTrue(Weapons.ALL.has(g), l.id() + " " + g)));
    }

    @Test
    void aHalfEmptyMagazineFillsUpByItselfAndNeverInTheWay() {
        try (Stage s = with("wpn.rivet_gun")) {
            s.hold(PlayerInput.FIRE).ticks(60).hold(0).ticks(155);
            int left = hand(s).ammo();
            assertTrue(left < 24);
            assertEquals(0, hand(s).reload01(), "it counts as ready");
            s.hold(PlayerInput.FIRE).ticks(1).hold(0);
            assertEquals(left - 1, hand(s).ammo(), "a shot goes off at once");
            s.ticks(230);
            assertEquals(24, hand(s).ammo());
        }
    }

    @Test
    void theFirstContractKnowsNoLoads() {
        Profile p = Profile.fresh(1);
        try (Expedition run = Expedition.start(new RunSetup(RunSpec.first(1), p, SaveStores.memory(p), new Arena(), 1, 0), _ -> {})) {
            ((io.worxbend.lodeember.core.api.RunContext) run).loot().stow("res.coal", 20);
            run.tick(new PlayerInput(PlayerInput.LOAD, 0, 0));
            assertTrue(!run.player().loads() && run.player().weapons().getFirst().next() == null);
        }
    }

    @Test
    void whatIsLoadedIsPartOfTheRun() {
        long[] hashes = new long[2];
        for (int i = 0; i < 2; i++) {
            try (Stage s = with("wpn.rivet_gun")) {
                if (i == 1) {
                    s.run.player().pack(0, Loads.FIRE);
                }
                s.ticks(1);
                hashes[i] = s.run.hash();
            }
        }
        assertNotEquals(hashes[0], hashes[1]);
    }

    @Test
    void loadedRoundsDoWhatTheySay() {
        for (LoadDef load : Loads.ALL.all()) {
            for (String gun : List.of("wpn.rivet_gun", "wpn.scattergun")) {
                try (Stage s = with(gun)) {
                    s.run.director().mode(io.worxbend.lodeember.core.api.Director.Mode.OFF);
                    int near = s.run.swarm().spawn("enm.lodeback", 200, Stage.FLOOR);
                    s.run.swarm().spawn("enm.lodeback", 250, Stage.FLOOR);
                    s.run.player().pack(0, load.id());
                    press(s).ticks(31);
                    s.aim(40, 0).hold(PlayerInput.FIRE).ticks(20);
                    assertTrue(s.run.enemies().stream().anyMatch(e -> e.id() == near && e.health01() < 1), load.id() + " " + gun);
                    if (load.id().equals(Loads.BURST)) {
                        assertTrue(s.events.stream().anyMatch(e -> e instanceof GameEvent.Exploded));
                    }
                    if (load.id().equals(Loads.JUMP)) {
                        assertTrue(s.run.enemies().stream().allMatch(e -> e.health01() < 1), "both " + gun);
                    }
                }
            }
        }
    }

    @Test
    void frostRoundsPutEmberOut() {
        try (Stage s = with("wpn.scattergun")) {
            s.fill(200, 280, 220, 320, Mat.EMBER);
            s.run.player().pack(0, Loads.FROST);
            press(s).ticks(31);
            int before = s.count(Mat.EMBER);
            s.aim(40, 0).hold(PlayerInput.FIRE).ticks(200);
            assertTrue(s.count(Mat.EMBER) < before - 20, before + " to " + s.count(Mat.EMBER));
        }
    }
}
