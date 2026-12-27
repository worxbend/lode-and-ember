package io.worxbend.lodeember.core.combat;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Loot;
import io.worxbend.lodeember.core.api.Projectiles;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.api.Team;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Kind;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.cell.Materials;
import io.worxbend.lodeember.core.phys.Blast;
import io.worxbend.lodeember.core.phys.Body;
import io.worxbend.lodeember.core.phys.Terrain;
import io.worxbend.lodeember.core.phys.Yield;
import io.worxbend.lodeember.core.player.Frost;
import io.worxbend.lodeember.core.util.Rng;
import java.util.ArrayList;
import java.util.List;

/**
 * Every shot in flight. A shot flies until it meets a target or rock, and then digs, explodes, spills or sticks as its
 * {@link Projectiles.Spec} says.
 */
public final class ProjectileSystem implements Projectiles {
    private static final int CAP = 512;
    private static final float GRAVITY = 520;
    /** How long a spent rivet stays in the rock. */
    private static final int STUCK_TICKS = 240;
    private static final int DIG_RADIUS = 3;
    /** Live Rivets: how long one stays charged, how often it strikes, how far and how hard. */
    private static final int CHARGE_TICKS = 180;
    private static final int STRIKE_EVERY = 30;
    private static final float STRIKE_RADIUS = 28;
    private static final float STRIKE_DAMAGE = 8;
    private static final int CHARGED = 12;
    /** A body that carries so many rivets already takes so much more from the next: the gun for large single ones. */
    static final int PINNED = 5;
    static final float PINNED_FACTOR = 1.5f;
    /** A leaping shot looks for the next body so far away, and loses so much of its damage on the way. */
    private static final float HOP_REACH = 70;
    private static final float HOP_FADE = 0.7f;
    /** Ice an icicle leaves on rock, and how long a chilled body stands frozen when the next one hits it. */
    private static final int FROST_CELLS = 6;
    private static final float FREEZE_SECONDS = 1.5f;
    /** Whoever is oiled so near to where a spark lands catches fire. */
    private static final float FLARE = 60;
    private static final String RIVET = "shot.rivet";
    /** Counts as one rivet although it costs two rounds: the plain gun stays the one for large single bodies. */
    private static final String BOLT = "shot.bolt";

    private static final class Shot {
        Spec spec;
        Team team;
        int source;
        float x;
        float y;
        float vx;
        float vy;
        int life;
        boolean stuck;
        /** The cell a stuck shot holds on to. */
        int holdX;
        int holdY;
        /** Ticks a stuck rivet stays live. */
        int charge;
        boolean spent;
        /** Bodies it may still pass through, and leaps it has left. */
        int pierces;
        int hops;
        /** Bodies it has been in already: a shot strikes each only once. */
        final List<Integer> struck = new ArrayList<>();
        /** What is left of its damage after leaps. */
        float force = 1;
    }

    private final RunContext ctx;
    private final Rng rng;
    private final Icicles icicles;
    private final Lightning lightning;
    private final Fence fence;
    private final List<Shot> shots = new ArrayList<>();
    private final Terrain.Hit targetHit = new Terrain.Hit();
    private final Terrain.Hit wallHit = new Terrain.Hit();
    private final Yield dug = new Yield();

    public ProjectileSystem(RunContext ctx) {
        this.ctx = ctx;
        rng = ctx.rng("projectiles");
        icicles = new Icicles(ctx);
        lightning = new Lightning(ctx);
        fence = new Fence(ctx, lightning);
        ctx.events().on(GameEvent.Exploded.class, e -> icicles.shake(e.x(), e.y(), e.radius()));
    }

    @Override
    public void fire(Spec spec, Team team, int source, float x, float y, float vx, float vy) {
        if (shots.size() >= CAP && !dropOldRivet()) {
            return;
        }
        Shot s = new Shot();
        s.spec = spec;
        s.team = team;
        s.source = source;
        s.x = x;
        s.y = y;
        s.vx = vx;
        s.vy = vy;
        s.life = spec.lifeTicks();
        s.pierces = spec.flight().pierces();
        s.hops = spec.flight().hops();
        shots.add(s);
    }

    /** A rivet in a wall is only decoration, so it makes room for a live shot. Marked, not removed: a tick may be running. */
    private boolean dropOldRivet() {
        for (Shot s : shots) {
            if (s.stuck && !s.spent && s.spec.blastRadius() == 0 && !Fence.rod(s.spec)) {
                s.spent = true;
                return shots.size() < CAP + 64;
            }
        }
        return false;
    }

    public void tick() {
        // By index and only up to here: a hit may loose an icicle, which joins the list and flies next tick.
        int n = shots.size();
        for (int i = 0; i < n; i++) {
            Shot s = shots.get(i);
            s.spent |= s.stuck ? hold(s) : advance(s);
        }
        rods();
        shots.removeIf(s -> s.spent);
    }

    /** Two rods in the rock make a fence. The oldest makes way for a third. */
    private void rods() {
        Shot old = null;
        Shot young = null;
        for (Shot s : shots) {
            if (s.stuck && !s.spent && Fence.rod(s.spec)) {
                if (old != null) {
                    old.spent = true;
                }
                old = young;
                young = s;
            }
        }
        if (old != null) {
            fence.tick(young.spec, old.x, old.y, young.x, young.y);
        }
    }

    /** A stuck shot waits. When the rock it holds is gone a charge falls on, and a rivet is lost. */
    private boolean hold(Shot s) {
        if (!Materials.blocks(ctx.world().mat(s.holdX, s.holdY))) {
            s.stuck = false;
            return s.spec.blastRadius() == 0;
        }
        if (s.charge > 0 && --s.charge % STRIKE_EVERY == 0) {
            shock(s);
        }
        return --s.life <= 0;
    }

    /** A live rivet reaches for the nearest enemy it can see. */
    private void shock(Shot s) {
        for (EnemyView e : Foes.near(ctx, s.x, s.y, STRIKE_RADIUS)) {
            if (Foes.sees(ctx, s.x, s.y, e.body())) {
                lightning.bolt(s.x, s.y, e.body().centerX(), e.body().centerY());
                ctx.events().emit(new GameEvent.Cue("sfx.arc_zap", s.x, s.y, 0.4f));
                ctx.targets().damage(e.id(), Damage.of(STRIKE_DAMAGE, Damage.Kind.ARC, s.source));
                return;
            }
        }
        // Something to see, so that the player knows where the trap lies.
        ctx.events().cue("vfx.spark", s.x, s.y);
    }

    /** The oldest makes way: shots are in the order they were fired. */
    private void charge(Shot s) {
        s.charge = CHARGE_TICKS;
        int live = 0;
        for (Shot o : shots) {
            live += o.charge > 0 ? 1 : 0;
        }
        for (int i = 0; live > CHARGED; i++) {
            if (shots.get(i).charge > 0) {
                shots.get(i).charge = 0;
                live--;
            }
        }
    }

    /** True when the shot is spent. */
    private boolean advance(Shot s) {
        s.vy += GRAVITY * s.spec.gravity() * RunContext.DT;
        float nx = s.x + s.vx * RunContext.DT;
        float ny = s.y + s.vy * RunContext.DT;
        int target = s.struck.isEmpty() ? ctx.targets().sweep(s.team, s.x, s.y, nx, ny, s.spec.radius(), targetHit) : another(s, nx, ny);
        boolean wall = ctx.terrain().raycast(s.x, s.y, nx, ny, wallHit);
        // A structure is rock and target at once; the target counts.
        float slack = wall && wallHit.mat == Mat.BUILT_METAL ? 2 : 0;
        boolean struck = target != TargetGroup.NONE && (!wall || targetHit.dist <= wallHit.dist + slack);
        if (s.spec.flight().frost() > 0 && meetLiquid(s, nx, ny, struck ? targetHit.dist : wall ? wallHit.dist : Float.MAX_VALUE)) {
            return true;
        }
        if (struck) {
            return strike(s, target);
        }
        if (wall) {
            return meetRock(s);
        }
        s.x = nx;
        s.y = ny;
        if (spark(s)) {
            Kindle.at(ctx.world(), (int) Math.floor(s.x), (int) Math.floor(s.y), 1, 3);
        }
        if (s.spec.flight().fuse() > 0 && inFuse(s)) {
            explode(s, (int) Math.floor(s.x), (int) Math.floor(s.y));
            return true;
        }
        if (--s.life <= 0) {
            if (s.spec.blastRadius() > 0 && !s.spec.sticks()) {
                explode(s, (int) Math.floor(s.x), (int) Math.floor(s.y));
            }
            return true;
        }
        return false;
    }

    /** A flame of the player lights what it passes, and not only what it hits. */
    private static boolean spark(Shot s) {
        return s.team == Team.FRIENDLY && s.spec.kind() == Damage.Kind.FIRE;
    }

    /** An icicle ends in the first liquid on its way and freezes a disc there. @param before how far the way is free */
    private boolean meetLiquid(Shot s, float nx, float ny, float before) {
        float dx = nx - s.x;
        float dy = ny - s.y;
        float far = (float) Math.sqrt(dx * dx + dy * dy);
        for (int i = 0; i <= far && i < before; i++) {
            int x = (int) Math.floor(s.x + dx / far * i);
            int y = (int) Math.floor(s.y + dy / far * i);
            int m = ctx.world().mat(x, y);
            if (Materials.KIND[m] == Kind.LIQUID && m != Mat.CRYO) {
                Frost.at(ctx.world(), x, y, s.spec.flight().frost(), ctx.player().body());
                ctx.events().cue("sfx.freeze", x, y);
                land(s, x, y, x, y);
                return true;
            }
        }
        return false;
    }

    /** A little ice on the rock around a point in the open, never on a body: nobody is to be locked in. */
    private void ice(int x, int y) {
        int left = FROST_CELLS;
        for (int i = 0; i < 25 && left > 0; i++) {
            // From the point outwards, always in the same order.
            int xx = x + (i % 5 + 1) / 2 * (i % 2 == 0 ? 1 : -1);
            int yy = y + (i / 5 + 1) / 2 * (i / 5 % 2 == 0 ? 1 : -1);
            if (ctx.world().mat(xx, yy) == Mat.AIR && !near(ctx.player().body(), xx, yy)
                    && ctx.swarm().living().stream().noneMatch(e -> near(e.body(), xx, yy))) {
                ctx.world().put(xx, yy, Mat.ICE);
                left--;
            }
        }
    }

    private static boolean near(Body b, int x, int y) {
        return Foes.distance(b, x + 0.5f, y + 0.5f) < 2;
    }

    private boolean inFuse(Shot s) {
        for (EnemyView e : Foes.near(ctx, s.x, s.y, s.spec.flight().fuse())) {
            // Not before it comes no nearer, for the middle of the burst hurts most.
            boolean passing = (e.body().centerX() - s.x) * s.vx + (e.body().centerY() - s.y) * s.vy <= 0;
            if (passing && Foes.sees(ctx, s.x, s.y, e.body())) {
                return true;
            }
        }
        return false;
    }

    /** The nearest enemy on the next step that the shot has not been in, for shots of the player that go on. */
    private int another(Shot s, float nx, float ny) {
        Terrain.Hit at = new Terrain.Hit();
        int found = TargetGroup.NONE;
        for (EnemyView e : ctx.swarm().living()) {
            if (!s.struck.contains(e.id()) && e.health01() > 0 && Sweep.box(e.body(), s.x, s.y, nx, ny, s.spec.radius(), at)
                    && (found == TargetGroup.NONE || at.dist < targetHit.dist)) {
                found = e.id();
                targetHit.x = at.x;
                targetHit.y = at.y;
                targetHit.dist = at.dist;
            }
        }
        return found;
    }

    /** Sends the shot from the body it has struck to the nearest other one it can see. False if there is none. */
    private boolean hop(Shot s) {
        for (EnemyView e : Foes.near(ctx, s.x, s.y, HOP_REACH)) {
            if (s.struck.contains(e.id()) || e.health01() <= 0 || !Foes.sees(ctx, s.x, s.y, e.body())) {
                continue;
            }
            float dx = e.body().centerX() - s.x;
            float dy = e.body().centerY() - s.y;
            float far = Math.max(1, (float) Math.sqrt(dx * dx + dy * dy));
            float speed = (float) Math.sqrt(s.vx * s.vx + s.vy * s.vy);
            s.vx = dx / far * speed;
            s.vy = dy / far * speed;
            s.life = Math.max(s.life, (int) Math.ceil(HOP_REACH / speed / RunContext.DT) + 1);
            s.hops--;
            s.force *= HOP_FADE;
            return true;
        }
        return false;
    }

    /** True when the shot is spent. */
    private boolean strike(Shot s, int target) {
        Spec spec = s.spec;
        ctx.events().cue("vfx.spark", targetHit.x, targetHit.y);
        // An explosive hurts through its blast, which reaches this target in full.
        if (spec.blastRadius() == 0) {
            float speed = Math.max(1, (float) Math.sqrt(s.vx * s.vx + s.vy * s.vy));
            float push = Math.min(80, spec.damage() * 4) / speed;
            boolean pins = spec.sprite().equals(RIVET) || spec.sprite().equals(BOLT);
            boolean deep = pins && ctx.swarm().pin(target) >= PINNED;
            if (spec.flight().frost() > 0 && chilled(target)) {
                ctx.targets().damage(target, new Damage(0, spec.kind(), s.source, 0, 0, Status.FROZEN, FREEZE_SECONDS));
            }
            float amount = spec.damage() * s.force;
            ctx.targets().damage(target, new Damage(deep ? amount * PINNED_FACTOR : amount, spec.kind(), s.source, s.vx * push, s.vy * push,
                    spec.status(), spec.statusSeconds()));
            s.struck.add(target);
            s.x = targetHit.x + 0.5f;
            s.y = targetHit.y + 0.5f;
            if (s.pierces > 0) {
                s.pierces--;
                return false;
            }
            if (s.hops > 0 && hop(s)) {
                return false;
            }
        }
        land(s, targetHit.x + 0.5f, targetHit.y + 0.5f, targetHit.x, targetHit.y);
        return true;
    }

    private boolean chilled(int target) {
        for (EnemyView e : ctx.swarm().living()) {
            if (e.id() == target) {
                return (e.status() & (Status.CHILLED | Status.FROZEN)) == Status.CHILLED;
            }
        }
        return false;
    }

    private boolean meetRock(Shot s) {
        int x = wallHit.x;
        int y = wallHit.y;
        int mat = wallHit.mat;
        ctx.events().cue("vfx.spark", x, y);
        boolean ownMetal = mat == Mat.BUILT_METAL && s.team == Team.FRIENDLY;
        // Before digging, which could remove the very cell that was hit.
        boolean fell = mat == Mat.ICE && icicles.hit(x, y);
        if (s.spec.digEnergy() > 0 && !ownMetal && !fell) {
            dug.clear();
            ctx.terrain().dig(x, y, DIG_RADIUS, s.spec.digEnergy(), dug);
            ctx.loot().mined(dug, Loot.Method.SHOT, x + wallHit.nx, y + wallHit.ny);
        }
        if (s.spec.kind() == Damage.Kind.BULLET) {
            ctx.events().cue("sfx.hit_rock", x, y);
            Kindle.gas(ctx.world(), x + wallHit.nx, y + wallHit.ny, 3);
        }
        if (s.spec.sticks()) {
            s.stuck = true;
            s.vx = 0;
            s.vy = 0;
            s.x = x + wallHit.nx + 0.5f;
            s.y = y + wallHit.ny + 0.5f;
            // The shot may have dug out the very cell it hit; then it sits in that hole.
            s.holdX = x;
            s.holdY = y;
            for (int deeper = 0; deeper < DIG_RADIUS && !Materials.blocks(ctx.world().mat(s.holdX, s.holdY)); deeper++) {
                s.holdX -= wallHit.nx;
                s.holdY -= wallHit.ny;
            }
            if (s.spec.blastRadius() > 0) {
                ctx.events().cue("sfx.satchel_stick", x, y);
            } else {
                s.life = Fence.rod(s.spec) ? Fence.STANDS : STUCK_TICKS;
                if (s.source == TargetGroup.PLAYER && !Fence.rod(s.spec) && ctx.stats().rank("up.oc_rivet") > 0) {
                    charge(s);
                }
            }
            return false;
        }
        if (s.spec.flight().frost() > 0) {
            ice(x + wallHit.nx, y + wallHit.ny);
        }
        land(s, x + wallHit.nx + 0.5f, y + wallHit.ny + 0.5f, x, y);
        return true;
    }

    @Override
    public int detonate(int source) {
        int n = 0;
        for (Shot s : shots) {
            if (s.stuck && !s.spent && s.source == source && s.spec.blastRadius() > 0) {
                explode(s, (int) Math.floor(s.x), (int) Math.floor(s.y));
                s.spent = true;
                n++;
            }
        }
        shots.removeIf(s -> s.spent);
        return n;
    }

    /** @param openX a point in the open beside the impact, where a spill can start */
    private void land(Shot s, float openX, float openY, int x, int y) {
        if (spark(s)) {
            Kindle.at(ctx.world(), x, y, 3, 6);
            Damage flare = new Damage(0, Damage.Kind.FIRE, s.source, 0, 0, Status.BURNING, 0);
            for (EnemyView e : Foes.near(ctx, openX, openY, FLARE)) {
                if ((e.status() & Status.OILED) != 0) {
                    ctx.targets().damage(e.id(), flare);
                }
            }
        }
        for (int i = 0; i < s.spec.spillCells(); i++) {
            ctx.debris().spray(s.spec.spillMat(), openX, openY, rng.range(-90, 90), rng.range(-130, 10));
        }
        if (s.spec.spillCells() > 0 && Materials.KIND[Cell.mat(s.spec.spillMat())] == Kind.POWDER) {
            ctx.events().cue("sfx.shatter", x, y);
        }
        if (s.spec.blastRadius() > 0) {
            explode(s, x, y);
        }
    }

    private void explode(Shot s, int x, int y) {
        Blast b = new Blast(x, y, s.spec.blastRadius(), s.spec.blastPower(), s.spec.damage(), s.source, s.spec.flight().fuse() == 0,
                s.spec.flight().fuse() > 0);
        if (s.spec.status() != 0) {
            // A blast has no effects of its own, so they go ahead of it.
            Damage mark = new Damage(0, s.spec.kind(), s.source, 0, 0, s.spec.status(), s.spec.statusSeconds());
            for (EnemyView e : Foes.near(ctx, x, y, b.radius())) {
                ctx.targets().damage(e.id(), mark);
            }
        }
        ctx.blast(b);
    }

    /** What the public view does not show but decides the future. */
    public int hiddenState() {
        int h = fence.hiddenState();
        for (Shot s : shots) {
            h = ((((h * 31 + s.life) * 31 + s.charge) * 31 + s.pierces) * 31 + s.hops) * 31 + s.struck.hashCode();
        }
        return h;
    }

    @Override
    public int count() {
        return shots.size();
    }

    @Override
    public Spec spec(int i) {
        return shots.get(i).spec;
    }

    @Override
    public Team team(int i) {
        return shots.get(i).team;
    }

    @Override
    public float x(int i) {
        return shots.get(i).x;
    }

    @Override
    public float y(int i) {
        return shots.get(i).y;
    }

    @Override
    public float vx(int i) {
        return shots.get(i).vx;
    }

    @Override
    public float vy(int i) {
        return shots.get(i).vy;
    }
}
