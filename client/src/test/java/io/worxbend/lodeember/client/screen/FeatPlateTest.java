package io.worxbend.lodeember.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FeatPlateTest {
    /** Its time runs with the ticks: where frames are dropped it would else hang at the edge, half slid in. */
    @Test
    void thePlateGoesWhenItsTimeIsUpDrawnOrNot() {
        FeatPlate plate = new FeatPlate(null);
        plate.take("msg.joy.feat.dig");
        plate.tick(10, true);
        assertEquals(null, plate.shown(), "it waits while a banner is up");
        // It would ring for having waited, which needs a game.
        plate = new FeatPlate(null);
        plate.take("msg.joy.feat.dig");
        plate.tick(10, false);
        assertEquals("feat.dig", plate.shown());
        plate.tick(100, false);
        assertEquals("feat.dig", plate.shown());
        plate.tick(160, false);
        assertEquals(null, plate.shown());
    }
}
