package io.worxbend.lodeember.core.enemy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Variants.Variant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** What the layers dress their skitterlings in: game-design.md 8.1. */
class CoatTest {
    private static Cave cave() {
        Cave c = new Cave();
        c.director.mode(Director.Mode.OFF);
        return c;
    }

    private static Enemy wearing(Cave c, Coat coat, int x) {
        return c.swarm.enemy(c.swarm.spawnCoated(coat.name(), x, Cave.FLOOR));
    }

    private static void touch(Cave c, Enemy e, int status) {
        c.swarm.damage(e.id(), new Damage(0, Damage.Kind.COLD, TargetGroup.PLAYER, 0, 0, status, 0));
    }

    /** Looks worn by those that come by themselves. */
    private static Set<Integer> arriving(RunSpec spec, boolean siege) {
        Set<Integer> looks = new TreeSet<>();
        try (Cave c = new Cave(spec, Mat.STONE, List.of())) {
            c.director.mode(Director.Mode.OFF);
            for (int i = 0; i < 40; i++) {
                c.swarm.mode(siege, false);
                Enemy e = c.swarm.arrive("enm.skitterling", 1);
                if (e != null) {
                    looks.add(e.variant());
                }
            }
        }
        return looks;
    }

    @Test
    void everyLayerButTheFirstDressesSomeOfThem() {
        for (int tier = 1; tier <= 4; tier++) {
            RunSpec spec = new RunSpec(5, "msn.haul", tier, "res.iron", 60, 1, false);
            Set<Integer> expected = tier == 1 ? Set.of(0) : Set.of(0, Coat.of(tier, Variant.PLAIN).ordinal());
            assertEquals(expected, arriving(spec, false), "layer " + tier);
            assertEquals(Set.of(0), arriving(new RunSpec(5, "msn.haul", tier, "res.iron", 60, 1, true), false), "first expedition");
        }
        assertEquals(Coat.GASSED, Coat.of(2, Variant.BLACKDAMP));
        assertEquals(Coat.FINNED, Coat.of(3, Variant.DROWNED));
    }

    @Test
    void theTarredSpillOilAndThrowFireIfTheyDieBurning() {
        for (boolean burning : new boolean[] {false, true}) {
            try (Cave c = cave()) {
                Enemy e = wearing(c, Coat.TARRED, 600);
                if (burning) {
                    touch(c, e, Status.BURNING);
                    c.ticks(2);
                }
                c.hit(e, 100, Damage.Kind.BULLET);
                int flames = 0;
                int oil = 0;
                for (int i = 0; i < 90; i++) {
                    c.tick();
                    oil = Math.max(oil, c.count(Mat.OIL));
                    flames = Math.max(flames, c.count(Mat.FIRE));
                }
                assertTrue(oil <= 8, "a kill leaves a little: " + oil);
                assertTrue(burning ? flames > 0 : oil >= 6 && flames == 0, "burning " + burning + ": oil " + oil + ", fire " + flames);
            }
        }
    }

    @Test
    void tarBurnsTwiceAsHot() {
        float[] left = new float[2];
        for (int i = 0; i < 2; i++) {
            try (Cave c = cave()) {
                Enemy e = wearing(c, i == 0 ? Coat.NONE : Coat.TARRED, 700);
                touch(c, e, Status.BURNING);
                c.ticks(60);
                left[i] = e.maxHealth - e.health;
            }
        }
        assertEquals(2, left[1] / left[0], 0.2f);
    }

    @Test
    void theRimedChillWhoStandsNearAndFreezeWater() {
        try (Cave c = cave()) {
            c.fill(560, Cave.FLOOR, 100, 12, Mat.WATER);
            Enemy far = wearing(c, Coat.NONE, 520);
            Enemy e = wearing(c, Coat.RIMED, 600);
            Enemy friend = wearing(c, Coat.NONE, 610);
            assertTrue(e.maxHealth > friend.maxHealth);
            c.hit(e, 100, Damage.Kind.BULLET);
            assertTrue(friend.effects.has(Status.CHILLED));
            assertFalse(far.effects.has(Status.CHILLED));
            assertFalse((c.run.player().status() & Status.CHILLED) != 0);
            int ice = c.count(Mat.ICE);
            assertTrue(ice > 20 && ice <= 100, "ice " + ice);
            float health = c.run.player().health();
            Enemy close = c.swarm.enemy(c.swarm.spawnCoated("RIMED", (int) c.prey().centerX() + 12, Cave.FLOOR));
            c.hit(close, 100, Damage.Kind.BULLET);
            assertTrue((c.run.player().status() & Status.CHILLED) != 0, "the player too");
            assertEquals(health, c.run.player().health(), "without a blow");
        }
    }

    @Test
    void aCrustHoldsUntilWaterColdOrABlastBreaksIt() {
        for (int way = 0; way < 4; way++) {
            try (Cave c = cave()) {
                Enemy e = wearing(c, Coat.SLAGGED, 700);
                assertEquals(3, e.variant());
                c.hit(e, 2, Damage.Kind.BULLET);
                assertEquals(2 * Skitterling.CRUST, e.maxHealth - e.health, 0.01f);
                switch (way) {
                    case 0 -> touch(c, e, Status.WET);
                    case 1 -> touch(c, e, Status.CHILLED);
                    case 2 -> c.hit(e, 1, Damage.Kind.BLAST);
                    default -> { }
                }
                float before = e.health;
                c.hit(e, 2, Damage.Kind.BULLET);
                assertEquals(way < 3 ? 2 * Skitterling.BARE : 2 * Skitterling.CRUST, before - e.health, 0.01f, "way " + way);
                assertEquals(way < 3 ? Coat.BARE : 3, e.variant());
                c.safeTicks(500);
                assertTrue(e.gone || e.variant() == 3, "it sets again");
            }
        }
    }

    @Test
    void theGassedLeaveGasAndTheFinnedSwimFast() {
        try (Cave c = cave()) {
            Enemy e = wearing(c, Coat.GASSED, 600);
            c.hit(e, 100, Damage.Kind.BULLET);
            assertEquals(8, c.count(Mat.METHANE));
        }
        float[] far = new float[2];
        for (int i = 0; i < 2; i++) {
            try (Cave c = cave()) {
                c.fill(Cave.LEFT, 480, Cave.RIGHT - Cave.LEFT, Cave.FLOOR - 480, Mat.WATER);
                Enemy e = c.swarm.enemy(c.swarm.spawnCoated(i == 0 ? "NONE" : "FINNED", 700, 520));
                c.ticks(90);
                far[i] = 700 - e.body.centerX();
            }
        }
        assertTrue(far[1] > 1.3f * far[0], far[0] + " and " + far[1]);
    }

    @Test
    void eachCoatIsIntroducedOnceAndAMassacreLeavesLittle() {
        try (Cave c = cave()) {
            for (int i = 0; i < 40; i++) {
                wearing(c, Coat.TARRED, 380 + i * 8);
            }
            c.ticks(30);
            int[] told = {0};
            c.run.drain(ev -> told[0] += ev instanceof GameEvent.Notice n && n.id().equals("msg.coat_tarred") ? 1 : 0);
            assertEquals(1, told[0]);
            int left = 0;
            for (int i = 0; i < 100; i++) {
                left += c.swarm.coatCells(8);
            }
            assertEquals(200, left, "all of one tick together");
        }
    }

    @Test
    void theHashKnowsTheCoat() {
        long[] hash = new long[2];
        for (int i = 0; i < 2; i++) {
            try (Cave c = cave()) {
                wearing(c, i == 0 ? Coat.TARRED : Coat.GASSED, 600);
                hash[i] = c.run.hash();
            }
        }
        assertTrue(hash[0] != hash[1]);
    }

    @Test
    void theSixthRivetBitesDeeper() {
        try (Cave c = cave()) {
            Enemy e = c.spawn("enm.lodeback", 600, Cave.FLOOR);
            for (int i = 0; i < 5; i++) {
                assertEquals(i, c.swarm.pin(e.id()));
            }
            assertEquals(5, e.rivets());
        }
    }

    @Test
    void rivetsMeltOnTheMotherFurnace() {
        try (Cave c = cave()) {
            Enemy e = c.spawn("boss.mother_furnace", 600, Cave.FLOOR);
            for (int i = 0; i < 8; i++) {
                assertEquals(0, c.swarm.pin(e.id()));
            }
            assertEquals(0, e.rivets());
        }
    }
}
