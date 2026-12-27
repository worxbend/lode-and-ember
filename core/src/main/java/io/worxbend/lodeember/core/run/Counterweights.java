package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.Channel;
import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.phys.Body;
import java.util.List;

/**
 * The two weights that pull the Ascender up while it charges: game-design.md 15. Now and then one sticks, and the charge
 * runs at half speed until the player has stood by it for a while. Then it comes down on whoever is below.
 */
final class Counterweights {
    /** From the middle of the base, clear of the turrets, and both out of reach of somebody who stays at the lift. */
    static final int LEFT = -150;
    static final int RIGHT = 104;
    static final int REACH = 24;
    /** Seconds beside it, in all; leaving loses nothing. */
    static final float HOLD = 3;
    /** Into an act, so that the act is told first. */
    static final float AFTER = 4;
    static final float SLOW = 0.5f;
    /** Seconds of charge its fall pulls the lift on: about what a quick player has lost by the jam. */
    static final float PULL = 3;
    static final int UNDER = 28;
    private static final float DAMAGE = 30;
    private static final float PUSH = 120;
    private static final float FALL = 0.22f;
    private static final float LIE = 1.2f;
    private static final float HOIST = 1.6f;
    /** Ticks between two groans of the chain. */
    private static final int GROAN = 120;

    private final Expedition run;
    /** Side of the one that is stuck, -1 or 1, or 0. */
    private int stuck;
    private float held;
    /** Seconds until the next one sticks, or a negative number for never. */
    private float due = -1;
    /** Which side it will be; 0 for the one with more enemies then. */
    private int wanted;
    private int tie;
    /** Side of the one that is falling or being wound up again, and for how long already. */
    private int loose;
    private float since;

    Counterweights(Expedition run) {
        this.run = run;
    }

    /**
     * A new act. One that is stuck already stays so, and no second one joins it.
     *
     * @param side which one will stick, or 0 for where more enemies are
     * @param otherwise the side if there are as many on both
     */
    void act(int side, int otherwise) {
        due = stuck == 0 ? AFTER : -1;
        wanted = side;
        tie = otherwise;
    }

    void rest() {
        due = -1;
        stuck = 0;
        held = 0;
    }

    boolean jammed() {
        return stuck != 0;
    }

    /** Which one the player has to go to, "far" or "near", or null. */
    String jam() {
        return stuck == 0 ? null : name(stuck);
    }

    /** Once per tick of a running charge. Returns by how many seconds a falling weight pulls the lift on. */
    float tick() {
        if (due > 0) {
            due -= RunContext.DT;
            if (due <= 0) {
                due = -1;
                jam(wanted != 0 ? wanted : crowd());
            }
        }
        if (stuck == 0) {
            return 0;
        }
        if (run.tick() % GROAN == 0) {
            run.events().cue("sfx.chain_grind", x(stuck), top());
        }
        Body b = run.player().body();
        if (Math.abs(b.centerX() - x(stuck)) > REACH || run.player().dead()) {
            return 0;
        }
        held += RunContext.DT;
        if (held < HOLD) {
            return 0;
        }
        loose = stuck;
        since = 0;
        stuck = 0;
        held = 0;
        return PULL;
    }

    /** Falling and being wound up goes on also when the charge is over. */
    void move() {
        if (loose == 0) {
            return;
        }
        boolean above = since < FALL;
        since += RunContext.DT;
        if (above && since >= FALL) {
            land();
        }
        if (since > FALL + LIE + HOIST) {
            loose = 0;
        }
    }

    private void jam(int side) {
        stuck = side;
        held = 0;
        run.notice(side < 0 ? "msg.weight_left" : "msg.weight_right");
        run.events().cue("sfx.chain_grind", x(side), top());
    }

    private int crowd() {
        int more = 0;
        for (EnemyView e : run.swarm().living()) {
            more += e.body().centerX() < run.layout().baseX() ? -1 : 1;
        }
        return more == 0 ? tie : Integer.signum(more);
    }

    private void land() {
        int x = x(loose);
        int ground = run.layout().groundY();
        run.events().cue("sfx.weight_drop", x, ground);
        run.events().cue("vfx.dust", x, ground);
        int below = 0;
        for (EnemyView e : List.copyOf(run.swarm().living())) {
            Body b = e.body();
            if (Math.abs(b.centerX() - x) < UNDER + b.w / 2f && b.footY() > ground - 50 && b.y < ground + 4) {
                below++;
                run.swarm().damage(e.id(), new Damage(DAMAGE, Damage.Kind.CRUSH, TargetGroup.PLAYER,
                        b.centerX() < x ? -PUSH : PUSH, -60, 0, 0));
            }
        }
        run.featTracker().crushed(below);
    }

    private int x(int side) {
        return run.layout().baseX() + (side < 0 ? LEFT : RIGHT);
    }

    private int top() {
        return run.layout().groundY() - 40;
    }

    /** Seen from the Ascender, where the player waits: both weights hang to the left of it. */
    private static String name(int side) {
        return side < 0 ? "far" : "near";
    }

    /** How high it hangs, 0 on the ground to 1. */
    private float height() {
        float t = since / FALL;
        return t < 1 ? 1 - t * t : Math.clamp((since - FALL - LIE) / HOIST, 0, 1);
    }

    Channel channel() {
        Body b = run.player().body();
        return stuck != 0 && held > 0 && Math.abs(b.centerX() - x(stuck)) <= REACH ? new Channel("weight", held / HOLD) : null;
    }

    void markers(List<Marker> out) {
        if (stuck != 0) {
            out.add(new Marker("weight", x(stuck), run.layout().groundY() - 20));
        }
    }

    /** Value: how far it is freed while it is stuck, otherwise how high it hangs. */
    void spots(List<Spot> out) {
        for (int side = -1; side <= 1; side += 2) {
            boolean jam = side == stuck;
            String state = jam ? "jammed" : side != loose ? "idle" : since < FALL ? "fall" : "up";
            out.add(Spot.scenery(new Prop(side < 0 ? 53 : 54, "prop.counterweight", name(side), x(side), run.layout().groundY(), 16, 18, state,
                    jam ? held / HOLD : side == loose ? height() : 1, null)));
        }
    }

    int hiddenState() {
        int h = ((stuck * 31 + wanted) * 31 + tie) * 31 + loose;
        return ((h * 31 + Float.floatToIntBits(held)) * 31 + Float.floatToIntBits(due)) * 31 + Float.floatToIntBits(since);
    }
}
