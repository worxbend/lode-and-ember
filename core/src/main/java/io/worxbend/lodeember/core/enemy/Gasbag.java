package io.worxbend.lodeember.core.enemy;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.phys.Blast;
import io.worxbend.lodeember.core.phys.Body;

/** Drifts above the player and fills the room with methane. Any flame sets it off. */
final class Gasbag extends Enemy {
    private static final int ABOVE = 50;
    private static final float LEAK_RANGE = 150;
    private static final float LEAK = 20;
    private static final float BURST_DAMAGE = 35;
    private static final int BURST_RADIUS = 24;
    /** What comes out of one that is shot without being lit. */
    private static final int LAST_BREATH = 60;

    /** Over the roofs of the base, and how fast there and down. */
    static final int HIGH = 90;
    private static final float SAIL = 48;
    private static final float SINK = 20;
    private static final int APART = 30;
    /** They come down between the walls. */
    private static final int EDGE = 195;
    /** A balloon that has come down is lit for so long before it goes off, and takes no more than this share of the health. */
    private static final float BALLOON_FUSE = 0.9f;
    private static final float WORST = 0.3f;

    private float lit;
    /** Its place in the lines of a siege, or -1 for one that lives in the caves. */
    private int place = -1;
    private boolean sinking;
    private float sinkX;
    private float gas;
    private boolean flash;

    Gasbag(Swarm swarm, int id, EnemyDef def, float health, float power) {
        super(swarm, id, def, "drift", health, power);
        body.stepUp = 0;
        body.stepDown = 0;
    }

    @Override
    Nav.Mode mode() {
        return Nav.Mode.FLY;
    }

    @Override
    float teeth() {
        return 0;
    }

    /** One of eight that sail in over the roofs. */
    void balloon(int number) {
        place = number;
    }

    @Override
    int hiddenState() {
        return ((Float.floatToIntBits(lit) * 31 + Float.floatToIntBits(gas)) * 31 + Float.floatToIntBits(sinkX)) * 31 + place * 2
                + (sinking ? 1 : 0);
    }

    /** Above the player it stops following him, so that whoever moves on is not below it when it lands. */
    private void sail() {
        busy = true;
        boolean down = body.onGround;
        Body prey = ctx.player().body();
        float ground = ctx.layout().groundY();
        float middle = ctx.layout().baseX();
        float x = sinking ? sinkX : Math.clamp(prey.centerX() + (place - 3.5f) * APART, middle - EDGE, middle + EDGE);
        float dx = x - body.centerX();
        if (!sinking && (Math.abs(dx) < 8 || (body.hitLeft || body.hitRight) && Math.abs(body.centerX() - middle) < EDGE)) {
            sinking = true;
            sinkX = body.centerX();
        }
        float vx = Math.clamp(dx * 2, -SAIL, SAIL) * effects.speed();
        float vy = (sinking ? SINK : Math.clamp(ground - HIGH - body.centerY(), -SAIL, SAIL)) * effects.speed();
        body.vx += Math.clamp(vx - body.vx, -2, 2);
        body.vy += Math.clamp(vy - body.vy, -1.5f, 1.5f);
        body.onGround = false;
        show(sinking ? "leak" : "drift");
        if (sinking) {
            leak();
            if (body.footY() > ground - 6 || down) {
                light();
            }
        }
    }

    @Override
    void think() {
        if (lit > 0) {
            busy = true;
            lit -= DT;
            show("lit");
            body.vx *= 0.9f;
            body.vy *= 0.9f;
            if (lit <= 0) {
                kill();
            }
            return;
        }
        if (effects.has(Status.BURNING)) {
            light();
            return;
        }
        if (place >= 0 && swarm.besieged()) {
            sail();
            return;
        }
        Body prey = ctx.player().body();
        float hoverY = prey.y - ABOVE;
        float x = prey.centerX();
        float y = hoverY;
        boolean overhead = distance(prey.centerX(), hoverY) < 130 && sees();
        if (!overhead) {
            if (route(Nav.Mode.FLY, 4)) {
                x = wayX;
                y = wayY;
            }
        } else if (!ctx.terrain().isFree((int) body.x, (int) body.y - 3, body.w, 3)) {
            // Low ceiling: slide along below it.
            y = body.centerY() + 2;
        }
        float dx = x - body.centerX();
        float dy = y - body.centerY();
        float d = Math.max(1, (float) Math.sqrt(dx * dx + dy * dy));
        float speed = Math.min(def.speed(), d * 2) * effects.speed();
        float bob = (float) StrictMath.sin((ctx.tick() + id * 13) * 0.06) * 5;
        body.vx += Math.clamp(dx / d * speed - body.vx, -1.5f, 1.5f);
        body.vy += Math.clamp(dy / d * speed + bob - body.vy, -1.5f, 1.5f);
        body.onGround = false;
        busy = overhead;
        boolean near = distance(prey.centerX(), prey.centerY()) < LEAK_RANGE && !swarm.preySafe();
        show(near ? "leak" : "drift");
        if (near) {
            leak();
        }
    }

    private void leak() {
        gas += LEAK * DT;
        if ((ctx.tick() + id) % 50 == 0) {
            cue("sfx.gasbag_leak");
        }
        while (gas >= 1) {
            gas--;
            put(Mat.METHANE, (int) body.x + swarm.rng.between(-2, body.w + 1), (int) body.footY() + swarm.rng.between(0, 3));
        }
    }

    private void light() {
        if (lit <= 0) {
            lit = place < 0 ? 0.35f : swarm.fuse(BALLOON_FUSE);
            flash = true;
        }
    }

    @Override
    void onHurt(Damage d) {
        boolean flame = d.kind() == Damage.Kind.FIRE || d.kind() == Damage.Kind.ARC || d.kind() == Damage.Kind.BLAST;
        flash |= flame;
        if (flame) {
            light();
        }
    }

    @Override
    void onDeath() {
        cue("sfx.gasbag_pop");
        int x = (int) body.centerX();
        int y = (int) body.centerY();
        // One that is shot down right after another has gone off only loses its gas.
        if ((flash || effects.has(Status.BURNING)) && (place < 0 || swarm.mayBurst())) {
            ctx.blast(new Blast(x, y, BURST_RADIUS, 5,
                    place < 0 ? BURST_DAMAGE * power : Math.min(BURST_DAMAGE * power, WORST * ctx.player().maxHealth()), id, true));
            return;
        }
        int out = 0;
        for (int i = 0; i < 300 && out < LAST_BREATH; i++) {
            out += put(Mat.METHANE, x + swarm.rng.between(-8, 8), y + swarm.rng.between(-8, 8)) ? 1 : 0;
        }
    }
}
