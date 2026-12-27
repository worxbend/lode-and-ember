package io.worxbend.lodeember.core.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What sets each fitting apart from the plain weapon. */
class FittedTest {
    private static final int HOME = Stage.HOME;
    private static final int FLOOR = Stage.FLOOR;

    private static Stage with(String fitting) {
        Stage s = new Stage();
        s.run.director().mode(Director.Mode.OFF);
        String gun = Fittings.ALL.get(fitting).weapon();
        s.run.player().equip(0, gun);
        s.run.player().fit(gun, fitting);
        return s;
    }

    private static List<GameEvent.EnemyHurt> hurts(Stage s) {
        return s.events.stream().filter(e -> e instanceof GameEvent.EnemyHurt).map(e -> (GameEvent.EnemyHurt) e).toList();
    }

    private static int ammo(Stage s) {
        return s.run.player().weapons().getFirst().ammo();
    }

    private static Stage shot(Stage s, int ticks) {
        return s.hold(PlayerInput.FIRE).ticks(1).hold(0).ticks(ticks);
    }

    private static boolean burning(Stage s) {
        for (int y = FLOOR - 60; y < FLOOR + 4; y++) {
            for (int x = HOME; x < HOME + 200; x++) {
                int c = s.run.world().get(x, y);
                if (Cell.burning(c) || Cell.mat(c) == Mat.FIRE) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void aBoltHurtsThreeBodiesOnceEach() {
        try (Stage s = with("fit.bolts")) {
            for (int i = 0; i < 4; i++) {
                s.run.swarm().spawn("enm.lodeback", 200 + i * 45, FLOOR);
            }
            int before = ammo(s);
            shot(s.aim(60, 0), 40);
            List<GameEvent.EnemyHurt> hurts = hurts(s);
            assertEquals(3, hurts.size());
            assertEquals(3, hurts.stream().map(GameEvent.EnemyHurt::enemyId).distinct().count());
            assertEquals(before - 2, ammo(s));
        }
    }

    @Test
    void aBoltCountsAsOneRivet() {
        try (Stage s = with("fit.bolts")) {
            s.run.swarm().spawn("enm.lodeback", 200, FLOOR);
            s.aim(60, 0).hold(PlayerInput.FIRE).ticks(130);
            List<GameEvent.EnemyHurt> hurts = hurts(s);
            assertEquals(hurts.get(0).amount(), hurts.get(4).amount(), 0.01f);
            assertEquals(hurts.get(0).amount() * 1.5f, hurts.get(5).amount(), 0.01f, "five are in it now");
        }
    }

    @Test
    void theDoubleShotLiftsButNeverFasterThanAllowed() {
        try (Stage s = with("fit.double")) {
            shot(s.aim(0, 60), 0);
            assertTrue(s.body().vy < -150, "a leap, " + s.body().vy);
            // Rising already, from another push.
            s.ticks(100).aim(0, 60);
            s.body().vy = -250;
            shot(s, 0);
            assertTrue(s.body().vy < -280 && s.body().vy >= -321, "" + s.body().vy);
        }
    }

    @Test
    void theAirFuseLeavesRockBlastsparAndItsOwnerWhole() {
        try (Stage s = with("fit.air_fuse")) {
            s.fill(HOME + 20, FLOOR, HOME + 40, FLOOR + 6, Mat.BLASTSPAR);
            int stone = s.count(Mat.STONE);
            int spar = s.count(Mat.BLASTSPAR);
            float health = s.run.player().health();
            for (int i = 0; i < 4; i++) {
                shot(s.aim(24, 8), 70);
            }
            assertTrue(s.events.stream().filter(e -> e instanceof GameEvent.Exploded).count() >= 4);
            s.ticks(200);
            assertEquals(stone, s.count(Mat.STONE));
            assertEquals(spar, s.count(Mat.BLASTSPAR));
            assertEquals(health, s.run.player().health());
        }
    }

    @Test
    void theAirFuseBurstsBesideAnEnemyAndAtTheAimPoint() {
        try (Stage s = with("fit.air_fuse")) {
            shot(s.aim(100, -40), 60);
            GameEvent.Exploded e = (GameEvent.Exploded) s.events.stream().filter(x -> x instanceof GameEvent.Exploded).findFirst().orElseThrow();
            assertTrue(Math.abs(e.x() - s.body().centerX() - 100) < 12 && Math.abs(e.y() - s.body().centerY() + 40) < 12, "in the air: " + e);
            s.events.clear();
            s.run.swarm().spawn("enm.lodeback", 230, FLOOR);
            shot(s.aim(150, 0), 60);
            assertTrue(hurts(s).stream().anyMatch(h -> h.amount() > 15));
        }
    }

    @Test
    void theNozzleLeavesOilThatBurnsAfterTheTriggerIsLetGo() {
        try (Stage s = with("fit.nozzle")) {
            s.run.swarm().spawn("enm.lodeback", 230, FLOOR);
            s.aim(60, 6).hold(PlayerInput.FIRE).ticks(60);
            assertTrue(s.count(Mat.OIL) > 30, "oil " + s.count(Mat.OIL));
            assertTrue(!burning(s), "not lit yet");
            assertTrue((s.run.enemies().getFirst().status() & Status.OILED) != 0);
            assertTrue(hurts(s).isEmpty());
            s.hold(0).ticks(90);
            assertTrue(burning(s) || s.count(Mat.OIL) < 10);
            assertTrue(!hurts(s).isEmpty());
        }
    }

    @Test
    void aClickOfTheNozzleOnlyThrowsASpark() {
        try (Stage s = with("fit.nozzle")) {
            shot(s.aim(60, 6), 1);
            assertEquals(1, s.run.projectiles().count());
            assertEquals(0, s.count(Mat.OIL) + s.run.debris().count());
            // The last round throws it as well.
            s.hold(PlayerInput.FIRE).ticks(60 * 6 + 20);
            assertEquals(2, s.cues("sfx.nozzle_spark"));
        }
    }

    @Test
    void theIcicleBridgesWaterFarAwayAndFreezesTheChilled() {
        try (Stage s = with("fit.icicle")) {
            s.fill(HOME + 170, FLOOR, HOME + 240, FLOOR + 20, Mat.WATER);
            shot(s.aim(200, s.body().h / 2f + 1), 60);
            assertTrue(s.count(Mat.ICE) > 40, "ice " + s.count(Mat.ICE));
        }
        try (Stage s = with("fit.icicle")) {
            s.run.swarm().spawn("enm.lodeback", 220, FLOOR);
            shot(s.aim(60, 0), 40);
            EnemyView e = s.run.enemies().getFirst();
            assertEquals(Status.CHILLED, e.status() & (Status.CHILLED | Status.FROZEN));
            shot(s.ticks(10), 20);
            assertTrue((e.status() & Status.FROZEN) != 0);
        }
    }

    /** What each ore adds to a fitting must be something the fitting does not do by itself. */
    @Test
    void rimeglassSendsAnIcicleThroughThreeBodies() {
        for (String load : new String[] {null, Loads.FROST}) {
            try (Stage s = with("fit.icicle")) {
                for (int i = 0; i < 4; i++) {
                    s.run.swarm().spawn("enm.lodeback", 200 + i * 45, FLOOR);
                }
                if (load != null) {
                    s.run.player().pack(0, load);
                    s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(31);
                }
                s.events.clear();
                shot(s.aim(60, 0), 40);
                assertEquals(load == null ? 1 : 3, hurts(s).stream().map(GameEvent.EnemyHurt::enemyId).distinct().count(), "load " + load);
            }
        }
    }

    @Test
    void coalMakesTheSparkOfTheNozzleStronger() {
        float[] hurt = new float[2];
        for (int i = 0; i < 2; i++) {
            try (Stage s = with("fit.nozzle")) {
                s.run.swarm().spawn("enm.lodeback", 215, FLOOR);
                if (i == 1) {
                    s.run.player().pack(0, Loads.FIRE);
                    s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(31);
                }
                s.events.clear();
                s.aim(60, 0).hold(PlayerInput.FIRE).ticks(33).hold(0).ticks(20);
                hurt[i] = hurts(s).stream().map(GameEvent.EnemyHurt::amount).max(Float::compare).orElseThrow();
            }
        }
        assertEquals(2, hurt[1] / hurt[0], 0.1f);
    }

    @Test
    void anIcicleInTheRockNeverLocksItsOwnerIn() {
        try (Stage s = with("fit.icicle")) {
            s.aim(16, 9).hold(PlayerInput.FIRE).ticks(300);
            assertTrue(s.count(Mat.ICE) > 0);
            float x = s.body().x;
            s.hold(PlayerInput.RIGHT | PlayerInput.JUMP).ticks(60);
            assertTrue(s.body().x > x + 20);
        }
    }

    /** Two rods in the ceiling and floor, with a place between them. */
    private static Stage fenced() {
        Stage s = with("fit.fence");
        s.fill(HOME + 20, FLOOR - 60, HOME + 90, FLOOR - 50, Mat.STONE);
        shot(s.aim(50, 9), 95);
        shot(s.aim(50, -43), 20);
        return s;
    }

    @Test
    void theFenceHurtsWhatStandsBetweenItsRodsAndNotThePlayer() {
        try (Stage s = fenced()) {
            assertEquals(2, s.run.projectiles().count());
            assertTrue(s.beams("vfx.fence") > 10);
            int x = Math.round(s.run.projectiles().x(0));
            s.run.swarm().spawn("enm.lodeback", x, FLOOR);
            s.ticks(60);
            assertTrue(hurts(s).size() >= 2, "" + hurts(s).size());
        }
        try (Stage s = fenced()) {
            float health = s.run.player().health();
            s.run.player().teleport(Math.round(s.run.projectiles().x(0)), FLOOR);
            s.ticks(120);
            assertEquals(health, s.run.player().health());
            s.ticks(480);
            assertEquals(0, s.run.projectiles().count(), "rods do not last");
        }
    }

    @Test
    void goldInARodCarriesTheCurrentOn() {
        for (String load : new String[] {null, Loads.JUMP}) {
            try (Stage s = with("fit.fence")) {
                s.fill(HOME + 20, FLOOR - 60, HOME + 90, FLOOR - 50, Mat.STONE);
                if (load != null) {
                    s.run.player().pack(0, load);
                    s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(31);
                }
                shot(s.aim(50, 9), 95);
                shot(s.aim(50, -43), 20);
                int x = Math.round(s.run.projectiles().x(0));
                s.run.swarm().spawn("enm.lodeback", x, FLOOR);
                s.run.swarm().spawn("enm.lodeback", x + 45, FLOOR);
                s.events.clear();
                s.ticks(20);
                assertEquals(load == null ? 1 : 2, hurts(s).stream().map(GameEvent.EnemyHurt::enemyId).distinct().count(), "load " + load);
            }
        }
    }

    @Test
    void theThreeShellsOfAClusterShareTheOreWithAnAirFuseToo() {
        for (String fitting : new String[] {null, "fit.air_fuse"}) {
            try (Stage s = with("fit.air_fuse")) {
                s.run.player().fit("wpn.mortar", fitting);
                s.run.player().pack(0, Loads.FROST);
                s.rank("up.oc_mortar");
                s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(31);
                shot(s.aim(100, -30), 0);
                assertEquals(3, s.run.projectiles().count());
                int cryo = 0;
                for (int i = 0; i < 3; i++) {
                    cryo += s.run.projectiles().spec(i).flight().hops();
                }
                assertTrue(cryo <= 16, "cryo " + cryo + " with " + fitting);
            }
        }
    }

    @Test
    void aThirdRodTakesThePlaceOfTheFirst() {
        try (Stage s = fenced()) {
            float first = s.run.projectiles().x(0);
            shot(s.ticks(80).aim(-50, 9), 20);
            assertEquals(2, s.run.projectiles().count());
            assertNotEquals(first, s.run.projectiles().x(0));
        }
    }

    @Test
    void fittedShotsRepeatWithEveryLoad() {
        for (FittingDef f : Fittings.ALL.all()) {
            long[] hashes = new long[2];
            for (int i = 0; i < 2; i++) {
                try (Stage s = with(f.id())) {
                    s.run.swarm().spawn("enm.lodeback", 250, FLOOR);
                    for (LoadDef l : Loads.ALL.all()) {
                        s.run.player().pack(0, l.id());
                        s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(31);
                        s.aim(60, 9).hold(PlayerInput.FIRE).ticks(120).hold(0).ticks(20);
                    }
                    hashes[i] = s.run.hash();
                }
            }
            assertEquals(hashes[0], hashes[1], f.id());
        }
    }

    /** Damage a second to one enemy, the trigger held and let go in turns. */
    private static float pulsed(int on, int off) {
        try (Stage s = with("fit.nozzle")) {
            s.run.swarm().spawn("enm.lodeback", 200, FLOOR);
            s.aim(60, 0);
            for (int t = 0; t < 120; t += on + off) {
                s.hold(PlayerInput.FIRE).ticks(on).hold(0).ticks(off);
            }
            return hurts(s).stream().map(GameEvent.EnemyHurt::amount).reduce(0f, Float::sum) / 2;
        }
    }

    @Test
    void clickingIsNotTheBestWayToUseTheNozzle() {
        assertTrue(pulsed(1, 5) < pulsed(13, 1), "clicks " + pulsed(1, 5) + ", poured " + pulsed(13, 1));
    }

    @Test
    void theAirFuseBreaksNothingSolidHoweverNear() {
        for (int mat : new int[] {Mat.LOAM, Mat.CLAY, Mat.STONE, Mat.COAL, Mat.BLASTSPAR}) {
            try (Stage s = with("fit.air_fuse")) {
                s.fill(HOME + 40, FLOOR - 40, HOME + 60, FLOOR, mat);
                s.ticks(5);
                int before = s.count(mat);
                for (int i = 0; i < 3; i++) {
                    shot(s.aim(60, 0), 70);
                }
                assertEquals(before, s.count(mat), "material " + mat);
            }
        }
    }

    @Test
    void aFittedMagazineIsShotToTheLastRoundAndComesBackPlain() {
        for (FittingDef f : Fittings.ALL.all()) {
            for (LoadDef l : Loads.ALL.all()) {
                if (!l.fits(f.weapon())) {
                    continue;
                }
                try (Stage s = with(f.id())) {
                    // Fire on the floor is not what is asked here.
                    s.run.player().pack(0, l.id());
                    s.aim(60, -30).hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(31);
                    assertEquals(l.id(), s.run.player().weapons().getFirst().load(), f.id());
                    s.hold(PlayerInput.FIRE);
                    int t = 0;
                    while (s.run.player().weapons().getFirst().load() != null && t++ < 1200) {
                        s.ticks(1);
                    }
                    assertTrue(t < 1200, f.id() + " never empties with " + l.id());
                    s.hold(0).ticks(240);
                    assertTrue(ammo(s) > 0, f.id());
                }
            }
        }
    }
}
