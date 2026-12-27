package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.scenario.Scenario;
import java.lang.management.ManagementFactory;
import java.util.List;

/**
 * Wakes the Deep at every gate of a layer and prints where embershards open and what looking for them costs. For tuning, not part of the
 * checks. Arguments: first seed, seeds, tier.
 */
final class ShardSweep {
    private ShardSweep() {}

    public static void main(String[] args) {
        long first = Long.parseLong(args[0]);
        int tier = Integer.parseInt(args[2]);
        for (long seed = first; seed < first + Integer.parseInt(args[1]); seed++) {
            int gates;
            int i = 0;
            do {
                try (Expedition run = Scenario.named("sweep", "").withSpec(new RunSpec(seed, "msn.haul", tier, "res.gold", 40, 1, false)).start(seed)) {
                    List<Place> all = run.layout().places(Place.Type.GATE).stream().filter(g -> g.tier() == tier).toList();
                    gates = all.size();
                    Place gate = all.get(i++);
                    run.player().teleport(gate.x(), gate.y());
                    run.loot().stow("res.gold", 40);
                    long worst = 0;
                    for (int t = 0; t < 420 && run.shards().opened() == 0; t++) {
                        run.player().heal(200);
                        long before = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
                        run.phases().shards().tick();
                        worst = Math.max(worst, ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - before);
                        run.tick(PlayerInput.NONE);
                    }
                    int ground = run.layout().groundY();
                    System.out.printf("seed %d T%d %s at %d: %d shards %s, dearest search tick %.1f ms%n", seed, tier, gate.ref(), gate.y() - ground,
                            run.shards().opened(), run.markers().stream().filter(m -> m.type().equals("shard")).map(m -> m.x() + "," + (m.y() - ground)).toList(),
                            worst / 1e6);
                }
            } while (i < gates);
        }
    }
}
