package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Projectiles;
import io.worxbend.lodeember.core.api.Projectiles.Spec;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.api.Team;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.combat.Foes;
import io.worxbend.lodeember.core.combat.Lightning;
import io.worxbend.lodeember.core.util.Rng;
import java.util.ArrayList;
import java.util.List;

/**
 * What the blast of a loaded shell throws out: burning oil, cryo, or bolts at those it did not reach. It waits for the blast
 * itself, because a shell with an air fuse lands nowhere, and spills into the hole and not into the rock before it is gone.
 */
final class Shellfire {
    private static final float BOLT_REACH = 70;
    private static final float BOLT_SHARE = 0.4f;
    /** The queue of blasts carries out a few per tick; a shell that waited longer than this has been missed. */
    private static final int PATIENCE = 120;

    /** A shell on its way or in the queue of blasts. Told apart by its spec, of which every shot has its own. */
    private static final class Shell {
        final Spec spec;
        float x;
        float y;
        float step;
        int gone;

        Shell(Spec spec) {
            this.spec = spec;
        }
    }

    private final RunContext ctx;
    private final Lightning lightning;
    private final Rng rng;
    private final List<Shell> shells = new ArrayList<>();

    Shellfire(RunContext ctx, Lightning lightning) {
        this.ctx = ctx;
        this.lightning = lightning;
        rng = ctx.rng("shellfire");
        ctx.events().on(GameEvent.Exploded.class, this::exploded);
    }

    /** After the shots of this tick were fired and before they fly on. */
    void tick() {
        shells.forEach(s -> s.gone++);
        shells.removeIf(s -> s.gone > PATIENCE);
        Projectiles all = ctx.projectiles();
        for (int i = 0; i < all.count(); i++) {
            Spec spec = all.spec(i);
            if (all.team(i) != Team.FRIENDLY || spec.blastRadius() == 0 || spec.flight().load() == null || spec.flight().hops() == 0) {
                continue;
            }
            Shell s = known(spec);
            s.x = all.x(i);
            s.y = all.y(i);
            s.step = (float) Math.sqrt(all.vx(i) * all.vx(i) + all.vy(i) * all.vy(i)) * RunContext.DT;
            s.gone = 0;
        }
    }

    private Shell known(Spec spec) {
        for (Shell s : shells) {
            if (s.spec == spec) {
                return s;
            }
        }
        Shell s = new Shell(spec);
        shells.add(s);
        return s;
    }

    private void exploded(GameEvent.Exploded e) {
        for (Shell s : shells) {
            float dx = e.x() - s.x;
            float dy = e.y() - s.y;
            float far = s.step + 4;
            if (e.radius() == s.spec.blastRadius() && dx * dx + dy * dy <= far * far && !flying(s.spec)) {
                shells.remove(s);
                burst(s);
                return;
            }
        }
    }

    private boolean flying(Spec spec) {
        for (int i = 0; i < ctx.projectiles().count(); i++) {
            if (ctx.projectiles().spec(i) == spec) {
                return true;
            }
        }
        return false;
    }

    /** From the last place in the open that the shell is known to have been at. */
    private void burst(Shell s) {
        int much = s.spec.flight().hops();
        switch (s.spec.flight().load()) {
            case Loads.FIRE -> spill(s, Mat.OIL | Cell.BURNING, much);
            case Loads.FROST -> spill(s, Mat.CRYO, much);
            case Loads.JUMP -> bolts(s, much);
            default -> { }
        }
    }

    private void spill(Shell s, int cell, int cells) {
        for (int i = 0; i < cells; i++) {
            ctx.debris().spray(cell, s.x, s.y, rng.range(-90, 90), rng.range(-130, 10));
        }
    }

    private void bolts(Shell s, int most) {
        int left = most;
        for (EnemyView e : Foes.near(ctx, s.x, s.y, BOLT_REACH)) {
            if (left == 0) {
                return;
            }
            if (e.health01() <= 0 || Foes.distance(e.body(), s.x, s.y) <= s.spec.blastRadius() || !Foes.sees(ctx, s.x, s.y, e.body())) {
                continue;
            }
            left--;
            lightning.bolt(s.x, s.y, e.body().centerX(), e.body().centerY());
            ctx.targets().damage(e.id(), Damage.of(s.spec.damage() * BOLT_SHARE, Damage.Kind.ARC, TargetGroup.PLAYER));
        }
        if (left < most) {
            ctx.events().cue("sfx.arc_zap", s.x, s.y);
        }
    }

    int hiddenState() {
        int h = 1;
        for (Shell s : shells) {
            h = ((h * 31 + Float.floatToIntBits(s.x)) * 31 + Float.floatToIntBits(s.y)) * 31 + s.gone;
            // Not the hash of the whole spec: that of an enum differs from one start of the game to the next.
            h = (h * 31 + Float.floatToIntBits(s.step)) * 31 + s.spec.flight().load().hashCode();
            h = (h * 31 + Float.floatToIntBits(s.spec.damage())) * 31 + s.spec.blastRadius();
        }
        return h;
    }
}
