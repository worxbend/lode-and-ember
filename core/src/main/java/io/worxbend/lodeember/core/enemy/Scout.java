package io.worxbend.lodeember.core.enemy;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.ScoutView;
import io.worxbend.lodeember.core.phys.Body;

/**
 * In the middle of a lull one of the locals comes with a small guard, marked for all to see. Whoever kills it in time keeps
 * the rest of the lull; else it calls the next wave early. game-design.md section 10.
 */
final class Scout {
    static final String SEEN = "msg.scout";
    static final String CALLED = "msg.scout_called";
    static final String SILENCED = "msg.joy.scout";
    private static final String CRY = "sfx.scout_call";
    /** Seconds into the lull at which it comes, and until which it is tried. */
    private static final float FROM = 10;
    private static final float UNTIL = 30;
    /** Seconds it needs near the player before it calls, and how near. */
    static final float NEEDS = 14;
    private static final float NEAR = 230;
    /** So long at most until the mark goes and it is one like all others. */
    private static final float PATIENCE = 40;
    /** By the layer the player is in, and the skitterlings around it. */
    private static final String[] KIND = {"", "enm.borer", "enm.spitter", "enm.spitter", "enm.magmaw"};
    private static final int GUARD = 3;
    private static final String GUARDS = "enm.skitterling";
    private static final int PRIZE = 8;
    private static final float HEARD = 110;

    private final RunContext ctx;
    private final Swarm swarm;
    private Enemy one;
    private float watched;
    private float age;
    /** The cycle that has had its scout. */
    private int served;

    Scout(RunContext ctx) {
        this.ctx = ctx;
        swarm = (Swarm) ctx.swarm();
    }

    /** Looks for a place for it once a second, from the second lull on. */
    void lull(int cycle, float at, int layer) {
        if (one != null || cycle <= served || at < FROM || at > UNTIL || layer == 0 || ctx.tick() % 60 != 0) {
            return;
        }
        Enemy e = swarm.arrive(KIND[layer], 0);
        if (e == null) {
            return;
        }
        served = cycle;
        one = e;
        watched = 0;
        age = 0;
        for (int i = 1; i <= GUARD; i++) {
            swarm.spawn(GUARDS, (int) e.body.centerX() + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 10, (int) e.body.footY());
        }
        ctx.events().emit(new GameEvent.Notice(SEEN));
        // From its side, but close enough to be heard: it is still out of sight.
        Body p = ctx.player().body();
        float dx = Math.clamp(e.body.centerX() - p.centerX(), -HEARD, HEARD);
        float dy = Math.clamp(e.body.centerY() - p.centerY(), -HEARD, HEARD);
        ctx.events().emit(new GameEvent.Cue(CRY, p.centerX() + dx, p.centerY() + dy, 0.7f));
    }

    /** True in the one tick in which it calls. @param out the player is where a wave would find him */
    boolean calls(boolean out) {
        if (one == null) {
            return false;
        }
        Body b = one.body;
        if (one.health <= 0) {
            ctx.loot().drop("res.glimmer", PRIZE, b.centerX(), b.centerY());
            ctx.events().emit(new GameEvent.Notice(SILENCED));
            one = null;
            return false;
        }
        age += RunContext.DT;
        if (one.gone || age > PATIENCE) {
            one = null;
            return false;
        }
        Body p = ctx.player().body();
        if (out && Math.abs(p.centerX() - b.centerX()) < NEAR && Math.abs(p.centerY() - b.centerY()) < NEAR / 2) {
            watched += RunContext.DT;
        }
        if (watched < NEEDS) {
            return false;
        }
        ctx.events().emit(new GameEvent.Notice(CALLED));
        ctx.events().emit(new GameEvent.Cue(CRY, b.centerX(), b.centerY(), 1));
        one = null;
        return true;
    }

    /** The wave is here, or something else has begun: nothing left to call. */
    void forget() {
        one = null;
    }

    ScoutView view() {
        return one == null ? null : new ScoutView(one, Math.min(1, watched / NEEDS));
    }

    int hiddenState() {
        int h = (one == null ? 0 : one.id()) * 31 + served;
        return (h * 31 + Float.floatToIntBits(watched)) * 31 + Float.floatToIntBits(age);
    }
}
