package io.worxbend.lodeember.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.Input.Keys;
import io.worxbend.lodeember.client.audio.AudioOut;
import io.worxbend.lodeember.client.input.Bindings;
import io.worxbend.lodeember.client.input.InputState;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ButtonsTest {
    private final Buttons buttons = new Buttons(AudioOut.silent());
    private final InputState in = new InputState(new Bindings());
    private final List<String> chosen = new ArrayList<>();
    private Runnable layout;

    private void add(String id, int x, int y) {
        buttons.add(id, x, y, 40, 12, () -> chosen.add(id));
    }

    private void tick() {
        buttons.begin();
        layout.run();
        buttons.tick(in);
        in.endTick();
    }

    private String press(int key) {
        in.keyDown(key);
        in.keyUp(key);
        tick();
        return buttons.focus();
    }

    @Test
    void arrowsFollowTheLayoutAndGoAround() {
        layout = () -> {
            add("a", 0, 0);
            add("b", 0, 20);
            add("c", 100, 0);
            add("d", 100, 22);
        };
        tick();
        assertEquals("a", buttons.focus());
        assertEquals("b", press(Keys.DOWN));
        assertEquals("d", press(Keys.RIGHT));
        assertEquals("c", press(Keys.UP));
        assertEquals("a", press(Keys.LEFT));
        assertEquals("b", press(Keys.UP), "from the top to the bottom");
        press(Keys.ENTER);
        assertEquals(List.of("b"), chosen);
    }

    @Test
    void everyButtonOfAMenuCanBeReached() {
        layout = () -> {
            for (int i = 0; i < 12; i++) {
                add("row" + i, 10, i * 16);
            }
        };
        tick();
        for (int i = 1; i < 12; i++) {
            assertEquals("row" + i, press(Keys.DOWN));
        }
    }

    @Test
    void whatScrollsIsWalkedToItsEndBeforeTheFocusLeavesIt() {
        layout = () -> {
            buttons.scroll(0, 0, 200, 40, 100);
            add("pocket", 0, 0);
            add("plain", 0, 60);
            buttons.still();
            add("back", 0, 44);
        };
        tick();
        assertEquals("plain", press(Keys.DOWN));
        assertEquals("back", press(Keys.DOWN));
    }

    @Test
    void sidewaysStaysInTheRow() {
        layout = () -> {
            add("plain", 0, 0);
            buttons.add("part", 44, 0, 120, 12, () -> { });
            buttons.add("row", 0, 14, 164, 12, () -> { });
        };
        tick();
        assertEquals("part", press(Keys.RIGHT));
        assertEquals("plain", press(Keys.LEFT));
        assertEquals("row", press(Keys.DOWN));
    }

    @Test
    void theMouseTakesTheFocusOnlyWhenItMoves() {
        layout = () -> {
            add("a", 0, 0);
            add("b", 0, 20);
        };
        in.point(5, 25);
        tick();
        assertEquals("a", buttons.focus(), "it was there before the menu");
        in.point(6, 25);
        tick();
        assertEquals("b", buttons.focus());
        assertEquals("a", press(Keys.UP), "the keyboard is not pulled back");
        in.keyDown(Bindings.mouse(0));
        tick();
        assertEquals(List.of(), chosen, "a click acts on what is under the pointer and lit, nothing else");
        in.keyUp(Bindings.mouse(0));
        in.point(7, 25);
        in.keyDown(Bindings.mouse(0));
        tick();
        assertEquals(List.of("b"), chosen);
    }

    @Test
    void payingTakesAHoldAndHappensOnce() {
        layout = () -> buttons.add("pay", 0, 0, 40, 12, () -> chosen.add("pay")).hold(24);
        tick();
        in.keyDown(Keys.E);
        for (int i = 0; i < 23; i++) {
            tick();
        }
        assertEquals(List.of(), chosen);
        for (int i = 0; i < 80; i++) {
            tick();
        }
        assertEquals(1, chosen.size(), "holding on does not buy the next level too");
        in.keyUp(Keys.E);
        tick();
        in.keyDown(Keys.E);
        for (int i = 0; i < 24; i++) {
            tick();
        }
        assertEquals(2, chosen.size());
    }

    @Test
    void theInteractKeyChoosesButNotWithThePressThatOpenedThePanel() {
        buttons.withInteract();
        layout = () -> buttons.add("a", 0, 0, 40, 12, () -> chosen.add("a"));
        in.keyDown(Keys.E);
        tick();
        tick();
        assertEquals(List.of(), chosen);
        in.keyUp(Keys.E);
        tick();
        press(Keys.E);
        assertEquals(List.of("a"), chosen);
    }

    /** On the summary the press that has just bought something would leave the page. */
    @Test
    void elsewhereTheInteractKeyOnlyHolds() {
        layout = () -> buttons.add("a", 0, 0, 40, 12, () -> chosen.add("a"));
        tick();
        press(Keys.E);
        assertEquals(List.of(), chosen);
    }

    @Test
    void whatCannotBeDoneDoesNothing() {
        layout = () -> buttons.add("no", 0, 0, 40, 12, () -> chosen.add("no")).enabled(false);
        tick();
        press(Keys.ENTER);
        assertEquals(List.of(), chosen);
    }

    @Test
    void theFocusScrollsIntoViewAndTheEndsShowEverything() {
        layout = () -> {
            buttons.scroll(0, 50, 60, 40, 0);
            buttons.note(0, 0, 40, 12, null);
            for (int i = 0; i < 9; i++) {
                add("row" + i, 0, 14 + i * 14);
            }
            buttons.note(0, 14 + 9 * 14, 40, 12, null);
        };
        tick();
        for (int i = 0; i < 8; i++) {
            press(Keys.DOWN);
            int top = 14 + (i + 1) * 14 - buttons.offset();
            assertTrue(top >= 0 && top + 12 <= 40, "row " + (i + 1) + " at " + top);
        }
        tick();
        assertEquals(14 + 9 * 14 + 14 - 40, buttons.offset(), "the note below the last button is in view");
        for (int i = 0; i < 8; i++) {
            press(Keys.UP);
        }
        assertEquals(0, buttons.offset());
    }

    /** As in the Forge: a wide button, a small one on the left, a small one on the right. */
    @Test
    void noRowOfAListIsSkippedOnTheWayUp() {
        layout = () -> {
            buttons.scroll(0, 0, 220, 200, 0);
            buttons.add("wide", 0, 0, 200, 16, () -> { });
            buttons.add("left", 0, 40, 64, 18, () -> { });
            buttons.add("right", 180, 75, 16, 11, () -> { });
            buttons.add("under", 60, 97, 130, 18, () -> { });
        };
        tick();
        buttons.focus("under");
        for (String next : List.of("right", "left", "wide")) {
            press(Keys.UP);
            assertEquals(next, buttons.focus());
        }
        press(Keys.DOWN);
        assertEquals("left", buttons.focus());
        press(Keys.DOWN);
        assertEquals("right", buttons.focus());
    }

    @Test
    void theFocusMovesToANeighbourWhenItsButtonIsGone() {
        boolean[] gone = {false};
        layout = () -> {
            add("a", 0, 0);
            if (!gone[0]) {
                add("b", 0, 20);
            }
            add("c", 0, 40);
        };
        tick();
        press(Keys.DOWN);
        gone[0] = true;
        tick();
        assertEquals("c", buttons.focus());
    }
}
