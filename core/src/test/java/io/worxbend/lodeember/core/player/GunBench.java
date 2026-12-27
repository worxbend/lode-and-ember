package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.EnemyView;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.RunSpec;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Seconds one weapon takes, plain, fitted, and with one loaded magazine at the start. The player stands still, aims at the
 * nearest and cannot die. Arguments: hazard, worlds, Forge level, then a part of the ids to look at (all if left out), for example
 * {@code 2 6 1 rivet scatter}. Splits well into processes, one weapon each.
 */
final class GunBench {
    private static final int LIMIT = 40 * 60;

    /** What comes at the player. */
    enum Fight { CROWD, LODEBACK, RIMEBACK }

    private GunBench() {}

    public static void main(String[] args) {
        int hazard = args.length > 0 ? Integer.parseInt(args[0]) : 2;
        int worlds = args.length > 1 ? Integer.parseInt(args[1]) : 6;
        int forge = args.length > 2 ? Integer.parseInt(args[2]) : 1;
        List<String> wanted = Arrays.asList(args).subList(Math.min(3, args.length), args.length);
        for (WeaponDef w : Weapons.ALL.all()) {
            if (!wanted.isEmpty() && wanted.stream().noneMatch(w.id()::contains)) {
                continue;
            }
            line(w.id(), null, null, hazard, worlds, forge);
            line(w.id(), Fittings.of(w.id()).id(), null, hazard, worlds, forge);
            Loads.ALL.all().stream().filter(l -> l.fits(w.id())).forEach(l -> {
                line(w.id(), null, l.id(), hazard, worlds, forge);
                line(w.id(), Fittings.of(w.id()).id(), l.id(), hazard, worlds, forge);
            });
        }
    }

    static void line(String gun, String fitting, String load, int hazard, int worlds, int forge) {
        System.out.printf("%-15s %-13s %-15s crowd %5.1f  lodeback %5.1f  rimeback %5.1f%n", gun, fitting == null ? "" : fitting,
                load == null ? "" : load, seconds(gun, fitting, load, Fight.CROWD, hazard, worlds, forge),
                seconds(gun, fitting, load, Fight.LODEBACK, hazard, worlds, forge),
                seconds(gun, fitting, load, Fight.RIMEBACK, hazard, worlds, forge));
    }

    /** Mean over some worlds; 40 stands for never. */
    static float seconds(String gun, String fitting, String load, Fight fight, int hazard, int worlds, int forge) {
        int ticks = 0;
        for (int seed = 1; seed <= worlds; seed++) {
            ticks += clear(gun, fitting, load, fight, hazard, seed, forge);
        }
        return ticks / 60f / worlds;
    }

    private static int clear(String gun, String fitting, String load, Fight fight, int hazard, long seed, int forge) {
        try (Stage s = new Stage(RunSpec.first(seed).withHazard(hazard), Map.of("bld.forge", forge))) {
            s.run.director().mode(Director.Mode.OFF);
            s.run.player().equip(0, gun);
            s.run.player().fit(gun, fitting);
            if (load != null) {
                s.run.player().pack(0, load);
                s.hold(PlayerInput.LOAD).ticks(1).hold(0).ticks(32);
            }
            if ("fit.fence".equals(fitting)) {
                // Whoever has rods sets them before the others come.
                s.aim(50, 11).hold(PlayerInput.FIRE).ticks(1).hold(0).ticks(64).aim(-50, 11).hold(PlayerInput.FIRE).ticks(1).hold(0).ticks(5);
            }
            for (int i = 0; i < 20 && fight == Fight.CROWD; i++) {
                s.run.swarm().spawn("enm.skitterling", i < 11 ? 212 + i * 8 : 6 + (i - 11) * 10, 310);
            }
            for (int i = 0; i < 3 && fight == Fight.CROWD; i++) {
                s.run.swarm().spawn("enm.borer", i == 2 ? 40 : 240 + i * 40, 296);
            }
            if (fight != Fight.CROWD) {
                s.run.swarm().spawn(fight == Fight.LODEBACK ? "enm.lodeback" : "enm.rimeback", 270, Stage.FLOOR);
            }
            for (int t = 0; t < LIMIT; t++) {
                List<? extends EnemyView> left = s.run.enemies();
                if (left.isEmpty()) {
                    return t;
                }
                s.run.player().shield(1);
                while (!s.run.offer().isEmpty()) {
                    s.run.command(new Command.SkipCards());
                }
                EnemyView near = left.getFirst();
                for (EnemyView e : left) {
                    near = far(s, e) < far(s, near) ? e : near;
                }
                s.aim(near.body().centerX() - s.body().centerX(), near.body().centerY() - s.body().centerY());
                boolean fire = far(s, near) < 150;
                if ("fit.nozzle".equals(fitting)) {
                    // Pours for half a second, then lets go.
                    fire &= t % 45 < 33;
                }
                s.hold(fire ? PlayerInput.FIRE : 0).ticks(1);
                s.events.clear();
            }
            return LIMIT;
        }
    }

    private static float far(Stage s, EnemyView e) {
        float dx = e.body().centerX() - s.body().centerX();
        float dy = e.body().centerY() - s.body().centerY();
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
