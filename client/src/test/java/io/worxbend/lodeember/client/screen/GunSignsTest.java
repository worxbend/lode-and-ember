package io.worxbend.lodeember.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.client.gfx.LoadInk;
import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.PlayerView.WeaponView;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.SaveStores;
import io.worxbend.lodeember.core.player.LoadDef;
import io.worxbend.lodeember.core.player.Loads;
import io.worxbend.lodeember.core.run.Expedition;
import io.worxbend.lodeember.core.run.RunSetup;
import io.worxbend.lodeember.core.scenario.Arena;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** What the HUD and the hints say about magazines, on a real run without a window. */
class GunSignsTest {
    private final Arena arena = new Arena();
    private Expedition run = start(new RunSpec(1, "msn.haul", 2, "res.gold", 60, 1, false), 99);
    private GunSigns signs = new GunSigns(run);

    private Expedition start(RunSpec spec, int practice) {
        Profile p = Profile.fresh(1).withBuildings(Map.of("bld.forge", 5)).withUnlocked(Set.of("wpn.scattergun"));
        Expedition e = Expedition.start(new RunSetup(spec, p, SaveStores.memory(p), arena, 1, practice), _ -> { });
        e.player().equip(0, "wpn.rivet_gun");
        e.player().equip(1, "wpn.scattergun");
        e.player().teleport(arena.baseX() + 300, arena.groundY());
        return e;
    }

    @AfterEach
    void close() {
        run.close();
    }

    private void tick(int buttons, int n) {
        for (int i = 0; i < n; i++) {
            noCards();
            run.tick(new PlayerInput(buttons, run.player().body().centerX() + 60, run.player().body().centerY() - 40));
            signs.tick();
        }
    }

    /** Ore and kills bring levels, and a run with open cards stands still. */
    private void noCards() {
        while (!run.offer().isEmpty()) {
            run.command(new Command.SkipCards());
        }
    }

    private void press() {
        tick(PlayerInput.LOAD, 1);
        tick(0, 1);
    }

    private void carry(String ore, int units) {
        ((RunContext) run).loot().stow(ore, units);
    }

    @Test
    void theLineNamesThePriceAndWhatIsLeft() {
        carry("res.coal", 32);
        carry("res.gold", 9);
        assertNull(signs.choice());
        press();
        assertEquals("Fire: 8 of 32 coal", signs.choice().text());
        assertFalse(signs.choice().owed());
        press();
        assertEquals("Jump: 5 of 9 gold", signs.choice().text());
        assertTrue(signs.choice().owed(), "the contract wants gold");
        press();
        assertEquals("Plain rounds", signs.choice().text());
        tick(0, GunSigns.STAY + 1);
        assertNull(signs.choice());
    }

    @Test
    void theLineStaysAMomentAfterTheReload() {
        carry("res.coal", 32);
        press();
        while (run.player().weapons().getFirst().reload01() > 0) {
            tick(0, 1);
        }
        assertEquals("Fire: 8 of 32 coal", signs.choice().text());
        tick(0, GunSigns.STAY);
        assertNull(signs.choice());
    }

    @Test
    void packedMagazinesCostNothingMore() {
        carry("res.coal", 32);
        run.player().pack(0, Loads.FIRE);
        press();
        assertEquals("Fire: packed", signs.choice().text());
    }

    @Test
    void theKeyShowsOnlyWhileItDoesSomething() {
        assertFalse(signs.offers(run.player().weapons().getFirst()));
        carry("res.coal", 7);
        assertFalse(signs.offers(run.player().weapons().getFirst()), "one too few");
        carry("res.coal", 1);
        assertTrue(signs.offers(run.player().weapons().getFirst()));
        assertFalse(signs.offers(new WeaponView("wpn.cryo_lance", 60, 60, 0)), "it takes no coal");
        run.player().pack(0, Loads.FROST);
        assertTrue(signs.offers(new WeaponView("wpn.cryo_lance", 60, 60, 0)));
    }

    @Test
    void anEmptyGunClicksAndCallsTheOther() {
        assertFalse(signs.dry(true), "it can shoot");
        signs.dry(false);
        tick(PlayerInput.FIRE, 20);
        tick(PlayerInput.RELOAD, 1);
        assertTrue(signs.dry(true));
        assertFalse(signs.dry(true), "once for each press");
        assertTrue(signs.calls(1, false));
        assertFalse(signs.calls(0, false));
        int changes = 0;
        boolean lit = true;
        for (int i = 0; i < 60; i++) {
            tick(0, 1);
            changes += signs.calls(1, false) != lit ? 1 : 0;
            lit = signs.calls(1, false);
        }
        assertEquals(3, changes, "two blinks: off, on, off");
        assertFalse(signs.calls(1, true));
    }

    @Test
    void everyLoadHasAnInkAndAPicture() {
        Set<Integer> inks = new java.util.HashSet<>();
        for (LoadDef d : Loads.ALL.all()) {
            inks.add(LoadInk.color(d.id()));
            assertNotNull(LoadInk.glyph(d.id()), d.id());
        }
        assertEquals(Loads.ALL.all().size(), inks.size());
    }

    // Hints

    private Hints hints(List<String> learned) {
        Set<String> known = Set.of("hint.move", "hint.wake", "hint.siege", "hint.shoot", "hint.drill", "hint.ore", "hint.gate", "hint.bag",
                "hint.coal", "hint.gold", "hint.recall", "hint.build");
        Profile p = run.profile().withHints(known);
        return new Hints(new Staged(run).with("phase", RunPhase.OBJECTIVE).with("profile", p).run(), learned::add);
    }

    private void look(Hints h, int buttons, int n) {
        for (int i = 0; i < n; i++) {
            noCards();
            run.tick(new PlayerInput(buttons, run.player().body().centerX() + 60, run.player().body().centerY() - 40));
            run.player().heal(100);
            run.drain(h::event);
            h.tick();
        }
    }

    private void enemy() {
        run.swarm().spawn("enm.lodeback", Math.round(run.player().body().centerX()) + 80, arena.groundY());
    }

    @Test
    void theHintNamesTheOreThatIsCarriedUntilItWasLoaded() {
        List<String> learned = new ArrayList<>();
        Hints h = hints(learned);
        carry("res.gold", 20);
        carry("res.blastspar", 8);
        look(h, 0, 20);
        assertNull(h.current(), "nobody to shoot at");
        enemy();
        look(h, 0, 20);
        assertEquals("{LOAD} loads blastspar: the next magazine bursts", h.current());
        look(h, PlayerInput.LOAD, 1);
        look(h, 0, 90);
        assertTrue(learned.contains("hint.load"));
    }

    /** Ore in a stream gives reach and nothing else, so the hint must not promise fire. */
    @Test
    void theHintSaysWhatAStreamGets() {
        run.player().equip(0, "wpn.flamer");
        Hints h = hints(new ArrayList<>());
        carry("res.coal", 20);
        enemy();
        look(h, 0, 20);
        assertEquals("{LOAD} loads coal: the next magazine reaches further", h.current());
    }

    /** An icicle is a shot and no stream: its ore freezes at once. */
    @Test
    void theHintKnowsTheIciclePress() {
        run.player().equip(0, "wpn.cryo_lance");
        run.player().fit("wpn.cryo_lance", "fit.icicle");
        Hints h = hints(new ArrayList<>());
        carry("res.rimeglass", 20);
        enemy();
        look(h, 0, 20);
        assertEquals("{LOAD} loads rimeglass: the next magazine freezes", h.current());
    }

    @Test
    void theReticleCountsShotsAndNotRounds() {
        assertEquals(3, GunSigns.shots(new WeaponView("wpn.scattergun", 3, 6, 0)));
        assertEquals(2, GunSigns.shots(new WeaponView("wpn.scattergun", 3, 6, 0, null, null, false, "fit.double")), "both barrels, then one");
        assertEquals(1, GunSigns.shots(new WeaponView("wpn.cryo_lance", 8, 60, 0, null, null, false, "fit.icicle")));
    }

    @Test
    void packedMagazinesAndTheOtherGunAreExplained() {
        List<String> learned = new ArrayList<>();
        Hints h = hints(learned);
        run.player().pack(0, Loads.FIRE);
        enemy();
        look(h, 0, 20);
        assertEquals("{LOAD} loads a packed magazine at once", h.current());
        look(h, PlayerInput.LOAD, 1);
        look(h, 0, 60);
        assertTrue(learned.contains("hint.pocket"));
        look(h, PlayerInput.FIRE, 2);
        carry("res.coal", 8);
        look(h, PlayerInput.LOAD, 1);
        look(h, 0, 16);
        assertTrue(run.player().weapons().getFirst().choosing());
        assertFalse(String.valueOf(h.current()).startsWith("Empty?"), "loading on purpose is no empty gun");
        look(h, 0, 120);
        for (int i = 0; i < 2; i++) {
            run.player().selectWeapon(1);
            look(h, 0, 16);
            for (int t = 0; t < 600 && run.player().weapons().get(1).ammo() > 0; t++) {
                look(h, PlayerInput.FIRE, 1);
            }
            enemy();
            look(h, PlayerInput.FIRE, 16);
            assertEquals("Empty? {NEXT_WEAPON} takes the other gun", h.current());
            run.player().selectWeapon(0);
            look(h, 0, 120);
        }
        assertTrue(learned.contains("hint.swap"), learned.toString());
    }

    @Test
    void theFirstContractSaysNothingOfLoads() {
        run.close();
        run = start(RunSpec.first(1), 0);
        signs = new GunSigns(run);
        Hints h = hints(new ArrayList<>());
        carry("res.coal", 30);
        run.player().pack(0, Loads.FIRE);
        enemy();
        assertFalse(signs.offers(run.player().weapons().getFirst()));
        press();
        assertNull(signs.choice());
        look(h, 0, 30);
        assertNull(h.current());
    }
}
