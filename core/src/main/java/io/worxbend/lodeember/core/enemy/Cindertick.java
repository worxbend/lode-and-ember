package io.worxbend.lodeember.core.enemy;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.StructureView;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.phys.Blast;

/** A running bomb. Water makes it a dud. */
final class Cindertick extends Walker {
    private static final int RADIUS = 14;
    private static final int FLAMES = 30;
    private static final float FUSE = 0.5f;
    private static final float TRIGGER = 9;

    private float fuse;
    /** Runs for the nearest wall or turret, and only then for the player. */
    private boolean sapper;

    Cindertick(Swarm swarm, int id, EnemyDef def, float health, float power) {
        super(swarm, id, def, "run", health, power);
        shrugOff(Mat.FIRE);
    }

    @Override
    Nav.Mode mode() {
        return Nav.Mode.WALK;
    }

    @Override
    int immune() {
        return Status.BURNING;
    }

    void sap() {
        sapper = true;
    }

    @Override
    int hiddenState() {
        return Float.floatToIntBits(fuse) * 31 + (sapper ? 1 : 0);
    }

    private StructureView nearest() {
        StructureView best = null;
        float least = Float.MAX_VALUE;
        for (StructureView s : swarm.structures()) {
            float d = Math.abs(s.x() + Swarm.width(s) / 2f - body.centerX());
            if (swarm.blocksWay(s) && d < least && Math.abs(s.y() + Swarm.height(s) - body.footY()) < 60) {
                least = d;
                best = s;
            }
        }
        return best;
    }

    /** Its fuse is lit already, for everybody to see. */
    private void sparks() {
        if (animTick() % 3 == 0) {
            ctx.debris().spark(0xffb03aff, body.centerX(), body.y - 1, swarm.rng.range(-25, 25), swarm.rng.range(-70, -30), 16);
        }
    }

    private boolean dud() {
        return effects.has(Status.WET) || effects.has(Status.FROZEN);
    }

    @Override
    void think() {
        if (dud()) {
            fuse = 0;
            show("dud");
            stalk(def.speed() * 0.5f, 36);
            busy = gap() < 12;
            return;
        }
        if (fuse > 0) {
            busy = true;
            fuse -= DT;
            show("fuse");
            body.vx *= 0.94f;
            fall();
            if (fuse <= 0) {
                kill();
            }
            return;
        }
        show("run");
        StructureView prey = sapper ? nearest() : null;
        if (sapper) {
            sparks();
        }
        if (prey == null) {
            stalk(def.speed(), 36);
        } else {
            head(prey.x() + Swarm.width(prey) / 2f, body.centerY(), def.speed(), 36, false);
        }
        boolean near = gap() < TRIGGER && !swarm.preySafe();
        if (near || atStructure(3)) {
            fuse = FUSE;
            cue("sfx.tick_fuse");
        }
    }

    /** Killed or burnt down, it goes off either way. */
    @Override
    void onDeath() {
        if (dud()) {
            cue("vfx.steam");
            return;
        }
        int x = (int) body.centerX();
        int y = (int) body.centerY();
        ctx.blast(new Blast(x, y, RADIUS, 6, def.damage() * power, id, true));
        int lit = 0;
        for (int r = 0; r <= 9 && lit < FLAMES; r++) {
            for (int dy = -r; dy <= r && lit < FLAMES; dy++) {
                for (int dx = -r; dx <= r && lit < FLAMES; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) == r && put(Mat.FIRE, x + dx, y + dy)) {
                        lit++;
                    }
                }
            }
        }
    }

    @Override
    void onHurt(Damage d) {
        // One caught by the blast of another follows at once.
        if (d.kind() == Damage.Kind.BLAST && !dud() && fuse == 0) {
            fuse = 0.15f;
        }
    }
}
