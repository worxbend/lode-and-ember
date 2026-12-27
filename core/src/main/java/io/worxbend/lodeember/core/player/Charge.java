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

    private Charge() {}

    /**
     * @param spills true for the shots that also leave cells behind. Fire on the floor is what kills crowds, so few do
     */
    static Spec of(Spec s, String load, boolean spills) {
        if (load == null) {
            return s;
        }
        Flight f = new Flight(s.flight().pierces(), s.flight().hops(), s.flight().fuse(), load);
        return switch (load) {
            case Loads.FIRE -> new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage(), s.kind(), Status.BURNING, 0, s.sticks(),
                    s.digEnergy(), s.blastRadius(), s.blastPower(), Mat.OIL | Cell.BURNING, spills ? 1 : 0, f);
            case Loads.JUMP -> s.with(new Flight(f.pierces(), LEAPS, f.fuse(), load));
            // It must not stick: a stuck shot with a blast is a satchel charge.
            case Loads.BURST -> s.blastRadius() > 0 ? s.with(f) : new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage(),
                    Damage.Kind.BLAST, s.status(), s.statusSeconds(), false, 0, BURST_RADIUS, BURST_POWER, s.spillMat(), s.spillCells(), f);
            case Loads.FROST -> new Spec(s.sprite(), s.gravity(), s.radius(), s.lifeTicks(), s.damage(), s.kind(), Status.CHILLED | Status.FROZEN,
                    FROST_SECONDS, s.sticks(), s.digEnergy(), s.blastRadius(), s.blastPower(), Mat.CRYO, spills ? 1 : 0, f);
            default -> s;
        };
    }
}
