package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.cell.Flood;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.phys.Body;

/** {@code evt.ember_tide}: the lava front that climbs from the deep, game-design.md section 15. */
final class Tide {
    private static final float SPEED = 22;
    /** Of layers 3 and 4: the way is longer there, and the lava was never seen on it. */
    private static final float DEEP_SPEED = 26;
    /** It wants its embershards back: so much faster for each one that is carried off. */
    private static final float WANTED = 4;
    /**
     * Close behind the player it climbs slower: it drives, and only catches somebody who stops. A steady climb with the starting tank that
     * has to dig now and then makes 8 px/s in the worst way measured and 14 in most, with half minutes that gain nothing. Half a minute at
     * this pace is less than {@link #CLOSE}.
     */
    static final float SLOWEST = 4;
    static final float CLOSE = 130;
    /** At the heels it nearly stops, as long as this: one fight or one wall more. */
    private static final float HEELS = 40;
    private static final float CREEP = 2;
    /** From here on it hurries. Nearer than it was when the slowest pace was higher, so that it still comes as close to a good climber. */
    private static final float FAR = 480;
    private static final int DEEPEST = 6000;
    private static final int BELOW_PLAYER = 700;
    /** It stops this far under the base. */
    private static final int STOP = 256;
    private static final int FILL_ROWS = 96;
    private static final float MERCY = 15;

    private final RunContext ctx;
    private final float speed;
    private int wanted;
    private float front = Float.NaN;
    private float wait;
    private int filled;
    private float mercy;
    private boolean mercyUsed;
    private float anchorX;
    private float anchorY;
    private float still;

    Tide(RunContext ctx) {
        this.ctx = ctx;
        speed = ctx.spec().tier() >= 3 ? DEEP_SPEED : SPEED;
    }

    void start() {
        float foot = ctx.player().body().footY();
        front = Math.min(Math.min(DEEPEST, ctx.world().h), Math.round(foot) + BELOW_PLAYER);
        wait = Math.max(10, 40 - (front - foot) / speed);
        filled = (int) front;
    }

    /** Embershards the player carries. */
    void wanted(int shards) {
        wanted = shards;
    }

    boolean started() {
        return !Float.isNaN(front);
    }

    /** Row of the front, or MAX_VALUE before the tide. */
    int y() {
        return started() ? (int) Math.floor(front) : Integer.MAX_VALUE;
    }

    void tick() {
        if (!started()) {
            return;
        }
        float dt = RunContext.DT;
        fillBelow();
        watch(dt);
        if (wait > 0) {
            wait -= dt;
            return;
        }
        if (mercy > 0) {
            mercy -= dt;
            return;
        }
        int from = y();
        front = Math.max(Math.min(front, ctx.layout().groundY() + STOP), front - speed() * dt);
        if (y() < from) {
            Flood.rows(ctx.world(), y(), from, Mat.LAVA);
        }
    }

    private float speed() {
        float gap = front - ctx.player().body().footY();
        if (gap < CLOSE) {
            return CREEP + (SLOWEST - CREEP) * Math.clamp((gap - HEELS) / (CLOSE - HEELS), 0, 1);
        }
        return SLOWEST + (speed + WANTED * wanted - SLOWEST) * Math.clamp((gap - CLOSE) / (FAR - CLOSE), 0, 1);
    }

    /** Everything under the starting line drowns while the front still waits, some rows a tick, far out of sight. */
    private void fillBelow() {
        int bottom = ctx.world().h;
        if (filled < bottom) {
            int to = Math.min(bottom, filled + FILL_ROWS);
            Flood.rows(ctx.world(), filled, to, Mat.LAVA);
            filled = to;
        }
    }

    /** Holds the front once for a player who is close to it and does not get away. */
    private void watch(float dt) {
        Body b = ctx.player().body();
        float dx = b.centerX() - anchorX;
        float dy = b.centerY() - anchorY;
        if (dx * dx + dy * dy > 40 * 40) {
            anchorX = b.centerX();
            anchorY = b.centerY();
            still = 0;
            return;
        }
        still += dt;
        if (!mercyUsed && wait <= 0 && still >= 5 && Math.abs(front - b.footY()) < 100) {
            mercyUsed = true;
            mercy = MERCY;
        }
    }

    int hiddenState() {
        int h = Float.floatToIntBits(front) * 31 + Float.floatToIntBits(wait);
        return (h * 31 + Float.floatToIntBits(mercy)) * 31 + Float.floatToIntBits(still) + (mercyUsed ? 1 : 0);
    }
}
