package io.worxbend.lodeember.core.scenario;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Director;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.run.Expedition;
import java.lang.reflect.Method;

/**
 * How fast somebody gets up who climbs steadily with the starting tank, digs where that is the way and uses no gate: the measure for the
 * slowest pace of the ember tide. Arguments: tier, first seed, seeds, share of the tank that embershards take, and optionally a
 * condition; with Heavy ore the bag is full. For tuning, not part of the checks.
 */
final class ClimbBench {
    /** Of climb, all of it out of the layer it starts in. */
    private static final int WAY = 900;
    private static final int WINDOW = 30 * 60;

    private ClimbBench() {}

    /** What embershards do to the tank; the sheet belongs to another package. */
    private static void load(Expedition run, float share) throws ReflectiveOperationException {
        Method sheet = Expedition.class.getDeclaredMethod("sheet");
        sheet.setAccessible(true);
        Object all = sheet.invoke(run);
        Method load = all.getClass().getDeclaredMethod("load", Stat.class, float.class);
        load.setAccessible(true);
        load.invoke(all, Stat.JET_FUEL, -share);
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        int tier = Integer.parseInt(args[0]);
        long first = Long.parseLong(args[1]);
        float tank = Float.parseFloat(args[3]);
        for (long seed = first; seed < first + Integer.parseInt(args[2]); seed++) {
            RunSpec spec = new RunSpec(seed, "msn.haul", tier, "res.gold", 400, 1, false);
            if (args.length > 4) {
                spec = spec.withCondition(args[4]);
            }
            try (Expedition run = Scenario.named("climb", "").withSpec(spec).start(seed)) {
                Place gate = run.layout().places(Place.Type.GATE).stream().filter(g -> g.tier() == tier).reduce((a, b) -> b).orElseThrow();
                run.player().teleport(gate.x(), gate.y());
                run.director().mode(Director.Mode.OFF);
                load(run, tank);
                if (args.length > 4) {
                    ((RunContext) run).loot().stow("res.gold", 400);
                }
                Miner miner = new Miner();
                miner.onFoot = true;
                float start = run.player().body().footY();
                float best = start;
                float[] rows = new float[60 * 60 * 10];
                int t = 0;
                float worst = Float.MAX_VALUE;
                for (; t < rows.length && best > start - WAY && !run.phase().ended(); t++) {
                    run.command(new Command.SkipCards());
                    run.player().heal(200);
                    run.tick(miner.input(t, run));
                    best = Math.min(best, run.player().body().footY());
                    rows[t] = best;
                    if (t >= WINDOW) {
                        worst = Math.min(worst, (rows[t - WINDOW] - best) / 30);
                    }
                }
                System.out.printf("T%d seed %d tank -%.2f %s: %.0f px in %.0f s, %.1f px/s, worst half minute %.1f px/s%n", tier, seed, tank,
                        args.length > 4 ? args[4] : "", start - best, t / 60f, (start - best) * 60 / t, worst);
            }
        }
    }
}
