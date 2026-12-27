package io.worxbend.lodeember.core.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.PlayerView.WeaponView;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.SaveStores;
import io.worxbend.lodeember.core.run.Expedition;
import io.worxbend.lodeember.core.run.RunSetup;
import io.worxbend.lodeember.core.scenario.Arena;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    /** Two of a kind on the floor to the right, one magazine loaded and fired at the first; statuses anybody had meanwhile. */
    private static int fight(Stage s, String load, String enemy, int first, int second) {
        s.run.director().mode(Director.Mode.OFF);
        s.run.swarm().spawn(enemy, first, Stage.FLOOR);
        s.run.swarm().spawn(enemy, second, Stage.FLOOR);
        s.run.player().pack(0, load);
        press(s).ticks(31);
        assertEquals(load, hand(s).load());
        int had = 0;
        for (int i = 0; i < 50; i++) {
            EnemyView target = s.run.enemies().stream().min(Comparator.comparingDouble(e -> e.body().centerX())).orElse(null);
            if (target != null) {
                s.aim(target.body().centerX() - s.body().centerX(), target.body().centerY() - s.body().centerY());
            }
            s.hold(PlayerInput.FIRE).ticks(1);
            had |= s.run.enemies().stream().mapToInt(EnemyView::status).reduce(0, (a, b) -> a | b);
        }
        return had;
    }

    /** No ore is ever taken for nothing: whatever a weapon accepts changes what its shots do. */
    @Test
    void everyWeaponShowsEveryLoadItTakes() {
        for (LoadDef load : Loads.ALL.all()) {
            for (String gun : load.guns()) {
                if (gun.equals("wpn.flamer") || gun.equals("wpn.cryo_lance")) {
                    continue; // Their load is reach, see below.
                }
                try (Stage s = with(gun)) {
                    int had = fight(s, load.id(), "enm.lodeback", 200, 250);
                    String what = load.id() + " in " + gun;
                    assertTrue(s.run.enemies().stream().anyMatch(e -> e.health01() < 1), what);
                    switch (load.id()) {
                        case Loads.FIRE -> assertTrue((had & Status.BURNING) != 0, what);
                        case Loads.JUMP -> assertTrue(s.run.enemies().stream().allMatch(e -> e.health01() < 1), what);
                        case Loads.BURST -> {
                            int radius = gun.equals("wpn.mortar") ? Weapons.ALL.get(gun).blastRadius() + 6 : 9;
                            assertTrue(s.events.stream().anyMatch(e -> e instanceof GameEvent.Exploded x && x.radius() == radius), what);
                        }
                        case Loads.FROST -> assertTrue((had & Status.CHILLED) != 0, what);
                        default -> throw new AssertionError("What does " + load.id() + " do?");
                    }
                }
            }
        }
    }

    @Test
    void aStreamReachesFurtherWithItsOwnOre() {
        for (String gun : List.of("wpn.flamer", "wpn.cryo_lance")) {
            String load = gun.equals("wpn.flamer") ? Loads.FIRE : Loads.FROST;
            float[] ends = new float[2];
            for (int i = 0; i < 2; i++) {
                try (Stage s = with(gun)) {
                    if (i == 1) {
                        s.run.player().pack(0, load);
                        press(s).ticks(31);
                    }
                    s.aim(100, 0).hold(PlayerInput.FIRE).ticks(10);
                    for (GameEvent e : s.events) {
                        ends[i] = e instanceof GameEvent.Beam b ? Math.max(ends[i], b.x1() - s.body().centerX()) : ends[i];
                    }
                }
            }
            assertEquals(ends[0] + 40, ends[1], 2, gun);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"enm.rimeback", "boss.mother_furnace"})
    void rimebacksAndTheMotherFurnaceDoNotFeelFrost(String enemy) {
        for (String gun : Loads.ALL.get(Loads.FROST).guns()) {
            try (Stage s = with(gun)) {
                int had = fight(s, Loads.FROST, enemy, 200, 260);
                assertEquals(0, had & (Status.CHILLED | Status.FROZEN), gun);
                assertTrue(s.run.enemies().stream().anyMatch(e -> e.health01() < 1), gun);
            }
        }
    }

    @Test
    void anArcWithCoalDoesNotLightTheWet() {
        try (Stage s = with("wpn.arc_coil")) {
            s.run.director().mode(Director.Mode.OFF);
            s.fill(180, Stage.FLOOR - 24, 300, Stage.FLOOR, Mat.WATER);
            s.run.swarm().spawn("enm.lodeback", 210, Stage.FLOOR);
            s.run.player().pack(0, Loads.FIRE);
            press(s).ticks(31);
            s.aim(60, 0).hold(PlayerInput.FIRE);
            for (int i = 0; i < 40; i++) {
                s.ticks(1);
                assertTrue(s.run.enemies().stream().noneMatch(e -> (e.status() & Status.BURNING) != 0 && (e.status() & Status.WET) != 0));
            }
        }
    }

    /** A card that splits the shell must not triple the ore. */
    @Test
    void theShellsOfAClusterShareTheLoad() {
        for (String load : List.of(Loads.FIRE, Loads.JUMP, Loads.FROST)) {
            int[] thrown = new int[2];
            for (int i = 0; i < 2; i++) {
                try (Stage s = with("wpn.mortar")) {
                    if (i == 1) {
                        s.rank("up.oc_mortar");
                    }
                    s.run.player().pack(0, load);
                    press(s).ticks(31);
                    s.hold(PlayerInput.FIRE).ticks(1);
                    var shots = s.ctx.projectiles();
                    assertEquals(i == 0 ? 1 : 3, shots.count());
                    for (int k = 0; k < shots.count(); k++) {
                        thrown[i] += shots.spec(k).flight().hops();
                    }
                }
            }
            assertTrue(thrown[1] >= thrown[0] && thrown[1] <= thrown[0] + 2, load + " " + thrown[0] + " and " + thrown[1]);
        }
    }

    @Test
    void aLoadedShellSpillsWhereItGoesOff() {
        try (Stage s = with("wpn.mortar")) {
            s.run.player().pack(0, Loads.FROST);
            press(s).ticks(31);
            int cryo = 0;
            s.aim(80, 0).hold(PlayerInput.FIRE).ticks(1).hold(0);
            for (int i = 0; i < 120; i++) {
                s.ticks(1);
                cryo = Math.max(cryo, s.count(Mat.CRYO));
            }
            assertTrue(cryo >= 8 && cryo <= 20, "14 cells, a few still fly or boil away: " + cryo);
        }
    }

    /** Every shell of a magazine spills once, however many are in the air. */
    @Test
    void noShellOfAMagazineIsForgotten() {
        for (boolean cluster : new boolean[] {false, true}) {
            try (Stage s = with("wpn.mortar")) {
                if (cluster) {
                    s.rank("up.oc_mortar");
                }
                s.run.director().mode(Director.Mode.OFF);
                s.run.player().pack(0, Loads.FROST);
                press(s).ticks(31);
                int rounds = hand(s).ammo();
                // Straight up, so that the first are still in the air when the last one leaves.
                s.aim(60, -100);
                int spilt = 0;
                int before = 0;
                for (int i = 0; i < 600; i++) {
                    s.hold(hand(s).load() != null ? PlayerInput.FIRE : 0).ticks(1);
                    int cold = 0;
                    for (int k = 0; k < s.ctx.debris().count(); k++) {
                        cold += Cell.mat(s.ctx.debris().cell(k)) == Mat.CRYO ? 1 : 0;
                    }
                    spilt += Math.max(0, cold - before);
                    before = cold;
                }
                long blasts = s.events.stream().filter(e -> e instanceof GameEvent.Exploded).count();
                assertEquals(rounds * (cluster ? 3 : 1), blasts);
                assertEquals(0, s.ctx.projectiles().count());
                int all = rounds * (cluster ? 15 : 14);
                // Some land in the tick they start, some that lie there are blown up again by the next shell.
                assertTrue(spilt > all * 0.8 && spilt < all * 1.2, spilt + " cells of " + all);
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
