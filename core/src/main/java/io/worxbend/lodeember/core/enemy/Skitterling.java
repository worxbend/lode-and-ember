package io.worxbend.lodeember.core.enemy;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.phys.Body;

/**
 * Runs on every surface, hops the last bit and chews through soft ground when there is no way round. Below the first
 * layer some wear a {@link Coat}, which decides what their death does to the place.
 */
final class Skitterling extends Climber {
    private static final float HOP_RANGE = 24;
    private static final float BITE_EVERY = 0.8f;
    private static final float SOFT = 1.5f;
    private static final float CHEW = 40;
    /** Swimmers are otherwise slower by this factor, see {@link #swim}. */
    private static final float WATER_DRAG = 0.6f;

    private static final float TAR_BURNS = 2;
    private static final int TAR_CELLS = 8;
    private static final int TAR_FLAMES = 6;
    private static final int GAS_CELLS = 8;
    /** On the bedrock of the base nothing drains, so a whole siege must not fill it. */
    private static final int CELLS_AT_BASE = 3;
    static final float RIME_HEALTH = 22 / 14f;
    private static final int RIME_BURST = 14;
    private static final float RIME_CHILL = 1.5f;
    private static final int RIME_FREEZE = 8;
    private static final int RIME_CELLS = 100;
    static final float CRUST = 0.35f;
    static final float BARE = 2;
    private static final int BARE_TICKS = 180;
    private static final int NOTICED = 130;

    private final Coat coat;
    private float hopping;
    private float hopWait;
    /** The crust is broken until this tick. */
    private long bareUntil;

    Skitterling(Swarm swarm, int id, EnemyDef def, float health, float power, Coat coat) {
        super(swarm, id, def, "run", coat == Coat.RIMED ? health * RIME_HEALTH : health, power);
        this.coat = coat;
    }

    @Override
    Nav.Mode mode() {
        return Nav.Mode.CLIMB;
    }

    @Override
    void think() {
        Body prey = ctx.player().body();
        float dx = prey.centerX() - body.centerX();
        float dy = prey.centerY() - body.centerY();
        hopWait = Math.max(0, hopWait - DT);
        if (coat == Coat.SLAGGED && soaked()) {
            crack();
        }
        if (coat != Coat.NONE && swarm.unknown(coat) && gap() < NOTICED && sees()) {
            swarm.introduce(coat);
        }
        if (bite == 0 && strike(2, def.damage(), Damage.Kind.MELEE, Math.signum(dx) * 40, -20, 0)) {
            bite = BITE_EVERY;
            cue("sfx.skitter_bite");
        }
        busy = gap() < 3 || atStructure(2);
        if (hopping > 0) {
            hopping -= DT;
            fall();
            if (body.onGround || body.hitLeft || body.hitRight) {
                hopping = 0;
            }
            return;
        }
        if (gap() < HOP_RANGE && gap() > 1 && hopWait == 0 && effects.speed() > 0 && sees()) {
            float d = Math.max(1, (float) Math.sqrt(dx * dx + dy * dy));
            body.vx = dx / d * 170 * effects.speed();
            body.vy = Math.min(dy / d * 170, 0) - 70;
            body.onGround = false;
            hopping = 0.5f;
            hopWait = swarm.rng.range(0.7f, 1.3f);
            letGo();
            show("hop");
            return;
        }
        boolean path = route(Nav.Mode.CLIMB, holding() ? 2 : 1);
        if (!path) {
            wayX = prey.centerX();
            wayY = prey.centerY();
        }
        if (swim(wayX, wayY, coat == Coat.FINNED ? def.speed() / WATER_DRAG : def.speed())) {
            show("run");
            return;
        }
        if (!path && holding() && !swarm.preySafe()) {
            boolean flat = Math.abs(dx) > Math.abs(dy);
            Jaws.Way way = dig(flat ? sign(dx) : 0, flat ? 0 : sign(dy), 2, SOFT, CHEW * DT);
            if (way == Jaws.Way.DIGGING) {
                show("chew");
                busy = true;
                body.vx = flat ? sign(dx) * 12 : 0;
                body.vy = flat ? body.vy : sign(dy) * 12;
                return;
            }
        }
        show("run");
        crawl(wayX, wayY, def.speed());
        if (Math.abs(body.vx) + Math.abs(body.vy) < 25) {
            rest();
        } else if ((ctx.tick() + id * 7) % 48 == 0 && gap() < 150) {
            ctx.events().emit(new io.worxbend.lodeember.core.api.GameEvent.Cue("sfx.skitter_run", body.centerX(), body.centerY(), 0.4f));
        }
    }

    private static int sign(float v) {
        return v < 0 ? -1 : 1;
    }

    // ---- the coat

    @Override
    float toll(Damage.Kind kind, int source) {
        return switch (coat) {
            // Burning on, not the flames of a weapon.
            case TARRED -> kind == Damage.Kind.FIRE && source == TargetGroup.NONE ? TAR_BURNS : 1;
            case SLAGGED -> bare() || soaked() ? BARE : kind == Damage.Kind.BLAST || kind == Damage.Kind.CRUSH ? 1 : CRUST;
            default -> 1;
        };
    }

    @Override
    void onHurt(Damage d) {
        if (coat == Coat.SLAGGED && (d.kind() == Damage.Kind.BLAST || soaked())) {
            crack();
        }
    }

    private boolean soaked() {
        return effects.has(Status.WET) || effects.has(Status.CHILLED) || effects.has(Status.FROZEN);
    }

    private boolean bare() {
        return ctx.tick() < bareUntil;
    }

    private void crack() {
        if (!bare()) {
            cue("sfx.coat_crack");
            ctx.events().cue("vfx.spark", body.centerX(), body.centerY());
        }
        bareUntil = ctx.tick() + BARE_TICKS;
    }

    @Override
    void onDeath() {
        cue("sfx.skitter_die");
        switch (coat) {
            case TARRED -> spill();
            case RIMED -> burst();
            case GASSED -> leak();
            default -> { }
        }
    }

    private int cells(int wanted) {
        boolean home = ctx.layout().inBase(body.centerX(), body.footY());
        return swarm.coatCells(home ? Math.min(CELLS_AT_BASE, wanted) : wanted);
    }

    private void spill() {
        boolean burning = effects.has(Status.BURNING);
        int n = cells(burning ? TAR_FLAMES : TAR_CELLS);
        for (int i = 0; i < n; i++) {
            ctx.debris().spray(burning ? Mat.OIL | Cell.BURNING : Mat.OIL, body.centerX(), body.centerY(), swarm.rng.range(-70, 70),
                    swarm.rng.range(-110, -20));
        }
        cue("sfx.coat_tar");
    }

    private void leak() {
        int left = cells(GAS_CELLS);
        int x = Math.round(body.centerX());
        int y = Math.round(body.centerY());
        for (int i = 0; i < 25 && left > 0; i++) {
            left -= put(Mat.METHANE, x + i % 5 - 2, y + i / 5 - 2) ? 1 : 0;
        }
        cue("sfx.coat_gas");
    }

    /** Cold without a blow: it slows whoever stands near, and makes a bridge of the water below. */
    private void burst() {
        float x = body.centerX();
        float y = body.centerY();
        swarm.chill(this, x, y, RIME_BURST, RIME_CHILL);
        Body prey = ctx.player().body();
        int left = swarm.coatCells(RIME_CELLS);
        for (int yy = (int) y - RIME_FREEZE; yy <= y + RIME_FREEZE && left > 0; yy++) {
            for (int xx = (int) x - RIME_FREEZE; xx <= x + RIME_FREEZE && left > 0; xx++) {
                float dx = xx - x;
                float dy = yy - y;
                // Nobody is frozen in: some room stays around a swimmer.
                boolean spared = xx >= prey.x - 3 && xx <= prey.x + prey.w + 2 && yy >= prey.y - 3 && yy <= prey.y + prey.h + 2;
                if (!spared && dx * dx + dy * dy <= RIME_FREEZE * RIME_FREEZE && ctx.world().mat(xx, yy) == Mat.WATER) {
                    ctx.world().put(xx, yy, Mat.ICE);
                    left--;
                }
            }
        }
        ctx.events().cue("vfx.frost", x, y);
        cue("sfx.coat_rime");
    }

    @Override
    public int variant() {
        return coat == Coat.SLAGGED && bare() ? Coat.BARE : coat.ordinal();
    }

    @Override
    int hiddenState() {
        return coat.ordinal() + (int) Math.max(0, bareUntil - ctx.tick()) * 8;
    }
}
