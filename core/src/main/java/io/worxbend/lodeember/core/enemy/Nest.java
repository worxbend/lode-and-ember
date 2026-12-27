package io.worxbend.lodeember.core.enemy;

import io.worxbend.lodeember.core.api.Damage;

/** A lump of slag that lands in the base during a siege and hatches skitterlings until it is broken. Fire hurts it twice as much. */
final class Nest extends Enemy {
    static final float EVERY = 4;
    private static final float OPEN = 0.5f;

    private float next = EVERY / 2;
    private float open;
    private boolean landed;

    Nest(Swarm swarm, int id, EnemyDef def, float health, float power) {
        super(swarm, id, def, "fall", health, power);
        body.stepUp = 0;
    }

    @Override
    Nav.Mode mode() {
        return Nav.Mode.WALK;
    }

    @Override
    float toll(Damage.Kind kind, int source) {
        return kind == Damage.Kind.FIRE ? 2 : 1;
    }

    @Override
    float weight() {
        return 1000;
    }

    @Override
    float teeth() {
        return 0;
    }

    @Override
    boolean roams() {
        return false;
    }

    @Override
    boolean comesBack() {
        return false;
    }

    @Override
    int hiddenState() {
        return (Float.floatToIntBits(next) * 31 + Float.floatToIntBits(open)) * 2 + (landed ? 1 : 0);
    }

    @Override
    void think() {
        busy = true;
        body.vx = 0;
        fall();
        if (!landed) {
            show("fall");
            if (body.onGround) {
                landed = true;
                cue("sfx.nest_land");
                cue("vfx.dust");
            }
            return;
        }
        open = Math.max(0, open - DT);
        next -= DT * effects.speed();
        if (next <= 0) {
            next = EVERY;
            if (swarm.hatch(this)) {
                open = OPEN;
                cue("sfx.nest_hatch");
            }
        }
        // It swells before it opens.
        show(open > 0 ? "hatch" : next < 1 ? "swell" : "idle");
    }
}
