package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import java.util.ArrayList;
import java.util.List;

/** The promises about the short ways of game-design.md 5, on the finished cells. */
final class ForkChecks {
    /** The short way is at least this much shorter than the long one. */
    static final float SHORTER = 0.8f;

    private ForkChecks() {}

    /** Everything wrong with the short ways of a world, in words. */
    static List<String> problems(RunSpec spec, CellWorld w, Plan plan, List<Place> places) {
        List<String> bad = new ArrayList<>();
        int wanted = spec.firstRun() ? 3 : 4;
        if (plan.branches.size() != wanted) {
            bad.add(plan.branches.size() + " short ways");
        }
        for (Branch b : plan.branches) {
            Fork f = b.fork();
            String name = f.hazard() + " in layer " + f.tier() + " at " + f.left() + "," + f.top();
            float across = 0;
            for (int i = b.from() + 1; i <= b.to(); i++) {
                across += Tube.dist(plan.route.x()[i] - plan.route.x()[i - 1], plan.route.y()[i] - plan.route.y()[i - 1]);
            }
            if (b.length() > across * SHORTER) {
                bad.add(name + ": " + Math.round(b.length()) + " px beside " + Math.round(across));
            }
            if (places.stream().filter(p -> p.type() == Place.Type.FORK && p.tier() == f.tier() && p.ref().equals(f.hazard().ref)).count() != 2) {
                bad.add(name + ": signs");
            }
            int cells = 0;
            for (int y = f.top(); y < f.top() + f.h(); y++) {
                for (int x = f.left(); x < f.left() + f.w(); x++) {
                    cells += w.mat(x, y) == f.hazard().mat ? 1 : 0;
                }
            }
            if (cells < 500) {
                bad.add(name + ": only " + cells + " cells");
            }
            WalkGrid grid = only(w, f);

            int last = f.x().length - 1 - b.out().size();
            // From one mouth to the other; the tubes above and below may use the caves they cross.
            int top = grid.openNode(f.x()[b.in().size() - 1], f.y()[b.in().size() - 1]);
            int end = grid.openNode(f.x()[last], f.y()[last]);
            WalkGrid shut = new WalkGrid(w).without(plan.branches);
            if (!shut.climb(shut.openNode(f.x()[f.x().length - 3], f.y()[f.y().length - 3]), null).gets(shut.openNode(f.x()[last + 1], f.y()[last + 1]))) {
                bad.add(name + ": no way up to the hall");
            }
            if (!shut.climb(shut.openNode(f.x()[b.in().size() - 1], f.y()[b.in().size() - 1]), null).gets(shut.openNode(f.x()[2], f.y()[2]))) {
                bad.add(name + ": no way up from the hall");
            }
            if (!grid.climb(top, null).gets(end)) {
                bad.add(name + ": no way down");
            }
            if (!grid.climb(end, null).gets(top)) {
                bad.add(name + ": no way up");
            }
            if (b.from() < 0 || Fork.hazard(spec, f.tier()) != f.hazard()) {
                bad.add(name + ": wrong hazard");
            }
        }
        return bad;
    }

    /** Walk nodes on the short way and nowhere else. */
    private static WalkGrid only(CellWorld w, Fork f) {
        WalkGrid grid = new WalkGrid(w);
        boolean[] near = new boolean[grid.open.length];
        for (int i = 0; i < f.x().length; i++) {
            for (int dy = -64; dy <= 64; dy += 8) {
                for (int dx = -64; dx <= 64; dx += 8) {
                    near[grid.node(f.x()[i] + dx, f.y()[i] + dy)] = true;
                }
            }
        }
        for (int i = 0; i < near.length; i++) {
            grid.open[i] &= near[i] || f.inHall(grid.x(i), grid.y(i));
            grid.stand[i] &= grid.open[i];
        }
        return grid;
    }

    static int count(CellWorld w, Fork f, int mat) {
        int n = 0;
        for (int y = f.top(); y < f.top() + f.h(); y++) {
            for (int x = f.left(); x < f.left() + f.w(); x++) {
                n += w.mat(x, y) == mat ? 1 : 0;
            }
        }
        return mat == Mat.AIR ? 0 : n;
    }
}
