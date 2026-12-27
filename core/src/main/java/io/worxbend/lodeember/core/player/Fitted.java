package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.Projectiles.Flight;
import io.worxbend.lodeember.core.api.Projectiles.Spec;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.api.TargetGroup;
import io.worxbend.lodeember.core.api.Team;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.combat.Foes;
import io.worxbend.lodeember.core.phys.Terrain;
import java.util.Arrays;

/**
 * The shots of weapons that carry a fitting, game-design.md 11.2. How often they fire and how many rounds they take stands
 * in {@link Fittings}; every shot they launch gets its ore load from {@link Charge}, like those of plain weapons.
 */
final class Fitted {
    // Through Bolts: twice the damage of a rivet.
    private static final float BOLT = 2;
    private static final float BOLT_ENERGY = 10;
    private static final int PASSES = 2;
    // Double Trigger.
    private static final int PELLETS = 14;
    private static final float LEAP = 200;
    /** No shot makes its owner rise faster than this. */
    private static final float LEAP_LIMIT = 320;
    // Air Fuse.
    private static final int FUSE = 14;
    private static final float AIR_RADIUS = 32;
    private static final float AIR_POWER = 4;
    private static final float CLUSTER_RADIUS = 20;
    // Raw Nozzle.
    private static final int POUR = 8;
    private static final float POUR_REACH = 110;
    /** Fire makes the stream as much longer as that of the plain sprayer. */
    private static final float FIRE_REACH = 40;
    /** Ticks the trigger is held before oil comes: a click throws only the spark. */
    private static final int CLICK = 9;
    private static final float SPARK = 5;
    /** Of a mere click: ten clicks a second must not be the best way to use it. */
    private static final float CLICK_SPARK = 1.5f;
    /** Drops of flame that fall from where it hits, down to the oil on the floor. */
    private static final int SPARK_CELLS = 3;
    private static final float SPARK_SPEED = 230;
    /** With coal the spark is a handful of burning lumps: more fire, and a harder blow. */
    private static final int COAL_CELLS = 6;
    private static final float COAL_FORCE = 2;
    // Icicle Press: in shares of one tick of the plain stream, 45 damage.
    private static final float ICICLE = 11.25f;
    private static final float ICICLE_SPEED = 420;
    private static final float ICICLE_REACH = 260;
    private static final float ICICLE_CHILL = 3;
    private static final int ICICLE_FROST = 8;
    /** Rimeglass makes it so hard that it goes through as many bodies: to freeze one is what it does without. */
    private static final int ICICLE_PASSES = 2;
    // Fence Rods: half a bolt every quarter of a second.
    private static final float ROD = 0.5f;
    private static final float ROD_SPEED = 700;
    private static final int ROD_EVERY = 60;

    private final Firing gun;
    private final RunContext ctx;
    private final Terrain.Hit inWay = new Terrain.Hit();
    /** Ticks the trigger of the nozzle has been held, and whether a spark is due when it is let go. */
    private int held;
    private boolean sparks;
    /** Oil has flowed since the trigger was pressed. */
    private boolean poured;
    private String sparkLoad;
    private float sparkDamage;
    /** Ticks until the coil can throw the next rod. */
    private int rodWait;

    Fitted(Firing gun) {
        this.gun = gun;
        ctx = gun.ctx;
    }

    /**
     * @param damage of one hit of the plain weapon, with all bonuses
     * @return false if this fitting has no shot of its own, so the plain weapon fires
     */
    boolean shoot(WeaponDef def, Round with, Aim aim, float damage) {
        switch (with.fitting()) {
            case "fit.bolts" -> bolt(def, with, aim, damage);
            case "fit.double" -> both(def, with, aim, damage);
            case "fit.air_fuse" -> airFuse(def, with, aim, damage);
            case "fit.nozzle" -> pour(with, aim, damage);
            case "fit.icicle" -> icicle(with, aim, damage);
            case "fit.fence" -> {
                return rod(def, with, aim, damage);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void fire(Spec spec, Aim aim, float vx, float vy) {
        float start = Foes.muzzle(ctx, aim.x(), aim.y(), aim.dx(), aim.dy(), Firing.MUZZLE);
        ctx.projectiles().fire(spec, Team.FRIENDLY, TargetGroup.PLAYER, aim.atX(start), aim.atY(start), vx, vy);
    }

    private static int life(float reach, float speed) {
        return Math.max(1, Math.round(reach / speed / RunContext.DT));
    }

    private void bolt(WeaponDef def, Round with, Aim aim, float damage) {
        int status = gun.rollStatus();
        Spec s = new Spec("shot.bolt", 0, 1.5f, life(def.reach(), def.speed()), damage * BOLT, Damage.Kind.BULLET, status, Firing.seconds(status),
                true, BOLT_ENERGY, 0, 0, Mat.AIR, 0, new Flight(PASSES, 0, 0, null));
        // Two rounds a shot, so counting by three would never or always come out even: every other bolt spills.
        fire(Charge.of(s, with.load(), with.left() % 4 < 2), aim, aim.dx() * def.speed(), aim.dy() * def.speed());
        ctx.events().cue("sfx.bolt_shot", aim.x(), aim.y());
    }

    private void both(WeaponDef def, Round with, Aim aim, float damage) {
        int blown = gun.gust(aim);
        int pellets = PELLETS + (gun.has("up.oc_scatter") ? Math.min(Firing.MORE_PELLETS, blown / Firing.CELLS_PER_PELLET) : 0);
        for (int i = 0; i < pellets; i++) {
            float angle = (2f * i / (pellets - 1) - 1) * Firing.SCATTER + gun.rng.range(-0.03f, 0.03f);
            int status = gun.rollStatus();
            Spec s = new Spec("shot.pellet", 0, 1, life(def.reach(), def.speed()), damage, Damage.Kind.BULLET, status, Firing.seconds(status),
                    false, def.digEnergy(), 0, 0, Mat.AIR, 0);
            boolean third = i % 3 == 0;
            fire(Charge.of(s, third || !with.loaded(Loads.BURST) ? with.load() : null, third), aim, aim.turnedX(angle) * def.speed(),
                    aim.turnedY(angle) * def.speed());
        }
        float rising = Math.min(gun.body.vy, -LEAP_LIMIT);
        gun.kick(aim, LEAP);
        gun.body.vy = Math.max(gun.body.vy, rising);
        gun.body.onGround &= gun.body.vy >= 0;
        ctx.events().cue("sfx.double_shot", aim.x(), aim.y());
    }

    private void airFuse(WeaponDef def, Round with, Aim aim, float damage) {
        float dx = aim.targetX() - aim.atX(Firing.MUZZLE);
        float dy = aim.targetY() - aim.atY(Firing.MUZZLE);
        float[] v = Firing.lob(dx, dy, def.speed(), aim);
        // The time to the aim point, where it bursts at the latest. Straight up or down the arc has no width to go by.
        int life = Math.abs(dx) < 4 ? life(Math.abs(dy), def.speed()) : life(Math.abs(dx), Math.abs(v[0]));
        boolean cluster = gun.has("up.oc_mortar");
        int radius = Math.round((cluster ? CLUSTER_RADIUS : AIR_RADIUS) * ctx.stats().get(Stat.BLAST_RADIUS));
        int shells = cluster ? Firing.CLUSTER : 1;
        for (int i = 0; i < shells; i++) {
            float turn = (i - (shells - 1) / 2f) * Firing.CLUSTER_ANGLE;
            float cos = (float) StrictMath.cos(turn);
            float sin = (float) StrictMath.sin(turn);
            int status = gun.rollStatus();
            Spec s = new Spec("shot.shell", Firing.SHELL_WEIGHT, 2, Math.min(240, life), damage * (cluster ? Firing.CLUSTER_DAMAGE : 1),
                    Damage.Kind.BLAST, status, Firing.seconds(status), false, 0, radius, AIR_POWER, Mat.AIR, 0, new Flight(0, 0, FUSE, null));
            fire(Charge.shell(s, with.load(), shells), aim, v[0] * cos - v[1] * sin, v[0] * sin + v[1] * cos);
        }
        gun.kick(aim, Firing.MORTAR_KICK);
        ctx.events().cue("sfx.mortar_shot", aim.x(), aim.y());
    }

    private void pour(Round with, Aim aim, float damage) {
        sparks = true;
        sparkLoad = with.load();
        poured |= held >= CLICK;
        sparkDamage = damage * (poured ? SPARK : CLICK_SPARK);
        float reach = gun.reachOf(aim, POUR_REACH + (with.loaded(Loads.FIRE) ? FIRE_REACH : 0));
        if (held < CLICK || reach <= Firing.MUZZLE + 2) {
            return;
        }
        for (EnemyView e : Foes.cone(ctx, aim.x(), aim.y(), aim.dx(), aim.dy(), reach, 3, 0.18f)) {
            ctx.targets().damage(e.id(), new Damage(0, Damage.Kind.CRUSH, TargetGroup.PLAYER, 0, 0, Status.OILED, 0));
        }
        float far = with.loaded(Loads.FIRE) ? 1.2f : 1;
        for (int i = 0; i < POUR; i++) {
            float angle = gun.rng.range(-0.1f, 0.1f);
            float speed = gun.rng.range(190, 265) * far;
            ctx.debris().spray(Mat.OIL, aim.atX(Firing.MUZZLE), aim.atY(Firing.MUZZLE), aim.turnedX(angle) * speed, aim.turnedY(angle) * speed - 30);
        }
        ctx.events().cue("sfx.oil_pour", aim.x(), aim.y());
    }

    /** Flies like the oil did, so it comes down where that lies. */
    private void spark(Aim aim) {
        boolean coal = poured && Loads.FIRE.equals(sparkLoad);
        Spec s = Charge.of(new Spec("shot.flame", 1, 1, 240, sparkDamage, Damage.Kind.FIRE, Status.BURNING, 0, false, 0, 0, 0,
                Mat.AIR, 0), sparkLoad, true);
        fire(new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage() * (coal ? COAL_FORCE : 1), s.kind(), s.status(),
                s.statusSeconds(), false, 0, 0, 0,
                Mat.OIL | Cell.BURNING, coal ? COAL_CELLS : SPARK_CELLS, s.flight()), aim, aim.dx() * SPARK_SPEED, aim.dy() * SPARK_SPEED - 30);
        ctx.events().cue("sfx.nozzle_spark", aim.x(), aim.y());
    }

    private void icicle(Round with, Aim aim, float damage) {
        Spec s = Charge.of(new Spec("shot.ice_bolt", 0, 1.5f, life(ICICLE_REACH, ICICLE_SPEED), damage * ICICLE, Damage.Kind.COLD, Status.CHILLED,
                ICICLE_CHILL, false, 0, 0, 0, Mat.AIR, 0), with.load(), true);
        Flight f = s.flight();
        fire(s.with(new Flight(with.loaded(Loads.FROST) ? ICICLE_PASSES : 0, f.hops(), f.fuse(), f.load(), ICICLE_FROST)), aim, aim.dx() * ICICLE_SPEED, aim.dy() * ICICLE_SPEED);
        ctx.events().cue("sfx.icicle_shot", aim.x(), aim.y());
    }

    /** A rod for rock in reach if nobody stands in the way, else the coil shoots as ever. */
    private boolean rod(WeaponDef def, Round with, Aim aim, float damage) {
        float reach = gun.reachOf(aim, def.reach());
        if (rodWait > 0 || reach >= def.reach()
                || ctx.targets().sweep(Team.FRIENDLY, aim.x(), aim.y(), aim.atX(reach - 1), aim.atY(reach - 1), 2, inWay) > 0) {
            return false;
        }
        rodWait = ROD_EVERY;
        Spec s = new Spec("shot.rod", 0, 1, life(def.reach() + 10, ROD_SPEED), damage * ROD, Damage.Kind.ARC, 0, 0, true, 0, 0, 0, Mat.AIR, 0);
        fire(Charge.of(s, with.load(), false), aim, aim.dx() * ROD_SPEED, aim.dy() * ROD_SPEED);
        ctx.events().cue("sfx.rod_shot", aim.x(), aim.y());
        return true;
    }

    /**
     * Every tick for the weapon in hand, after its shot: for what happens when the trigger is let go or goes on by itself.
     *
     * @param fitting of that weapon, null for none
     * @param trigger true while fire is held and the hands are free
     * @param ready false while it reloads
     */
    void tick(WeaponDef def, String fitting, boolean trigger, boolean ready, Aim aim) {
        rodWait = Math.max(0, rodWait - 1);
        if (!"fit.nozzle".equals(fitting)) {
            held = 0;
            sparks = false;
            poured = false;
        } else if (trigger && ready) {
            held++;
        } else {
            if (sparks) {
                spark(aim);
            }
            held = 0;
            sparks = false;
            poured = false;
        }
    }

    /** What the views do not show and decides the future. */
    int hiddenState() {
        return Arrays.hashCode(new int[] {Math.min(held, CLICK), sparks ? 1 : 0, poured ? 1 : 0, sparkLoad == null ? 0 : sparkLoad.hashCode(),
                Float.floatToIntBits(sparkDamage), rodWait});
    }
}
