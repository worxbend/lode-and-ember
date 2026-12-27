package io.worxbend.lodeember.core.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.Loot;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.phys.Yield;
import org.junit.jupiter.api.Test;

/** What two cards make together: game-design.md 13. */
class PairsTest {
    private static Stage stage(String... cards) {
        Stage s = new Stage();
        s.run.director().mode(Director.Mode.OFF);
        for (String card : cards) {
            s.rank(card);
        }
        return s;
    }

    private static EnemyView foe(Stage s, String type, int x) {
        int id = s.run.swarm().spawn(type, x, Stage.FLOOR);
        return s.run.enemies().stream().filter(e -> e.id() == id).findFirst().orElseThrow();
    }

    private static void touch(Stage s, EnemyView e, int status) {
        s.run.targets().damage(e.id(), new Damage(0, Damage.Kind.BULLET, TargetGroup.PLAYER, 0, 0, status, 0));
    }

    /** Fire ends a chill at once, so the burst has to know what was there before; and the other way round. */
    @Test
    void steamBurstsWhicheverComesFirst() {
        for (int first : new int[] {Status.CHILLED, Status.BURNING}) {
            int second = first == Status.CHILLED ? Status.BURNING : Status.CHILLED;
            for (boolean owned : new boolean[] {false, true}) {
                try (Stage s = owned ? stage("up.steam_burst") : stage()) {
                    EnemyView e = foe(s, "enm.lodeback", 260);
                    EnemyView near = foe(s, "enm.borer", 280);
                    touch(s, e, first);
                    touch(s, e, second);
                    assertEquals(owned, (e.status() & (Status.CHILLED | Status.BURNING)) == 0, "both end");
                    s.ticks(1);
                    assertEquals(owned, near.health01() < 1);
                    assertEquals(owned ? 1 : 0, s.cues("vfx.steam_burst"));
                    assertEquals(owned, s.count(Mat.STEAM) > 5);
                }
            }
        }
    }

    @Test
    void steamBurstsAtMostThreeTimesASecond() {
        try (Stage s = stage("up.steam_burst")) {
            EnemyView e = foe(s, "enm.lodeback", 260);
            for (int i = 0; i < 60; i++) {
                touch(s, e, i % 2 == 0 ? Status.CHILLED : Status.BURNING);
                s.ticks(1);
            }
            long n = s.cues("vfx.steam_burst");
            assertTrue(n >= 2 && n <= 4, "bursts " + n);
        }
    }

    /** Being bitten in a pocket of gas must not blow the player up. */
    @Test
    void theStonesOfTheShieldStrikeNoSparks() {
        try (Stage s = stage("up.rock_shield", "up.quarryman")) {
            s.fill(165, 290, 460, 320, Mat.LOAM);
            s.aim(40, 0).hold(PlayerInput.DRILL | PlayerInput.RIGHT).ticks(500);
            s.hold(0).ticks(1);
            int x = (int) s.body().centerX();
            s.fill(x - 40, 292, x + 40, Stage.FLOOR, Mat.METHANE);
            s.run.player().damage(TargetGroup.PLAYER, Damage.of(s.run.player().barrier() + 1, Damage.Kind.MELEE, TargetGroup.NONE));
            assertTrue(s.run.projectiles().count() >= Vitals.STONES);
            for (int i = 0; i < 30; i++) {
                s.ticks(1);
                assertEquals(0, s.count(Mat.FIRE), "tick " + i);
            }
        }
    }

    /** The pair may not take away what cold does alone. */
    @Test
    void steamBurstLeavesTheCrustBroken() {
        for (boolean owned : new boolean[] {false, true}) {
            try (Stage s = owned ? stage("up.steam_burst") : stage()) {
                int id = ((io.worxbend.lodeember.core.enemy.Swarm) s.run.swarm()).spawnCoated("SLAGGED", 260, Stage.FLOOR);
                EnemyView e = s.run.enemies().stream().filter(o -> o.id() == id).findFirst().orElseThrow();
                touch(s, e, Status.BURNING);
                assertEquals(3, e.variant());
                touch(s, e, Status.CHILLED);
                assertEquals(6, e.variant(), "owned " + owned);
            }
        }
    }

    @Test
    void liveWaterShocksThePoolButNotItsOwner() {
        for (boolean owned : new boolean[] {false, true}) {
            try (Stage s = owned ? stage("up.conductor", "up.live_water") : stage("up.conductor")) {
                s.fill(120, 316, 300, 320, Mat.WATER);
                EnemyView victim = foe(s, "enm.skitterling", 180);
                EnemyView far = foe(s, "enm.rimeback", 262);
                float before = s.run.player().health();
                s.run.targets().damage(victim.id(), Damage.of(100, Damage.Kind.BULLET, TargetGroup.PLAYER));
                s.ticks(1);
                assertEquals(owned, far.health01() < 1);
                assertEquals(before, s.run.player().health());
            }
        }
    }

    @Test
    void theBreakingShieldFliesOff() {
        for (boolean owned : new boolean[] {false, true}) {
            try (Stage s = owned ? stage("up.rock_shield", "up.quarryman") : stage("up.rock_shield")) {
                s.fill(165, 290, 460, 320, Mat.LOAM);
                s.aim(40, 0).hold(PlayerInput.DRILL | PlayerInput.RIGHT).ticks(500);
                assertTrue(s.run.player().barrier() >= Vitals.STONES_FROM, "shield " + s.run.player().barrier());
                s.hold(0).ticks(1);
                int shots = s.run.projectiles().count();
                s.run.player().damage(TargetGroup.PLAYER, Damage.of(s.run.player().barrier() + 1, Damage.Kind.MELEE, TargetGroup.NONE));
                assertEquals(owned ? Vitals.STONES : 0, s.run.projectiles().count() - shots);
                s.ticks(60);
                s.run.player().damage(TargetGroup.PLAYER, Damage.of(1, Damage.Kind.MELEE, TargetGroup.NONE));
                assertEquals(0, s.run.projectiles().count(), "no shield, no stones");
            }
        }
    }

    @Test
    void flamesRefuelInsteadOfHurting() {
        for (boolean owned : new boolean[] {false, true}) {
            try (Stage s = owned ? stage("up.scorched_soles") : stage()) {
                s.hold(PlayerInput.JUMP).ticks(70);
                s.hold(0);
                float fuel = s.run.player().fuel();
                float health = s.run.player().health();
                for (int i = 0; i < 40; i++) {
                    int x = (int) s.body().x;
                    int y = (int) s.body().footY();
                    s.fill(x - 1, y - 6, x + 9, y, Mat.FIRE);
                    s.ticks(1);
                }
                assertEquals(owned, s.run.player().health() == health);
                assertTrue(!owned || s.run.player().fuel() > fuel);
            }
        }
    }

    @Test
    void blastedOreGivesBackACharge() {
        for (boolean owned : new boolean[] {false, true}) {
            try (Stage s = owned ? stage("up.deep_charge") : stage()) {
                s.run.player().equip(2, "tool.satchel");
                s.aim(60, -60).hold(PlayerInput.UTILITY).ticks(1);
                s.hold(0).ticks(1);
                int left = s.run.player().utilityAmount();
                Yield y = new Yield();
                y.cells[Mat.IRON] = 20 * io.worxbend.lodeember.core.meta.Resources.CELLS_PER_UNIT;
                s.ctx.loot().mined(y, Loot.Method.DRILLED, 400, 300);
                assertEquals(left, s.run.player().utilityAmount(), "drilled ore counts for nothing");
                y.cells[Mat.IRON] *= 2;
                s.ctx.loot().mined(y, Loot.Method.BLASTED, 400, 300);
                assertEquals(owned, s.run.player().utilityAmount() > left);
            }
        }
    }

    @Test
    void theSprayerHurtsTheNearestMostAndLightsAll() {
        try (Stage s = stage()) {
            s.run.player().equip(0, "wpn.flamer");
            EnemyView[] row = new EnemyView[5];
            for (int i = 0; i < row.length; i++) {
                row[i] = foe(s, "enm.borer", 172 + i * 12);
            }
            s.aim(100, 3).hold(PlayerInput.FIRE).ticks(2);
            assertTrue(row[0].health01() < row[4].health01());
            for (EnemyView e : row) {
                assertFalse((e.status() & Status.BURNING) == 0);
            }
        }
    }

    @Test
    void theSixthRivetBitesDeeper() {
        try (Stage s = stage()) {
            EnemyView e = foe(s, "enm.lodeback", 240);
            s.aim(100, 0).hold(PlayerInput.FIRE);
            float first = 0;
            float last = 0;
            for (int i = 0; i < 200 && e.rivets() < 8; i++) {
                s.events.clear();
                int had = e.rivets();
                float health = e.health01();
                s.ticks(1);
                if (e.rivets() > had) {
                    first = had == 0 ? health - e.health01() : first;
                    last = health - e.health01();
                }
            }
            assertEquals(1.5f, last / first, 0.1f);
        }
    }
}
