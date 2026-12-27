package io.worxbend.lodeember.core.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Fork;
import io.worxbend.lodeember.core.gen.Fork.Hazard;
import io.worxbend.lodeember.core.phys.Body;
import io.worxbend.lodeember.core.run.Expedition;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The short ways, walked and set off by hand. */
@ResourceLock("big-world")
class ForkTest {
    private static final int SEED = 5;

    private static Fork fork(Expedition run, int tier) {
        return run.layout().forks().stream().filter(f -> f.tier() == tier).findFirst().orElseThrow();
    }

    /** 1 if the way leads to the right. */
    private static int dir(Fork f) {
        return f.x()[0] < f.left() ? 1 : -1;
    }

    private static int count(CellWorld w, Fork f, int mat, int fromY, int toY) {
        int n = 0;
        for (int y = fromY; y < toY; y++) {
            for (int x = f.left(); x < f.left() + f.w(); x++) {
                n += w.mat(x, y) == mat ? 1 : 0;
            }
        }
        return n;
    }

    /** What a person does who has read the sign: walks on, takes a jump over the lava, and comes up behind the wall. */
    private static PlayerInput careful(Expedition run, Fork f) {
        Body b = run.player().body();
        int dir = dir(f);
        float along = (b.centerX() - f.left() - f.w() / 2f) * dir;
        int floor = f.top() + f.h() - Fork.PIT;
        boolean jump = switch (f.hazard()) {
            case LAVA -> Math.abs(along) < 74 && b.footY() > floor - 16;
            case WATER -> along > 38 && along < 80 && b.footY() > floor - 2;
            default -> false;
        };
        return new PlayerInput((dir > 0 ? PlayerInput.RIGHT : PlayerInput.LEFT) | (jump ? PlayerInput.JUMP : 0), b.centerX() + dir * 60,
                b.centerY());
    }

    @ParameterizedTest
    @CsvSource({"fork1,1,SAND", "fork2,2,OIL", "fork3,3,WATER", "fork4,4,LAVA", "fork_flooded,2,WATER"})
    void aCarefulPersonGetsThrough(String scenario, int tier, Hazard hazard) {
        try (Expedition run = Scenarios.all().get(scenario).start(SEED)) {
            Fork f = fork(run, tier);
            assertEquals(hazard, f.hazard());
            int ticks = 0;
            float end = dir(f) > 0 ? f.left() + f.w() + 6 : f.left() - 6;
            while ((end - run.player().body().centerX()) * dir(f) > 0 && ticks++ < 900) {
                run.tick(careful(run, f));
            }
            assertTrue(ticks < 900, "stuck at " + run.player().body().centerX() + ", " + run.player().body().footY());
            assertTrue(run.player().health() > 85, "unhurt: " + run.player().health());
        }
    }

    @Test
    void aShotBringsTheRoofDown() {
        try (Expedition run = Scenarios.all().get("fork1").start(SEED)) {
            Fork f = fork(run, 1);
            int floor = f.top() + f.h() - Fork.PIT;
            assertEquals(0, count(run.world(), f, Mat.SAND, floor - 30, floor));
            int x = f.left() + f.w() / 2;
            run.player().teleport(x, floor);
            for (int i = 0; i < 300; i++) {
                run.tick(new PlayerInput(i < 60 ? PlayerInput.FIRE : 0, x + 10, floor - 60));
            }
            assertTrue(count(run.world(), f, Mat.SAND, floor - 30, floor) > 150, "sand on the floor");
        }
    }

    @Test
    void aSparkInTheGasLightsTheOil() {
        try (Expedition run = Scenarios.all().get("fork2").start(SEED)) {
            Fork f = fork(run, 2);
            int floor = f.top() + f.h() - Fork.PIT;
            int before = count(run.world(), f, Mat.OIL, floor, floor + 20);
            assertTrue(before > 900 && count(run.world(), f, Mat.METHANE, f.top(), floor) > 1000);
            for (int i = 0; i < 900; i++) {
                run.tick(new PlayerInput(i < 60 ? PlayerInput.FIRE : 0, f.left() + f.w() / 2f, f.top()));
            }
            // Burnt out it is safe.
            assertTrue(count(run.world(), f, Mat.OIL, floor, floor + 20) < before / 10, "the trough burns");
            assertFalse(run.player().dead(), "at the mouth one lives");
        }
    }

    /** Nobody waits behind the lava: what runs on walls takes the ceiling, others jump, fly or do not mind. */
    @ParameterizedTest
    @ValueSource(strings = {"enm.skitterling", "enm.rimeback", "enm.magmaw", "enm.gasbag"})
    void aSwarmComesAcrossTheLava(String type) {
        try (Expedition run = Scenarios.all().get("fork4").start(SEED)) {
            Fork f = fork(run, 4);
            int far = dir(f) > 0 ? f.left() + f.w() - 14 : f.left() + 14;
            for (int i = 0; i < 4; i++) {
                run.swarm().spawn(type, far - i * 5 * dir(f), f.top() + f.h() - Fork.PIT);
            }
            int came = 0;
            for (int i = 0; i < 900 && came == 0; i++) {
                run.player().heal(100);
                run.tick(new PlayerInput(0, far, f.top()));
                for (EnemyView e : run.enemies()) {
                    came += e.type().equals(type) && Math.abs(e.body().centerX() - run.player().body().centerX()) < 40 ? 1 : 0;
                }
            }
            assertTrue(came > 0, "still on the other side");
        }
    }

    @Test
    void theBotTakesTheDryWay() {
        try (Expedition run = Scenarios.all().get("fork4").start(SEED)) {
            for (Fork f : run.layout().forks()) {
                int last = f.x().length - 1;
                Paths with = new Paths(run.world(), run.layout().forks());
                List<int[]> way = List.copyOf(with.find(f.x()[0], f.y()[0] + 8, f.x()[last], f.y()[last] + 8));
                assertFalse(way.isEmpty());
                assertTrue(way.stream().noneMatch(p -> f.inHall(p[0], p[1] - 4)), "through the hall of " + f.hazard());
            }
        }
    }
}
