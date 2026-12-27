package io.worxbend.lodeember.client.input;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.Input.Buttons;
import com.badlogic.gdx.Input.Keys;
import io.worxbend.lodeember.client.app.Navigator;
import io.worxbend.lodeember.client.app.Screen;
import io.worxbend.lodeember.client.app.Settings;
import io.worxbend.lodeember.client.gfx.Canvas;
import io.worxbend.lodeember.core.api.PlayerInput;
import java.util.List;
import java.util.Map;
import io.worxbend.lodeember.core.api.RunView;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

class BindingsTest {
    private final Bindings bindings = new Bindings();
    private final Settings settings = new Settings();
    private final InputState in = new InputState(bindings);

    BindingsTest() {
        in.obey(settings);
    }

    private void tap(int code) {
        in.keyDown(code);
        in.keyUp(code);
    }

    private boolean next(int button) {
        return next(button, false);
    }

    private boolean next(int button, boolean standing) {
        boolean on = in.toPlayer(0, 0, standing, true).is(button);
        in.endTick();
        return on;
    }

    @Test
    void nothingClashesOutOfTheBox() {
        for (Action a : Action.values()) {
            assertEquals(List.of(), bindings.conflicts(a), a.name());
        }
    }

    @Test
    void clashesAreShownAndNotPrevented() {
        bindings.set(Action.RELOAD, 1, Keys.E);
        assertEquals(List.of(Action.INTERACT), bindings.conflicts(Action.RELOAD));
        assertEquals(List.of(Action.RELOAD), bindings.conflicts(Action.INTERACT));
        in.keyDown(Keys.E);
        assertTrue(in.pressed(Action.RELOAD) && in.pressed(Action.INTERACT));
        bindings.reset();
        assertEquals(List.of(), bindings.conflicts(Action.RELOAD));
    }

    @Test
    void mouseButtonsAndTwoKeysPerActionSurviveSaving() {
        bindings.set(Action.JUMP, 0, Bindings.mouse(Buttons.BACK));
        bindings.set(Action.JUMP, 1, Keys.W);
        Bindings other = new Bindings();
        other.fromNames(bindings.toNames());
        for (Action a : Action.values()) {
            assertArrayEquals(bindings.codes(a), other.codes(a), a.name());
        }
    }

    @Test
    void namesNobodyKnowsKeepTheDefault() {
        bindings.fromNames(Map.of("JUMP", List.of("NoSuchKey"), "DANCE", List.of("A")));
        assertArrayEquals(new Bindings().codes(Action.JUMP), bindings.codes(Action.JUMP));
    }

    @Test
    void anOldKeyFileGivesTheNewActionAKeyThatIsFree() {
        Bindings old = new Bindings();
        old.bind(Action.JUMP, Keys.C, Keys.X);
        Map<String, List<String>> file = new java.util.HashMap<>(old.toNames());
        file.remove("LOAD");
        bindings.fromNames(file);
        assertArrayEquals(new int[] {Keys.V}, bindings.codes(Action.LOAD));
        assertEquals(List.of(), bindings.conflicts(Action.LOAD));
        tap(Keys.V);
        assertTrue(next(PlayerInput.LOAD));
        assertFalse(next(PlayerInput.LOAD), "a press, not a hold");
    }

    @Test
    void theLastBindingOfAnActionStays() {
        assertFalse(bindings.clear(Action.FIRE, 0));
        bindings.set(Action.FIRE, 1, Keys.X);
        assertTrue(bindings.clear(Action.FIRE, 0));
        assertArrayEquals(new int[] {Keys.X}, bindings.codes(Action.FIRE));
    }

    @Test
    void menusStayUsableWhateverIsBound() {
        for (Action a : List.of(Action.CONFIRM, Action.PAUSE, Action.MENU_UP)) {
            bindings.bind(a, Keys.F5);
        }
        tap(Keys.ENTER);
        tap(Keys.ESCAPE);
        tap(Keys.UP);
        assertTrue(in.pressed(Action.CONFIRM) && in.pressed(Action.PAUSE) && in.pressed(Action.MENU_UP));
    }

    @Test
    void aToggledDrillStaysOnUntilTheNextPress() {
        settings.drill = Settings.Press.TOGGLE;
        int drill = bindings.codes(Action.DRILL)[0];
        tap(drill);
        assertTrue(next(PlayerInput.DRILL) && next(PlayerInput.DRILL) && next(PlayerInput.DRILL));
        tap(drill);
        assertFalse(next(PlayerInput.DRILL) || next(PlayerInput.DRILL));
    }

    @Test
    void aToggledJetpackEndsOnTheGround() {
        settings.jetpack = Settings.Press.TOGGLE;
        tap(Keys.SPACE);
        assertTrue(next(PlayerInput.JUMP, true), "the press itself jumps");
        assertTrue(next(PlayerInput.JUMP) && next(PlayerInput.JUMP));
        assertFalse(next(PlayerInput.JUMP, true));
        assertFalse(next(PlayerInput.JUMP));
    }

    @Test
    void buildingNeverLeavesAToggleOn() {
        settings.fire = Settings.Press.TOGGLE;
        settings.drill = Settings.Press.TOGGLE;
        settings.jetpack = Settings.Press.TOGGLE;
        int fire = bindings.codes(Action.FIRE)[0];
        int drill = bindings.codes(Action.DRILL)[0];
        tap(fire);
        assertTrue(next(PlayerInput.FIRE), "on before building starts");
        for (int i = 0; i < 3; i++) {
            tap(fire);
            tap(drill);
            PlayerInput building = in.toPlayer(0, 0, false, false);
            in.endTick();
            assertFalse(building.is(PlayerInput.FIRE) || building.is(PlayerInput.DRILL));
        }
        tap(Keys.SPACE);
        assertTrue(in.toPlayer(0, 0, false, false).is(PlayerInput.JUMP));
        in.endTick();
        assertTrue(in.toPlayer(0, 0, false, false).is(PlayerInput.JUMP), "flying goes on while building");
        PlayerInput after = in.toPlayer(0, 0, false, true);
        assertFalse(after.is(PlayerInput.FIRE) || after.is(PlayerInput.DRILL));
    }

    @Test
    void whatClosedAMenuDoesNotActInTheGame() {
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        in.keyDown(Keys.D);
        in.spend();
        PlayerInput now = in.toPlayer(0, 0);
        assertFalse(now.is(PlayerInput.FIRE), "still the click on the button");
        assertTrue(now.is(PlayerInput.RIGHT), "walking goes on");
        in.keyUp(Bindings.mouse(Buttons.LEFT));
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        assertTrue(in.toPlayer(0, 0).is(PlayerInput.FIRE));
    }

    /** A game or a menu, for the stack of screens. */
    private static final class Plain implements Screen {
        final RunView run;
        Runnable next = () -> {};

        Plain(RunView run) {
            this.run = run;
        }

        @Override
        public void tick(InputState in) {
            next.run();
            next = () -> {};
        }

        @Override
        public void draw(Canvas c) {}

        @Override
        public RunView run() {
            return run;
        }
    }

    private final Navigator screens = new Navigator();
    private final Plain game = new Plain((RunView) Proxy.newProxyInstance(RunView.class.getClassLoader(), new Class<?>[] {RunView.class},
            (_, _, _) -> null));

    /** The game opens a menu. */
    private void level() {
        if (screens.open().isEmpty()) {
            screens.push(game);
            screens.tick(in);
        }
        game.next = () -> screens.push(new Plain(null));
        screens.tick(in);
        in.endTick();
        assertFalse(in.mouseHeld(), "in the menu the button is not down");
    }

    private void pick() {
        ((Plain) screens.top()).next = screens::pop;
        screens.tick(in);
        in.endTick();
    }

    @Test
    void aTriggerHeldThroughACardGoesOn() {
        screens.push(game);
        screens.tick(in);
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        in.keyDown(Bindings.mouse(Buttons.RIGHT));
        in.keyDown(bindings.codes(Action.UTILITY)[0]);
        level();
        in.keyDown(Keys.NUM_1);
        in.spend();
        pick();
        PlayerInput now = in.toPlayer(0, 0);
        assertTrue(now.is(PlayerInput.FIRE) && now.is(PlayerInput.DRILL));
        assertFalse(now.is(PlayerInput.UTILITY), "a satchel must not go off");
    }

    @Test
    void theClickOnACardNeverFires() {
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        level();
        // Let go and pressed again, on the card.
        in.keyUp(Bindings.mouse(Buttons.LEFT));
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        in.spend();
        pick();
        assertFalse(in.toPlayer(0, 0).is(PlayerInput.FIRE));
        in.keyUp(Bindings.mouse(Buttons.LEFT));
        // Not held before, but at the end.
        level();
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        pick();
        assertFalse(in.toPlayer(0, 0).is(PlayerInput.FIRE));
    }

    @Test
    void aTriggerLetGoInTheMenuIsDead() {
        in.keyDown(Bindings.mouse(Buttons.LEFT));
        level();
        in.keyUp(Bindings.mouse(Buttons.LEFT));
        pick();
        assertFalse(in.toPlayer(0, 0).is(PlayerInput.FIRE));
    }
}
