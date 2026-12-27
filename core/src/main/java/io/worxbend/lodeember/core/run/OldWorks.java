package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.phys.Body;
import java.util.ArrayList;
import java.util.List;

/**
 * The puzzle rooms of the layers. Each pays once when its chest is opened or its gold is gone, by whatever method, as long
 * as the player is there.
 */
final class OldWorks {
    private static final int CHECK_EVERY = 30;
    private static final int NEAR = 220;
    /** px around the pit in which gold still belongs to it: it runs, and blasts throw it. */
    private static final int AROUND = 24;
    private static final float LEFT = 0.3f;

    private static final class Work {
        final Place sign;
        final Place prize;
        boolean seen;
        boolean solved;
        /** Cells of gold when the player came, 0 before that. */
        int start;

        Work(Place sign, Place prize) {
            this.sign = sign;
            this.prize = prize;
        }

        boolean ore() {
            return !prize.ref().equals("poi.cache");
        }
    }

    private final Expedition run;
    private final List<Work> all = new ArrayList<>();

    OldWorks(Expedition run) {
        this.run = run;
        List<Place> signs = run.layout().places(Place.Type.WORKS);
        List<Place> prizes = run.layout().places(Place.Type.STORE);
        for (int i = 0; i < signs.size(); i++) {
            all.add(new Work(signs.get(i), prizes.get(i)));
        }
    }

    static int reward(int tier) {
        return 6 + 2 * tier;
    }

    void tick() {
        if (run.tick() % CHECK_EVERY != 0 || run.player().dead()) {
            return;
        }
        Body b = run.player().body();
        for (Work w : all) {
            float dx = Math.abs(b.centerX() - w.prize.x());
            float dy = Math.abs(b.centerY() - w.prize.y());
            if (w.solved || dx > NEAR || dy > NEAR) {
                continue;
            }
            if (!w.seen && dx < 150 && dy < 90) {
                w.seen = true;
                run.notice("msg." + w.sign.ref());
            }
            if (w.ore()) {
                int gold = gold(w.prize);
                w.start = Math.max(w.start, gold);
                if (w.start > 0 && gold <= LEFT * w.start) {
                    solve(w);
                }
            }
        }
    }

    private int gold(Place p) {
        int n = 0;
        for (int y = p.y() - p.h(); y < p.y() + AROUND; y++) {
            for (int x = p.x() - p.w() / 2 - AROUND; x < p.x() + p.w() / 2 + AROUND; x++) {
                int m = run.world().mat(x, y);
                n += m == Mat.GOLD || m == Mat.MOLTEN_GOLD ? 1 : 0;
            }
        }
        return n;
    }

    /** A chest was opened. */
    void opened(Place chest) {
        for (Work w : all) {
            if (w.prize == chest && !w.solved) {
                solve(w);
            }
        }
    }

    private void solve(Work w) {
        w.solved = true;
        run.featTracker().solvedWork(w.sign.tier());
        Body b = run.player().body();
        run.loot().drop(LootSystem.GLIMMER, reward(w.sign.tier()), b.centerX(), b.y);
        run.notice("msg.joy.works");
        run.events().cue("sfx.level_up", w.prize.x(), w.prize.y());
    }

    void spots(int firstId, List<Spot> out) {
        for (int i = 0; i < all.size(); i++) {
            Place p = all.get(i).sign;
            // The value tells the map whether there is anything left to do.
            out.add(Spot.scenery(new Prop(firstId + i, "prop.works", p.ref(), p.x(), p.y(), p.w(), p.h(), p.ref().substring(6), all.get(i).solved ? 1 : 0, null)));
        }
    }

    int hiddenState() {
        int h = 1;
        for (Work w : all) {
            h = (h * 31 + w.start) * 4 + (w.seen ? 1 : 0) + (w.solved ? 2 : 0);
        }
        return h;
    }
}
