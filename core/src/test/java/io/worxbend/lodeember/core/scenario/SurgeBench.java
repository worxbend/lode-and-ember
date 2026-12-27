package io.worxbend.lodeember.core.scenario;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.run.Expedition;

/**
 * How near the ember tide comes: plays contracts with {@link Miner} until the siege begins and prints the flight. Arguments: contract,
 * tier, first seed, seeds, and optionally a condition. For tuning, not part of the checks.
 */
final class SurgeBench {
    private SurgeBench() {}

    public static void main(String[] args) {
        int tier = Integer.parseInt(args[1]);
        long first = Long.parseLong(args[2]);
        for (long seed = first; seed < first + Integer.parseInt(args[3]); seed++) {
            System.out.println(args[0] + " T" + tier + " seed " + seed + ": " + play(args[0], tier, seed, args.length > 4 ? args[4] : null));
        }
    }

    /** Of this thread alone, so that a busy machine does not count. */
    private static long cpu() {
        return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
    }

    private static String play(String contract, int tier, long seed, String condition) {
        try (Expedition run = PlayScenarios.contract("bench", contract, tier, null, condition).start(seed)) {
            Miner miner = new Miner();
            float least = Float.MAX_VALUE;
            float[] hurt = {0};
            int woke = -1;
            int depth = 0;
            int near = 0;
            int t = 0;
            String spots = "";
            long worst = 0;
            for (; t < 60 * 60 * 25 && !run.phase().ended() && run.phase() != RunPhase.SIEGE; t++) {
                var input = miner.input(t, run);
                long before = cpu();
                run.tick(input);
                worst = run.phase() == RunPhase.SURGE && woke > 0 ? Math.max(worst, cpu() - before) : worst;
                if (spots.isEmpty() && run.shards().opened() > 0) {
                    spots = "after " + (t - woke) + " ticks at " + run.markers().stream().filter(m -> m.type().equals("shard"))
                            .map(m -> m.x() + "," + (m.y() - run.layout().groundY())).toList();
                }
                // Honest in the flight, helped on the way to it: this is about the flight.
                if (run.phase() != RunPhase.SURGE) {
                    run.player().heal(0.2f);
                }
                run.drain(e -> {
                    if (e instanceof GameEvent.PlayerHurt h && run.phase() == RunPhase.SURGE) {
                        hurt[0] += h.amount();
                    }
                });
                if (run.phase() == RunPhase.SURGE) {
                    float foot = run.player().body().footY();
                    if (woke < 0) {
                        woke = t;
                        depth = Math.round(foot) - run.layout().groundY();
                    }
                    float gap = run.tideY() - foot;
                    least = Math.min(least, gap);
                    near += gap < 300 ? 1 : 0;
                }
            }
            return woke < 0 ? "no surge, " + run.phase() + " after " + t / 3600 + " min"
                    : "woke at %d m, flight %.0f s, closest %.0f, under 300 px for %d s, hurt %.0f, then %s".formatted(depth, (t - woke) / 60f, least,
                            near / 60, hurt[0], run.phase()) + ", shards " + run.shards().carried() + " of " + run.shards().opened() + " " + spots + ", slowest tick " + worst / 100_000 / 10f + " ms";
        }
    }
}
