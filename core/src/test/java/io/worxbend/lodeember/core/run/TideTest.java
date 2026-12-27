package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The lava drives, and only catches somebody who stops. */
@ResourceLock("big-world")
class TideTest {
    /** Slower than the slowest steady climb that {@code ClimbBench} found with the starting tank. */
    private static final float SLOW_CLIMB = 8;

    /** Lifts the player at a steady pace for so long, with shards on the back, and returns the least distance to the lava. */
    private static float climb(float pace, int seconds) {
        try (Expedition run = Scenario.named("tide", "").withSpec(new RunSpec(5, "msn.haul", 4, "res.gold", 40, 1, false)).start(5)) {
            Place gate = run.layout().places(Place.Type.GATE).stream().filter(g -> g.tier() == 4).findFirst().orElseThrow();
            run.player().teleport(gate.x(), gate.y());
            Tide tide = run.phases().tide();
            tide.start();
            tide.wanted(3);
            float foot = gate.y();
            float least = Float.MAX_VALUE;
            // Down to it first: what is asked is what happens once it is close.
            while (tide.y() - foot > Tide.CLOSE + 20) {
                tide.tick();
            }
            for (int t = 0; t < seconds * 60; t++) {
                foot -= pace / 60;
                run.player().body().y = foot - run.player().body().h;
                tide.tick();
                least = Math.min(least, tide.y() - foot);
            }
            return least;
        }
    }

    @Test
    void aSteadyClimbIsNeverCaughtNotEvenWithThreeShards() {
        assertTrue(climb(SLOW_CLIMB, 240) > Tide.CLOSE - 20);
    }

    @Test
    void halfAMinuteOnTheSpotIsForgiven() {
        assertTrue(climb(0, 30) > 0);
    }

    @Test
    void butWhoStopsIsCaught() {
        assertFalse(climb(0, 90) > 0);
    }
}
