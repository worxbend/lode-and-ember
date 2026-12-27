package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Kind;
import java.util.ArrayList;
import java.util.List;

/** Makes many worlds and prints what each needed. For tuning, not part of the checks. Arguments: first seed, count, and a contract with its tier for that one alone. */
final class SeedSweep {
    private static final String[][] CONTRACTS = {{"msn.haul", "1"}, {"msn.haul", "2"}, {"msn.haul", "3"}, {"msn.haul", "4"},
        {"msn.crucible", "2"}, {"msn.crucible", "3"}, {"msn.crucible", "4"}, {"msn.boilers", "1"}, {"msn.boilers", "2"},
        {"msn.boilers", "3"}, {"msn.boilers", "4"}, {"msn.queen", "4"}, {"first", "1"}};

    private SeedSweep() {}

    /** A different contract for each seed in turn. */
    static RunSpec spec(long seed) {
        String[] c = CONTRACTS[Math.floorMod(seed, CONTRACTS.length)];
        if (c[0].equals("msn.haul") && c[1].equals("4") && Math.floorMod(seed, 2) == 1) {
            // The other ore of that layer, which needs many more veins.
            return new RunSpec(seed, "msn.haul", 4, "res.gold", 170, 1, false);
        }
        return c[0].equals("first") ? RunSpec.first(seed) : WorldPicture.spec(seed, c[0], Integer.parseInt(c[1]));
    }

    public static void main(String[] args) {
        int failed = 0;
        int from = Integer.parseInt(args[0]);
        for (int seed = from; seed < from + Integer.parseInt(args[1]); seed++) {
            RunSpec spec = args.length > 3 ? WorldPicture.spec(seed, args[2], Integer.parseInt(args[3])) : spec(seed);
            List<String> repairs = new ArrayList<>();
            long start = System.nanoTime();
            String problems;
            StringBuilder open = new StringBuilder();
            try {
                LayeredWorldGen.Attempt a = new LayeredWorldGen.Attempt(spec, seed, repairs, _ -> {});
                List<String> found = new ArrayList<>(a.problems);
                found.addAll(ForkChecks.problems(spec, a.world, a.plan, a.places));
                if (found.isEmpty()) {
                    try {
                        WorldChecks.all(spec, a.world, a.places);
                    } catch (AssertionError e) {
                        found.add("" + e.getMessage());
                    }
                }
                problems = found.toString();
                CellWorld w = a.world;
                for (int t = 1; t <= 4; t++) {
                    open.append(String.format(" %.3f", 1 - WorldPicture.share(w, Biomes.BY_TIER.get(t), Kind.SOLID, Kind.POWDER)));
                }
            } catch (Plan.Failed e) {
                problems = e.getMessage();
            }
            failed += problems.equals("[]") ? 0 : 1;
            System.out.println(seed + " " + spec.contractId() + spec.tier() + " " + (System.nanoTime() - start) / 1_000_000 + " ms"
                    + open + (repairs.isEmpty() ? "" : " repairs " + repairs) + (problems.equals("[]") ? "" : " PROBLEMS " + problems));
        }
        System.out.println(failed + " failed");
    }
}
