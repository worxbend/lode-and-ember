package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.Projectiles.Flight;
import io.worxbend.lodeember.core.api.Projectiles.Spec;
import io.worxbend.lodeember.core.api.Status;
import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.Mat;

/**
 * Puts an ore load on a shot, game-design.md 11.1: whatever a weapon or a fitting fires goes through here, so every load
 * works with every one of them. Weapons that fire no shots look the load up in their {@link Round}.
 */
final class Charge {
    private static final int BURST_RADIUS = 9;
    private static final float BURST_POWER = 6;
    private static final int LEAPS = 2;
    private static final float FROST_SECONDS = 1.5f;
    // What the blast of a loaded shell has more than others, carried out by Shellfire.
    private static final int SHELL_OIL = 10;
    private static final int SHELL_CRYO = 14;
    private static final int SHELL_BOLTS = 3;
    private static final float SHELL_RADIUS = 6;
    private static final float SHELL_FORCE = 1.15f;

    private Charge() {}

    /**
     * @param spills true for the shots that also leave cells behind. Fire on the floor is what kills crowds, so few do
     */
    static Spec of(Spec s, String load, boolean spills) {
        if (load == null) {
            return s;
        }
        if (s.blastRadius() > 0) {
            return shell(s, load, 1);
        }
        Flight f = new Flight(s.flight().pierces(), s.flight().hops(), s.flight().fuse(), load);
        return switch (load) {
            case Loads.FIRE -> new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage(), s.kind(), Status.BURNING, 0, s.sticks(),
                    s.digEnergy(), s.blastRadius(), s.blastPower(), Mat.OIL | Cell.BURNING, spills ? 1 : 0, f);
            case Loads.JUMP -> s.with(new Flight(f.pierces(), LEAPS, f.fuse(), load));
            // It must not stick: a stuck shot with a blast is a satchel charge.
            case Loads.BURST -> new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage(),
                    Damage.Kind.BLAST, s.status(), s.statusSeconds(), false, 0, BURST_RADIUS, BURST_POWER, s.spillMat(), s.spillCells(), f);
            case Loads.FROST -> new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage(), s.kind(), Status.CHILLED | Status.FROZEN,
                    FROST_SECONDS, s.sticks(), s.digEnergy(), s.blastRadius(), s.blastPower(), Mat.CRYO, spills ? 1 : 0, f);
            default -> s;
        };
    }

    /**
     * A shot that explodes. What its blast throws out stands in {@code hops}, which such a shot has no other use for.
     *
     * @param shells of one shot, which share the load: a card that splits the shell must not triple the ore
     */
    static Spec shell(Spec s, String load, int shells) {
        if (load == null) {
            return s;
        }
        int thrown = switch (load) {
            case Loads.FIRE -> SHELL_OIL;
            case Loads.FROST -> SHELL_CRYO;
            case Loads.JUMP -> SHELL_BOLTS;
            default -> 0;
        };
        int status = switch (load) {
            case Loads.FIRE -> Status.BURNING;
            case Loads.FROST -> Status.CHILLED | Status.FROZEN;
            default -> s.status();
        };
        float seconds = load.equals(Loads.FROST) ? FROST_SECONDS : load.equals(Loads.FIRE) ? 0 : s.statusSeconds();
        // By area, so that three small blasts gain as much ground as one large.
        int wider = load.equals(Loads.BURST) ? Math.round(SHELL_RADIUS / (float) Math.sqrt(shells)) : 0;
        return new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage() * (wider > 0 ? SHELL_FORCE : 1), s.kind(),
                status, seconds, s.sticks(), s.digEnergy(),
                s.blastRadius() + wider, s.blastPower(), s.spillMat(), s.spillCells(),
                new Flight(s.flight().pierces(), (thrown + shells - 1) / shells, s.flight().fuse(), load));
    }

    /** What a weapon without shots of its own puts on every body it strikes, 0 for nothing. */
    static int touch(String load) {
        return Loads.FIRE.equals(load) ? Status.BURNING : Loads.FROST.equals(load) ? Status.CHILLED : 0;
    }
}
