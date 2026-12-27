package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.scenario.Scenarios;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The ice over the arena of the Mother Furnace is pointed at while it would help. */
class QueenIceTest {
    private static Expedition arena() {
        return Scenarios.all().get("arena").start(1);
    }

    private static void step(Expedition run, PlayerInput input) {
        run.player().heal(100);
        run.player().shield(1);
        run.tick(input);
    }

    private static Marker ice(Expedition run) {
        return run.markers().stream().filter(m -> m.type().equals("ice")).findFirst().orElse(null);
    }

    private static int variant(Expedition run) {
        return run.enemies().stream().filter(e -> e.type().equals(QueenContract.BOSS)).mapToInt(EnemyView::variant).findFirst().orElse(-1);
    }

    private static int cells(Expedition run, int x, int low) {
        return cells(run, x, low, 20);
    }

    private static int cells(Expedition run, int x, int low, int high) {
        int n = 0;
        for (int y = low - high; y <= low; y++) {
            for (int dx = -17; dx < 17; dx++) {
                n += run.world().mat(x + dx, y) == Mat.ICE ? 1 : 0;
            }
        }
        return n;
    }

    @Test
    void theNearestIceIsMarkedForAWhileAndAgainAfterSheVented() {
        try (Expedition run = arena()) {
            List<String> told = new ArrayList<>();
            run.events().on(GameEvent.Notice.class, n -> told.add(n.id()));
            Place place = run.layout().places(Place.Type.BOSS_ARENA).getFirst();
            int first = 0;
            int after = 0;
            boolean vented = false;
            // Her own slag may crack a block meanwhile, and a quenched queen needs no pointing at ice.
            for (int i = 0; i < 60 * 100 && after < 60; i++) {
                step(run, PlayerInput.NONE);
                Marker m = ice(run);
                vented |= variant(run) == 2;
                if (m != null) {
                    assertEquals(0, variant(run), "only while her plates are hot");
                    assertTrue(Math.abs(m.x() - run.player().body().centerX()) <= 30 || Math.abs(m.x() - place.x()) >= 130, "the nearest");
                    first += vented ? 0 : 1;
                    after += vented ? 1 : 0;
                }
            }
            assertEquals(QueenContract.POINT * 60, first, 3);
            assertEquals(60, after);
            assertEquals(2, told.stream().filter("msg.ice_above"::equals).count());
        }
    }

    /** The words promise it: "shoot it down on her". With the first rifle, from the floor. */
    @Test
    void aBlockThatIsShotComesDownAsWaterAndQuenchesHer() {
        try (Expedition run = arena()) {
            while (ice(run) == null) {
                step(run, PlayerInput.NONE);
            }
            Marker m = ice(run);
            int x = m.x();
            int low = m.y();
            int before = cells(run, x, low);
            int floor = run.layout().places(Place.Type.BOSS_ARENA).getFirst().y();
            int ticks = 0;
            while (ticks++ < 60 * 10 && cells(run, x, low) > before / 4) {
                run.player().teleport(x, floor);
                step(run, new PlayerInput(PlayerInput.FIRE, x, low));
            }
            assertTrue(cells(run, x, low) <= before / 4, cells(run, x, low) + " of " + before);
            boolean cracked = false;
            for (int i = 0; i < 60 * 6 && !cracked; i++) {
                run.player().teleport(x, floor);
                step(run, PlayerInput.NONE);
                cracked = variant(run) == 1;
            }
            assertTrue(cracked, "she follows the player and gets wet");
        }
    }

    /** Her stomps shook it down within seconds, often all over her, before anybody had aimed at it. */
    @Test
    void sheDoesNotBringTheIceDownByStomping() {
        try (Expedition run = arena()) {
            Place place = run.layout().places(Place.Type.BOSS_ARENA).getFirst();
            int stones = 0;
            for (int i = 0; i < 60 * 14; i++) {
                run.player().teleport(place.x() + 55, place.y());
                step(run, PlayerInput.NONE);
                stones += run.enemies().stream().anyMatch(e -> e.type().equals(QueenContract.BOSS) && e.anim().equals("stomp")) ? 1 : 0;
            }
            assertTrue(stones > 0, "she has stomped");
            for (int block = 0; block < 6; block++) {
                int x = place.x() - 135 + block * 54;
                assertTrue(cells(run, x, place.y() - place.h() + 40, 100) > 400, "block " + block);
            }
        }
    }

    @Test
    void noMarkWithoutIce() {
        try (Expedition run = arena()) {
            Place place = run.layout().places(Place.Type.BOSS_ARENA).getFirst();
            for (int y = place.y() - 260; y < place.y() - 60; y++) {
                for (int x = place.x() - 170; x < place.x() + 170; x++) {
                    if (run.world().mat(x, y) == Mat.ICE) {
                        run.world().put(x, y, Mat.BASALT);
                    }
                }
            }
            for (int i = 0; i < 300; i++) {
                step(run, PlayerInput.NONE);
                assertEquals(null, ice(run));
            }
            assertTrue(variant(run) >= 0, "she is there");
        }
    }
}
