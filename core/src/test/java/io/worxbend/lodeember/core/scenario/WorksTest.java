package io.worxbend.lodeember.core.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.meta.Caches;
import io.worxbend.lodeember.core.phys.Body;
import io.worxbend.lodeember.core.run.Expedition;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Every old work has two answers, and both are played here with nothing but keys. */
@ResourceLock("big-world")
class WorksTest {
    private static final int SEED = 5;

    private Expedition run;
    private Place sign;
    private Place prize;
    private int dir;
    private boolean fizz;
    private final List<String> notices = new ArrayList<>();

    private void enter(int tier) {
        run = Scenarios.all().get("works" + tier).start(SEED);
        sign = run.layout().places(Place.Type.WORKS).stream().filter(p -> p.tier() == tier).findFirst().orElseThrow();
        prize = run.layout().places(Place.Type.STORE).stream().filter(p -> p.tier() == tier).findFirst().orElseThrow();
        dir = prize.x() > sign.x() ? 1 : -1;
    }

    @AfterEach
    void close() {
        run.close();
    }

    /** px from the sign towards the prize. */
    private float along() {
        return (run.player().body().centerX() - sign.x()) * dir;
    }

    private int x(int along) {
        return sign.x() + dir * along;
    }

    private void tick(int buttons, float aimX, float aimY) {
        if (!run.offer().isEmpty()) {
            // The run stands still until a card is taken.
            run.command(new Command.SkipCards());
        }
        run.tick(new PlayerInput(buttons, aimX, aimY));
        run.drain(e -> {
            if (e instanceof GameEvent.Notice n) {
                notices.add(n.id());
            }
            fizz |= e instanceof GameEvent.Cue c && c.id().equals("sfx.blastspar_fizz");
        });
    }

    /** Walks until {@code along} is reached, with a jump held where told. */
    private void walk(int along, int jumpFrom, int jumpTo, int limit) {
        for (int i = 0; i < limit && Math.abs(along() - along) > 3; i++) {
            int way = along() < along == dir > 0 ? PlayerInput.RIGHT : PlayerInput.LEFT;
            boolean jump = along() > jumpFrom && along() < jumpTo && run.player().body().footY() > sign.y() - 14;
            tick(way | (jump ? PlayerInput.JUMP : 0), x(along), sign.y() - 10);
        }
        assertTrue(Math.abs(along() - along) <= 6, "stuck " + Math.round(along()) + " px behind the sign, on the way to " + along);
    }

    private int count(int mat, int from, int to, int top, int bottom) {
        int n = 0;
        for (int y = sign.y() + top; y < sign.y() + bottom; y++) {
            for (int k = from; k < to; k++) {
                n += run.world().mat(x(k), y) == mat ? 1 : 0;
            }
        }
        return n;
    }

    private void openChest() {
        Prop chest = run.props().stream().filter(p -> p.type().equals("poi.cache") && p.x() == prize.x() && p.y() == prize.y()).findFirst().orElseThrow();
        run.command(new Command.OpenCache(chest.id(), Caches.ORE));
        for (int i = 0; i < 60; i++) {
            tick(0, prize.x(), prize.y());
        }
    }

    private void solved() {
        assertTrue(notices.contains("msg.joy.works"), "solved: " + notices);
        assertEquals(1, notices.stream().filter("msg.joy.works"::equals).count(), "it pays once");
        assertFalse(run.player().dead());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void atRestUntilSomebodyComes(int tier) {
        enter(tier);
        int[] before = new int[Mat.MAX];
        int[] after = new int[Mat.MAX];
        for (int m : new int[] {Mat.WATER, Mat.LAVA, Mat.GOLD, Mat.COAL, Mat.BLASTSPAR, Mat.ICE}) {
            before[m] = count(m, 0, 176, -74, 70);
        }
        for (int i = 0; i < 300; i++) {
            tick(0, prize.x(), prize.y());
        }
        for (int m : new int[] {Mat.WATER, Mat.LAVA, Mat.GOLD, Mat.COAL, Mat.BLASTSPAR, Mat.ICE}) {
            after[m] = count(m, 0, 176, -74, 70);
            assertEquals(before[m], after[m], 3, "cells of " + m);
        }
        assertTrue(notices.contains("msg." + sign.ref()), "told on first sight: " + notices);
        assertFalse(notices.contains("msg.joy.works"));
    }

    /** Layer 1: a hole in the clay beside the chest, and the store runs dry. */
    @Test
    void theStoreDrains() {
        enter(1);
        assertTrue(count(Mat.WATER, 10, 140, 0, 34) > 1500);
        walk(50, 999, 999, 300);
        for (int i = 0; i < 1500 && count(Mat.WATER, 10, 140, 0, 28) > 250; i++) {
            tick(PlayerInput.DRILL | (along() < 48 == dir > 0 ? PlayerInput.RIGHT : along() > 52 == dir > 0 ? PlayerInput.LEFT : 0), x(50), sign.y() + 60);
        }
        assertTrue(count(Mat.WATER, 10, 140, 0, 28) <= 250, "left: " + count(Mat.WATER, 10, 140, 0, 28));
        // Up through the hole again, if one has dropped into the sump.
        for (int i = 0; i < 600 && run.player().body().footY() > sign.y() + 26; i++) {
            tick((along() < 50 == dir > 0 ? PlayerInput.RIGHT : PlayerInput.LEFT) | (i % 90 < 60 ? PlayerInput.JUMP : 0), x(50), sign.y());
        }
        for (int i = 0; i < 400 && Math.abs(along() - 74) > 6; i++) {
            tick((along() < 74 == dir > 0 ? PlayerInput.RIGHT : PlayerInput.LEFT), prize.x(), prize.y());
        }
        for (int i = 0; i < 60; i++) {
            tick(0, prize.x(), prize.y());
        }
        openChest();
        solved();
    }

    /** Or dive for it. */
    @Test
    void theStoreCanBeDivedFor() {
        enter(1);
        walk(74, 999, 999, 500);
        for (int i = 0; i < 90; i++) {
            tick(0, prize.x(), prize.y());
        }
        openChest();
        solved();
        assertTrue(run.player().health() > 90);
    }

    /** Layer 2: a hole in the tank, and the blastspar is wet and dull. */
    @Test
    void theMagazineIsSoaked() {
        enter(2);
        walk(56, 999, 999, 300);
        for (int i = 0; i < 900 && count(Mat.WATER, 64, 128, 0, 30) < 350; i++) {
            tick(PlayerInput.DRILL | (i % 60 < 40 ? PlayerInput.JUMP : 0), x(72), sign.y() - 60);
        }
        assertTrue(count(Mat.WATER, 64, 128, 0, 30) >= 350, "water in the pit: " + count(Mat.WATER, 64, 128, 0, 30));
        for (int i = 0; i < 240; i++) {
            tick(0, prize.x(), prize.y());
        }
        int wet = 0;
        for (int k = 64; k < 128; k++) {
            for (int y = 0; y < 32; y++) {
                int c = run.world().get(x(k), sign.y() + y);
                wet += Cell.mat(c) == Mat.BLASTSPAR && Cell.wet(c) ? 1 : 0;
            }
        }
        assertTrue(wet > 60, "wet cells: " + wet);
        int gold = count(Mat.GOLD, 60, 132, -10, 34);
        dig(4800);
        assertTrue(gold > 250 && count(Mat.GOLD, 60, 132, -10, 34) < gold * 0.3f, "gold left: " + count(Mat.GOLD, 60, 132, -10, 34));
        solved();
        assertTrue(run.player().health() > 60, "health " + run.player().health());
    }

    /** Drills whatever gold is nearest, and hops when a step is in the way. */
    private void dig(int limit) {
        for (int i = 0; i < limit && !notices.contains("msg.joy.works"); i++) {
            Body b = run.player().body();
            float best = Float.MAX_VALUE;
            float gx = prize.x();
            float gy = prize.y() - 20;
            for (int y = sign.y() - 10; y < sign.y() + 36; y++) {
                for (int k = 50; k < 134; k++) {
                    float dx = x(k) - b.centerX();
                    float dy = y - b.centerY();
                    if (run.world().mat(x(k), y) == Mat.GOLD && dx * dx + dy * dy < best) {
                        best = dx * dx + dy * dy;
                        gx = x(k);
                        gy = y;
                    }
                }
            }
            float dx = gx - b.centerX();
            int way = Math.abs(dx) < 12 ? 0 : dx > 0 ? PlayerInput.RIGHT : PlayerInput.LEFT;
            tick(PlayerInput.DRILL | way | (way != 0 && i % 90 < 20 ? PlayerInput.JUMP : 0), gx, gy);
        }
        for (int i = 0; i < 60; i++) {
            tick(0, prize.x(), prize.y());
        }
    }

    /** Or lit from the ledge, and the gold is torn out of it. */
    @Test
    void theMagazineIsBlown() {
        enter(2);
        walk(14, 999, 999, 300);
        run.player().equip(0, "wpn.flamer");
        int gold = count(Mat.GOLD, 60, 132, -10, 34);
        for (int i = 0; i < 600; i++) {
            tick(fizz || i > 240 ? 0 : PlayerInput.FIRE, x(76), sign.y() + 8);
        }
        assertTrue(fizz, "it fizzes");
        assertTrue(count(Mat.GOLD, 60, 132, -10, 34) < gold * 0.3f, gold + " gold, left " + count(Mat.GOLD, 60, 132, -10, 34));
        solved();
        assertTrue(run.player().health() > 60, "health " + run.player().health());
    }

    /** Layer 3: plain drilling. */
    @Test
    void theFoundryIsDrilled() {
        enter(3);
        dig(3600);
        solved();
        assertTrue(run.player().health() > 90, "health " + run.player().health());
    }

    /** Or the coal is lit and melts all of the gold. */
    @Test
    void theFoundryBurns() {
        enter(3);
        walk(30, 999, 999, 300);
        int gold = count(Mat.GOLD, 50, 130, 0, 34);
        run.player().equip(0, "wpn.flamer");
        // This is about the fire: whoever stands still for 50 s in tier 3 is bitten to death by the swarm.
        run.director().mode(Director.Mode.OFF);
        int molten = 0;
        for (int i = 0; i < 3000; i++) {
            tick(i < 90 ? PlayerInput.FIRE : 0, x(58), sign.y() + 14);
            molten = Math.max(molten, i % 20 == 0 ? count(Mat.MOLTEN_GOLD, 50, 130, 0, 34) : 0);
        }
        assertTrue(molten > gold * 0.5f, "molten at once: " + molten + " of " + gold);
        assertTrue(run.player().health() > 50, "health " + run.player().health());
    }

    /** Layer 4: a hole in the ceiling lays a crust over the lava. */
    @Test
    void theDamIsOpened() {
        enter(4);
        walk(14, 999, 999, 300);
        for (int i = 0; i < 1200 && count(Mat.BASALT, 26, 80, 6, 14) < 200; i++) {
            tick(PlayerInput.DRILL | (i % 60 < 40 ? PlayerInput.JUMP : 0) | 0, x(30), sign.y() - 60);
        }
        for (int i = 0; i < 300; i++) {
            tick(0, prize.x(), prize.y());
        }
        assertTrue(count(Mat.LAVA, 26, 80, 6, 10) < 80, "open lava: " + count(Mat.LAVA, 26, 80, 6, 10));
        walk(94, 70, 90, 600);
        for (int i = 0; i < 60; i++) {
            tick(0, prize.x(), prize.y());
        }
        openChest();
        solved();
        assertTrue(run.player().health() > 80, "health " + run.player().health());
    }

    /** One flight across is worth the chest. The glimmer is for a cold lake, also if that comes later. */
    @Test
    void theDamIsCrossed() {
        enter(4);
        walk(94, 12, 76, 600);
        for (int i = 0; i < 40; i++) {
            tick(0, prize.x(), prize.y());
        }
        openChest();
        assertFalse(notices.contains("msg.joy.works"), "the lava still glows");
        assertTrue(notices.contains("msg.dam_glows"), "and it says so: " + notices);
        for (int y = sign.y() + 4; y < sign.y() + 12; y++) {
            for (int k = 26; k < 105; k++) {
                if (run.world().mat(x(k), y) == Mat.LAVA) {
                    run.world().put(x(k), y, Mat.BASALT);
                }
            }
        }
        for (int i = 0; i < 60; i++) {
            tick(0, prize.x(), prize.y());
        }
        solved();
        assertTrue(run.player().health() > 80, "health " + run.player().health());
    }
}
