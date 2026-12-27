package io.worxbend.lodeember.core.combat;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Projectiles;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.phys.Terrain;
import java.util.List;
import java.util.Set;

/**
 * The current between two rods of the Arc Coil, game-design.md 11.2. The rods themselves are shots that stick, so they fall
 * when their rock is gone. It never hurts the player.
 */
final class Fence {
    /** Ticks a rod stands. */
    static final int STANDS = 480;
    private static final String ROD = "shot.rod";
    private static final float LONGEST = 120;
    private static final int STRIKE_EVERY = 15;
    private static final float WIDTH = 2;
    private static final float JUMP = 70;
    private static final float FADE = 0.7f;

    private final RunContext ctx;
    private final Lightning lightning;
    private final Terrain.Hit hit = new Terrain.Hit();
    private int ticks;

    Fence(RunContext ctx, Lightning lightning) {
        this.ctx = ctx;
        this.lightning = lightning;
    }

    static boolean rod(Projectiles.Spec spec) {
        return spec.sprite().equals(ROD);
    }

    /** One tick between two standing rods. @param rod the younger one, whose damage and load count */
    void tick(Projectiles.Spec rod, float x0, float y0, float x1, float y1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        if (dx * dx + dy * dy > LONGEST * LONGEST || ctx.terrain().raycast(x0, y0, x1, y1, hit)) {
            return;
        }
        ctx.events().emit(new GameEvent.Beam("vfx.fence", x0, y0, x1, y1));
        if (++ticks % STRIKE_EVERY != 0) {
            return;
        }
        lightning.burnGas(x0, y0, x1, y1);
        EnemyView last = null;
        Set<Integer> caught = Lightning.nobody();
        // Frost only chills here: struck four times a second, a frozen body would never get out again.
        for (EnemyView e : List.copyOf(ctx.swarm().living())) {
            if (Sweep.box(e.body(), x0, y0, x1, y1, WIDTH, hit)) {
                last = e;
                caught.add(e.id());
                ctx.targets().damage(e.id(), new Damage(rod.damage(), Damage.Kind.ARC, TargetGroup.PLAYER, 0, 0, rod.status() & ~Status.FROZEN, rod.statusSeconds()));
            }
        }
        if (last != null) {
            if (rod.flight().hops() > 0) {
                // Gold in the rod: the current goes on from the last body to others outside the fence.
                lightning.chain(last.body().centerX(), last.body().centerY(), rod.flight().hops(), JUMP, rod.damage(), FADE, false,
                        TargetGroup.PLAYER, caught);
            }
            ctx.events().emit(new GameEvent.Cue("sfx.arc_zap", (x0 + x1) / 2, (y0 + y1) / 2, 0.4f));
        }
    }

    int hiddenState() {
        return ticks % STRIKE_EVERY;
    }
}
