package io.worxbend.lodeember.core.scenario;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.phys.Body;
import io.worxbend.lodeember.core.run.Expedition;
import java.util.StringJoiner;

/**
 * Is a siege won standing still? The bot plays a haul up to the siege, then a script takes over that never aims: it
 * fires left and right in turn. One never moves its feet, one only walks to the weight that is stuck, and one is the bot.
 *
 * <p>Arguments: tier, first seed, seeds, contract (msn.haul if left out), and the word
 * {@code packed}: all three put in every packed magazine they carry, one after the other.
 */
final class StandSiege {
    private enum Way { STILL, WEIGHTS, BOT }

    private static final int FLIP = 150;

    private StandSiege() {}

    public static void main(String[] args) {
        int tier = Integer.parseInt(args[0]);
        int from = Integer.parseInt(args[1]);
        int seeds = Integer.parseInt(args[2]);
        String contract = args.length > 3 ? args[3] : "msn.haul";
        for (int seed = from; seed < from + seeds; seed++) {
            for (Way way : Way.values()) {
                boolean packed = args.length > 4 && args[4].equals("packed");
                System.out.println("T" + tier + " seed " + seed + " " + play(contract, tier, seed, way, packed));
            }
        }
    }

    private static String play(String contract, int tier, int seed, Way way, boolean packed) {
        Miner bot = new Miner();
        StringJoiner acts = new StringJoiner(", ");
        try (Expedition run = PlayScenarios.contract("x", contract, tier, null).start(seed)) {
            int began = -1;
            int held = -1;
            float low = 1;
            int[] kills = new int[2];
            for (int t = 0; t < 60 * 60 * 20 && !run.phase().ended(); t++) {
                boolean siege = run.phase() == RunPhase.SIEGE;
                if (siege && began < 0) {
                    began = t;
                }
                if (siege && held < 0 && run.siegeLeft() == 0) {
                    held = t;
                }
                PlayerInput in;
                if (siege && held < 0) {
                    low = Math.min(low, run.player().health() / run.player().maxHealth());
                    in = way == Way.BOT ? bot.input(t, run) : blind(run, t - began, way);
                    if (packed && MinerBench.packed(run)) {
                        in = new PlayerInput(in.buttons() | PlayerInput.LOAD, in.aimX(), in.aimY());
                    }
                } else {
                    in = bot.input(t, run);
                }
                run.tick(in);
                boolean now = siege && held < 0;
                run.drain(e -> {
                    if (now && e instanceof GameEvent.Notice n && n.id().startsWith("msg.siege_")) {
                        acts.add(n.id().substring(10));
                    }
                    if (now && e instanceof GameEvent.EnemyKilled k) {
                        kills[0]++;
                        kills[1] += k.cost();
                    }
                });
            }
            return "%-7s %s: siege %s, lowest health %.0f%%, kills %d worth %d, %s".formatted(way, run.phase(),
                    began < 0 ? "never came" : held < 0 ? "not held" : "%.1f s".formatted((held - began) / 60f), low * 100, kills[0], kills[1], acts);
        }
    }

    private static PlayerInput blind(Expedition run, int since, Way way) {
        Body b = run.player().body();
        int side = since / FLIP % 2 == 0 ? -1 : 1;
        int buttons = PlayerInput.FIRE;
        if (way == Way.WEIGHTS) {
            int to = run.layout().baseX() + 168;
            for (Prop p : run.props()) {
                to = p.type().equals("prop.counterweight") && p.state().equals("jammed") ? p.x() : to;
            }
            float dx = to - b.centerX();
            buttons |= Math.abs(dx) < 8 ? 0 : dx < 0 ? PlayerInput.LEFT : PlayerInput.RIGHT;
            // Over a turret that stands in the way.
            buttons |= Math.abs(dx) >= 8 && (b.hitLeft || b.hitRight || !b.onGround && b.vy < 0) ? PlayerInput.JUMP : 0;
        }
        return new PlayerInput(buttons, b.centerX() + 80 * side, b.centerY() + 2);
    }
}
