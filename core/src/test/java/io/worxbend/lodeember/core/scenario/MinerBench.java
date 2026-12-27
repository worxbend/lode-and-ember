package io.worxbend.lodeember.core.scenario;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.PlayerView;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.player.Fittings;
import io.worxbend.lodeember.core.run.Expedition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Plays contracts with {@link Miner} and prints how it went. Arguments: contract, tier, first seed, seeds, health per second given, then
 * words in any order: {@code cond.*} sets a condition, {@code wpn.*} is carried beside the Rivet Gun, {@code fit.*} puts that
 * part on its weapon, {@code packed} loads packed magazines
 * when many are in view and {@code unpacked} takes none along; any other word makes the run talk.
 */
final class MinerBench {
    record Result(RunPhase end, float minutes, Map<String, Float> marks, float hurt, int kills, int level, Feel feel, Pace pace, String killed, String where) {}

    /** What the time before the siege is like: kills, enemies in view on average, share of time with any, longest calm in seconds. */
    record Feel(int kills, float inView, float busy, int calm) {
        @Override
        public String toString() {
            return "before siege: kills %d, in view %.1f, busy %.0f%%, longest calm %d s".formatted(kills, inView, busy * 100, calm);
        }
    }

    /** Rewards on the clock, in seconds: first ore, first kill, every level-up. And how much of the glimmer was picked up. */
    private static final class Pace {
        float ore = -1;
        float kill = -1;
        final List<Integer> levels = new ArrayList<>();
        int collected;
        int left;
        float lowest = 1;

        void see(GameEvent e, float second) {
            switch (e) {
                case GameEvent.PickedUp p when p.resourceId().equals("res.glimmer") -> collected += p.units();
                case GameEvent.PickedUp _ -> ore = ore < 0 ? second : ore;
                case GameEvent.EnemyKilled _ -> kill = kill < 0 ? second : kill;
                case GameEvent.LevelUp _ -> levels.add(Math.round(second));
                default -> { }
            }
        }

        @Override
        public String toString() {
            return "first ore %.0f s, first kill %.0f s, levels at %s, glimmer %d of %d, lowest health %.0f%%".formatted(ore, kill, levels,
                    collected, collected + left, lowest * 100);
        }
    }

    private MinerBench() {}

    public static void main(String[] args) {
        int tier = Integer.parseInt(args[1]);
        long first = Long.parseLong(args[2]);
        for (long seed = first; seed < first + Integer.parseInt(args[3]); seed++) {
            long start = System.nanoTime();
            List<String> words = List.of(args).subList(5, args.length);
            String condition = words.stream().filter(w -> w.startsWith("cond.")).findFirst().orElse(null);
            boolean talk = words.stream().anyMatch(w -> !w.startsWith("cond.") && !w.startsWith("fit.") && !w.startsWith("wpn.") && !w.endsWith("packed"));
            Result r = play(args[0], tier, condition, seed, Float.parseFloat(args[4]), talk, words);
            System.out.printf("%s T%d seed %d: %s after %.1f min, hurt %.0f, kills %d, level %d, %s, %s, killed %s, %s %s (%.0f s)%n", condition == null ? args[0] : args[0] + "+" + condition.substring(5),
                    tier, seed, r.end,
                    r.minutes, r.hurt, r.kills, r.level, r.feel, r.pace, r.killed, r.marks, r.where, (System.nanoTime() - start) / 1e9);
        }
    }

    /**
     * @param condition of the contract, or null
     * @param aid health given back per second, 0 for an honest run
     */
    static Result play(String contract, int tier, String condition, long seed, float aid, boolean talk) {
        return play(contract, tier, condition, seed, aid, talk, List.of());
    }

    private static Result play(String contract, int tier, String condition, long seed, float aid, boolean talk, List<String> words) {
        try (Expedition run = PlayScenarios.contract("bench", contract, tier, null, condition).start(seed)) {
            Miner miner = new Miner();
            miner.unpacked = words.contains("unpacked");
            for (String word : words) {
                if (word.startsWith("wpn.")) {
                    run.player().equip(1, "wpn.rivet_gun");
                    run.player().equip(0, word);
                }
                if (word.startsWith("fit.")) {
                    run.player().fit(Fittings.ALL.get(word).weapon(), word);
                }
            }
            int used = 0;
            Map<String, Float> marks = new TreeMap<>();
            Map<String, Float> hurt = new HashMap<>();
            Map<String, Integer> killed = new TreeMap<>();
            int t = 0;
            int out = 0;
            int seen = 0;
            int busy = 0;
            int calm = 0;
            int longest = 0;
            int before = 0;
            Pace pace = new Pace();
            for (; t < 60 * 60 * 30 && !run.phase().ended(); t++) {
                PlayerInput in = miner.input(t, run);
                if (words.contains("packed") && emergency(run)) {
                    in = new PlayerInput(in.buttons() | PlayerInput.LOAD, in.aimX(), in.aimY());
                }
                long full = run.player().pockets().stream().filter(Objects::nonNull).count();
                run.tick(in);
                used += !run.phase().ended() && run.player().pockets().stream().filter(Objects::nonNull).count() < full ? 1 : 0;
                run.player().heal(aid / 60);
                float minute = t / 3600f;
                pace.lowest = Math.min(pace.lowest, run.player().health() / run.player().maxHealth());
                if (run.phase() == RunPhase.OBJECTIVE || run.phase() == RunPhase.SURGE) {
                    int near = inView(run);
                    out++;
                    seen += near;
                    busy += near > 0 ? 1 : 0;
                    calm = near > 0 ? 0 : calm + 1;
                    longest = Math.max(longest, calm);
                    before = run.summary().kills();
                }
                run.drain(e -> {
                    pace.see(e, minute * 60);
                    if (e instanceof GameEvent.PhaseChanged p) {
                        marks.put(p.to().name(), minute);
                    } else if (e instanceof GameEvent.PlayerHurt h) {
                        hurt.merge(h.kind().name(), h.amount(), Float::sum);
                        if (talk) {
                            System.out.printf("  %.2f %s %.0f, health %.0f, near: %s%n", minute, h.kind(), h.amount(), run.player().health(), near(run));
                        }
                    } else if (e instanceof GameEvent.EnemyKilled k) {
                        killed.merge(k.type().substring(4), 1, Integer::sum);
                    } else if (talk && (e instanceof GameEvent.GatePowered || e instanceof GameEvent.Teleported || e instanceof GameEvent.Notice)) {
                        System.out.printf("  %.2f %s%n", minute, e);
                    }
                });
                if (talk && t % 600 == 0) {
                    var b = run.player().body();
                    System.out.printf("  %.2f %s at %.0f,%.0f health %.0f bag %s mission %d/%d %s enemies %d tide %d %s%n", minute, run.phase(), b.centerX(),
                            b.footY(), run.player().health(), run.bag().contents(), run.mission().done(), run.mission().target(),
                            run.mission().task(), run.enemies().size(), run.tideY(), boss(run));
                }
            }
            pace.left = run.nuggets().stream().filter(n -> n.resourceId().equals("res.glimmer")).mapToInt(n -> n.units()).sum();
            var b = run.player().body();
            float sum = hurt.values().stream().reduce(0f, Float::sum);
            return new Result(run.phase(), t / 3600f, marks, sum, run.summary().kills(), run.level(),
                    new Feel(before, seen / (float) Math.max(1, out), busy / (float) Math.max(1, out), longest / 60), pace,
                    killed.toString() + (used > 0 ? " packed used " + used : ""),
                    "at %.0f,%.0f by %s".formatted(b.centerX(), b.footY(), new TreeMap<>(hurt)));
        }
    }

    /** A packed magazine in the pocket, plain rounds in the gun and a crowd. */
    private static boolean emergency(Expedition run) {
        return packed(run) && inView(run) >= 7;
    }

    /** Plain rounds in the gun and a packed magazine to put in. */
    static boolean packed(Expedition run) {
        PlayerView.WeaponView w = run.player().weapons().get(run.player().weaponSlot());
        return w != null && w.load() == null && w.next() == null && run.player().pockets().stream().anyMatch(Objects::nonNull);
    }

    private static int inView(Expedition run) {
        var b = run.player().body();
        int n = 0;
        for (var e : run.enemies()) {
            if (Math.abs(e.body().centerX() - b.centerX()) < 240 && Math.abs(e.body().centerY() - b.centerY()) < 135) {
                n++;
            }
        }
        return n;
    }

    private static String boss(Expedition run) {
        return run.enemies().stream().filter(e -> e.type().startsWith("boss")).findFirst()
                .map(e -> "her health %.2f at %.0f,%.0f variant %d".formatted(e.health01(), e.body().centerX(), e.body().footY(), e.variant())).orElse("");
    }

    private static String near(Expedition run) {
        var b = run.player().body();
        StringBuilder s = new StringBuilder();
        run.enemies().forEach(e -> {
            float dx = e.body().centerX() - b.centerX();
            float dy = e.body().centerY() - b.centerY();
            if (Math.abs(dx) + Math.abs(dy) < 60) {
                s.append(e.type().substring(4)).append(' ').append(Math.round(dx)).append(',').append(Math.round(dy)).append(' ').append(e.anim()).append("; ");
            }
        });
        return s.toString();
    }
}
