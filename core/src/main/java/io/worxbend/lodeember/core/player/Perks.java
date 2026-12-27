package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.HeatZone;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.combat.Foes;
import io.worxbend.lodeember.core.combat.Kindle;
import io.worxbend.lodeember.core.combat.Lightning;
import io.worxbend.lodeember.core.phys.Body;
import io.worxbend.lodeember.core.util.Rng;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Level-ups that act on their own when something dies or flies: conductor, exhaust burn, and two overclocks. */
final class Perks {
    static final float CONDUCTOR_DAMAGE = 15;
    static final int CONDUCTOR_JUMPS = 2;
    static final float CONDUCTOR_RADIUS = 60;
    /** Arcs that one kill can lead to in all, those of its victims included. */
    static final int CONDUCTOR_ARCS = 6;
    static final float SHATTER_DAMAGE = 40;
    static final float SHATTER_RADIUS = 30;
    static final float SPILL_DAMAGE = 3;
    static final float SPILL_RADIUS = 20;
    /** Bursts, of ice or of oil, that one kill can lead to in all. */
    static final int SHATTER_BURSTS = 5;
    static final int SLOW_BURN_CELLS = 14;
    static final float EXHAUST_DAMAGE = 40;
    static final int EXHAUST_LENGTH = 24;
    private static final float EXHAUST_EVERY = 0.1f;
    static final float STEAM_DAMAGE = 18;
    static final float STEAM_RADIUS = 24;
    private static final int STEAM_CELLS = 20;
    static final float POOL_DAMAGE = 15;
    private static final int POOL_DEPTH = 10;
    private static final float POOL_EVERY = 0.5f;

    /** What one kill may still set off, shared by everything that dies of it. */
    private static final class Chain {
        int arcs = CONDUCTOR_ARCS;
        int bursts = SHATTER_BURSTS;
    }

    /** @param status of the body when it died @param step 0 for a kill of the player's own */
    private record Death(float x, float y, int status, Chain chain, int step) {}

    private final RunContext ctx;
    private final Body body;
    private final Lightning lightning;
    private final Rng rng;
    /** What died. It has its effect one tick later, because the swarm is still busy when it reports a kill. */
    private List<Death> deaths = new ArrayList<>();
    /** The death whose effect is being dealt out right now, or null: whatever dies meanwhile belongs to its chain. */
    private Death cause;
    private float exhaustWait;
    /** Where steam bursts next tick, x and y in turn, for the same reason. */
    private List<Float> steam = new ArrayList<>();
    private float poolWait;

    Perks(RunContext ctx, Body body, Lightning lightning) {
        this.ctx = ctx;
        this.body = body;
        this.lightning = lightning;
        rng = ctx.rng("perks");
        ctx.events().on(GameEvent.EnemyKilled.class, k -> {
            // Live Water needs the conductor, so it is in this list too.
            if (has("up.conductor") || has("up.oc_flamer") || has("up.oc_cryo")) {
                deaths.add(new Death(k.x(), k.y(), statusOf(k), cause == null ? new Chain() : cause.chain,
                        cause == null ? 0 : cause.step + 1));
            }
        });
        ctx.events().on(GameEvent.Cue.class, c -> {
            if (c.id().equals("vfx.steam_burst")) {
                steam.add(c.x());
                steam.add(c.y());
            }
        });
    }

    private boolean has(String card) {
        return ctx.stats().rank(card) > 0;
    }

    /** The dead are still in the list while they are being reported. */
    private int statusOf(GameEvent.EnemyKilled k) {
        for (EnemyView e : ctx.swarm().living()) {
            if (e.health01() <= 0 && e.type().equals(k.type()) && e.body().centerX() == k.x() && e.body().centerY() == k.y()) {
                return e.status();
            }
        }
        return 0;
    }

    void tick(boolean thrusting, float dt) {
        poolWait = Math.max(0, poolWait - dt);
        List<Float> hot = steam;
        steam = new ArrayList<>();
        for (int i = 0; i < hot.size(); i += 2) {
            scald(hot.get(i), hot.get(i + 1));
        }
        List<Death> due = deaths;
        deaths = new ArrayList<>();
        for (Death d : due) {
            cause = d;
            if (has("up.conductor")) {
                conduct(d);
            }
            if (d.step == 0 && poolWait == 0 && has("up.live_water")) {
                electrify(d);
            }
            if (has("up.oc_cryo") && (d.status & Status.FROZEN) != 0) {
                shatter(d);
            }
            if (has("up.oc_flamer") && (d.status & Status.BURNING) != 0) {
                spill(d);
            }
        }
        cause = null;
        exhaustWait = Math.max(0, exhaustWait - dt);
        if (thrusting && has("up.exhaust_burn")) {
            exhaust();
        }
    }

    /** From a kill, and once more from those it kills, but weaker. Water keeps it as strong as it was. */
    private void conduct(Death d) {
        if (d.step > 1) {
            return;
        }
        List<EnemyView> near = Foes.near(ctx, d.x, d.y, CONDUCTOR_RADIUS);
        for (EnemyView e : near.subList(0, Math.min(CONDUCTOR_JUMPS, near.size()))) {
            if (d.chain.arcs-- <= 0) {
                return;
            }
            lightning.bolt(d.x, d.y, e.body().centerX(), e.body().centerY());
            boolean full = d.step == 0 || Lightning.carries(ctx, e.status());
            ctx.targets().damage(e.id(), Damage.of(full ? CONDUCTOR_DAMAGE : CONDUCTOR_DAMAGE / 2, Damage.Kind.ARC, TargetGroup.PLAYER));
        }
    }

    /** Fire and cold have met on a body: it and all around it are scalded. The steam itself drifts off. */
    private void scald(float x, float y) {
        ctx.events().cue("sfx.steam_burst", x, y);
        for (EnemyView e : Foes.near(ctx, x, y, STEAM_RADIUS)) {
            if (Foes.sees(ctx, x, y, e.body())) {
                ctx.targets().damage(e.id(), Damage.of(STEAM_DAMAGE, Damage.Kind.FIRE, TargetGroup.PLAYER));
            }
        }
        for (int i = 0; i < STEAM_CELLS; i++) {
            int sx = (int) Math.floor(x) + i % 5 - 2;
            int sy = (int) Math.floor(y) + i / 5 - 2;
            if (ctx.world().get(sx, sy) == 0) {
                ctx.world().put(sx, sy, Mat.STEAM);
            }
        }
    }

    /** What dies over water puts it under current. The player is spared: it is their card. */
    private void electrify(Death d) {
        int x = (int) Math.floor(d.x);
        int y = (int) Math.floor(d.y);
        for (int deep = 0; deep <= POOL_DEPTH; deep++) {
            if (ctx.world().mat(x, y + deep) == Mat.WATER) {
                Set<Integer> struck = Lightning.nobody();
                struck.add(TargetGroup.PLAYER);
                lightning.electrify(x, y + deep, POOL_DAMAGE, TargetGroup.PLAYER, struck);
                ctx.events().cue("sfx.arc_zap", d.x, d.y);
                poolWait = POOL_EVERY;
                return;
            }
        }
    }

    int hiddenState() {
        return (Float.floatToIntBits(poolWait) * 31 + steam.hashCode()) * 31 + deaths.size();
    }

    /** A frozen body flies apart. Those it kills frozen follow a tick later, as long as the chain lasts. */
    private void shatter(Death d) {
        if (d.chain.bursts-- <= 0) {
            return;
        }
        ctx.events().cue("vfx.cold_burst", d.x, d.y);
        ctx.events().cue("sfx.shatter", d.x, d.y);
        for (EnemyView e : Foes.near(ctx, d.x, d.y, SHATTER_RADIUS)) {
            if (Foes.sees(ctx, d.x, d.y, e.body())) {
                ctx.targets().damage(e.id(), new Damage(SHATTER_DAMAGE, Damage.Kind.COLD, TargetGroup.PLAYER,
                        Math.signum(e.body().centerX() - d.x) * 60, -30, Status.CHILLED, 0));
            }
        }
    }

    /** Burning oil on the floor, and a splash of it over those who stand around. */
    private void spill(Death d) {
        for (int i = 0; i < SLOW_BURN_CELLS; i++) {
            ctx.debris().spray(Mat.OIL | Cell.BURNING, d.x, d.y, rng.range(-70, 70), rng.range(-110, 0));
        }
        if (d.chain.bursts-- > 0) {
            for (EnemyView e : Foes.near(ctx, d.x, d.y, SPILL_RADIUS)) {
                if (Foes.sees(ctx, d.x, d.y, e.body())) {
                    ctx.targets().damage(e.id(), new Damage(SPILL_DAMAGE, Damage.Kind.FIRE, TargetGroup.PLAYER, 0, 0, Status.BURNING, 0));
                }
            }
        }
    }

    private void exhaust() {
        float x = body.centerX();
        float y = body.footY();
        ctx.heat(new HeatZone((int) x, (int) y + EXHAUST_LENGTH / 2, EXHAUST_LENGTH / 2, 24, false));
        if (exhaustWait > 0) {
            return;
        }
        exhaustWait = EXHAUST_EVERY;
        for (EnemyView e : Foes.cone(ctx, x, y, 0, 1, EXHAUST_LENGTH, 5, 0.3f)) {
            ctx.targets().damage(e.id(), new Damage(EXHAUST_DAMAGE * EXHAUST_EVERY, Damage.Kind.FIRE, TargetGroup.PLAYER,
                    0, 0, Status.BURNING, 0));
        }
        Kindle.at(ctx.world(), (int) x, (int) y + EXHAUST_LENGTH / 2, 6, 2);
    }
}
