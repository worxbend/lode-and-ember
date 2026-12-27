package io.worxbend.lodeember.core.gen;

import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.cell.Materials;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Where the player fits: one node per 8 x 8 px, open if a box of 10 x 18 px standing on its lower edge, or at most 2 px
 * beside that, is free of rock, powder, lava and acid.
 */
final class WalkGrid {
    static final int STEP = 8;
    /** Height a jetpack climbs with a margin: the tank is good for 190 px. */
    static final int CLIMB = 150;

    private static final int[] NUDGE = {0, -2, 2};
    /** Rows of nodes done in one go. */
    private static final int BAND = 32;
    private static final boolean[] ROCK = new boolean[Mat.MAX];
    /** What the player cannot or must not be in. */
    private static final boolean[] SHUT = new boolean[Mat.MAX];

    static {
        for (int m = 0; m < Materials.count(); m++) {
            ROCK[m] = Materials.blocks(m);
            SHUT[m] = ROCK[m] || m == Mat.LAVA || m == Mat.ACID;
        }
    }

    final int w;
    final int h;
    final boolean[] open;
    /** Has something to stand on within 8 px below. */
    final boolean[] stand;
    private final CellWorld world;

    WalkGrid(CellWorld world) {
        this.world = world;
        w = world.w / STEP;
        h = world.h / STEP;
        open = new boolean[w * h];
        stand = new boolean[w * h];
        IntStream.range(0, (h + BAND - 1) / BAND).parallel().forEach(this::band);
    }

    /**
     * @param cost height flown since the last rest by node, above {@link #CLIMB} where it cannot get
     * @param parent the node before, -1 at the start @param end the node of the stop set it found, or -1
     */
    record Climb(int[] cost, int[] parent, int end) {
        boolean gets(int node) {
            return cost[node] <= CLIMB;
        }
    }

    int node(float x, float y) {
        return Math.clamp((int) y / STEP, 0, h - 1) * w + Math.clamp((int) x / STEP, 0, w - 1);
    }

    int x(int node) {
        return node % w * STEP + 4;
    }

    int y(int node) {
        return node / w * STEP + 4;
    }

    /** Shuts the halls of the short ways, for whoever needs a way that is safe. */
    WalkGrid without(List<Branch> branches) {
        for (Branch b : branches) {
            Room r = b.hall();
            for (int y = r.top(); y < r.y(); y += STEP) {
                for (int x = r.left(); x < r.right(); x += STEP) {
                    open[node(x, y)] = false;
                    stand[node(x, y)] = false;
                }
            }
        }
        return this;
    }

    /** An open node at a spot or right beside it. */
    int openNode(int x, int y) {
        for (int r = 0; r <= 24; r += 8) {
            for (int dy = -r; dy <= r; dy += 8) {
                for (int dx = -r; dx <= r; dx += 8) {
                    int at = node(x + dx, y + dy);
                    if (open[at]) {
                        return at;
                    }
                }
            }
        }
        return node(x, y);
    }

    /** Where one stands on entering a room. */
    int entry(Room r) {
        // Beside the vessel, on the plinth, or in the middle.
        return switch (r.kind()) {
            case WORKS -> openNode(Works.door(r), Works.floor(r) - 9);
            case CRUCIBLE -> openNode(r.x() + 44, r.y() - 9);
            case VENT -> openNode(r.x() + Plan.VENT_LEDGE, r.y() - 9);
            default -> openNode(r.x(), r.y() - 9);
        };
    }

    /**
     * Some rows of nodes. For every column of cells one int remembers which of the last rows are taken, so that a box is
     * free if ten ints have no common bit: asking each cell of each box took a third of the time a world needs.
     */
    private void band(int band) {
        int[] shut = new int[world.w];
        int[] rock = new int[world.w];
        int j0 = band * BAND;
        int j1 = Math.min(h, j0 + BAND);
        int next = Math.max(0, j0 * STEP - 12);
        for (int j = j0; j < j1; j++) {
            // The lowest row of the box nudged down is j * STEP + 9.
            next = roll(shut, SHUT, next, Math.min(world.h, j * STEP + 10));
            for (int i = 0; i < w; i++) {
                boolean fits = false;
                for (int k = 0; k < 9 && !fits; k++) {
                    int x = i * STEP - 1 + NUDGE[k % 3];
                    int y = j * STEP - 10 + NUDGE[k / 3];
                    fits = x >= 0 && y >= 0 && x + 10 <= world.w && y + 18 <= world.h
                            && (any(shut, x) >>> next - y - 18 & 0x3FFFF) == 0;
                }
                open[j * w + i] = fits;
            }
        }
        next = j0 * STEP + 8;
        for (int j = j0; j < j1; j++) {
            next = roll(rock, ROCK, next, j * STEP + 16);
            for (int i = 0; i < w; i++) {
                stand[j * w + i] = open[j * w + i] && (any(rock, i * STEP - 1) & 0xFF) != 0;
            }
        }
    }

    /** Takes in the rows from {@code y} to before {@code end} and returns {@code end}. */
    private int roll(int[] columns, boolean[] what, int y, int end) {
        for (; y < end; y++) {
            boolean inside = y < world.h;
            int row = inside ? world.idx(0, y) : 0;
            for (int x = 0; x < columns.length; x++) {
                columns[x] = columns[x] << 1 | (!inside || what[world.cells[row + x] & Cell.MAT_MASK] ? 1 : 0);
            }
        }
        return end;
    }

    /** What is taken in the ten columns from {@code x}. */
    private static int any(int[] columns, int x) {
        int all = 0;
        for (int k = Math.max(0, x); k < Math.min(columns.length, x + 10); k++) {
            all |= columns[k];
        }
        return all;
    }

    /** Every node one can get to from here, falling and flying without limit. */
    boolean[] reach(int from) {
        boolean[] seen = new boolean[w * h];
        int[] queue = new int[w * h];
        int n = 0;
        if (open[from]) {
            seen[from] = true;
            queue[n++] = from;
        }
        for (int k = 0; k < n; k++) {
            int at = queue[k];
            for (int side = 0; side < 4; side++) {
                int to = neighbour(at, side);
                if (to >= 0 && open[to] && !seen[to]) {
                    seen[to] = true;
                    queue[n++] = to;
                }
            }
        }
        return seen;
    }

    /**
     * Nodes one can get to from here on a jetpack that is refilled only by standing: rising costs its height, moving
     * sideways in the air costs 6 px of climb per node, falling is free.
     *
     * @param stop ends the search at the first node of this set, or null to visit everything
     */
    Climb climb(int from, boolean[] stop) {
        int[] cost = new int[w * h];
        Arrays.fill(cost, Integer.MAX_VALUE);
        int[][] bucket = new int[CLIMB + 1][256];
        int[] size = new int[CLIMB + 1];
        int[] parent = new int[w * h];
        cost[from] = 0;
        parent[from] = -1;
        bucket[0][size[0]++] = from;
        int c = 0;
        while (c <= CLIMB) {
            if (size[c] == 0) {
                c++;
                continue;
            }
            int at = bucket[c][--size[c]];
            if (cost[at] != c) {
                continue;
            }
            if (stop != null && stop[at]) {
                return new Climb(cost, parent, at);
            }
            for (int side = 0; side < 4; side++) {
                int to = neighbour(at, side);
                if (to < 0 || !open[to]) {
                    continue;
                }
                int next = stand[to] ? 0 : c + (side == 0 ? STEP : side == 1 ? 0 : 6);
                if (next <= CLIMB && next < cost[to]) {
                    cost[to] = next;
                    parent[to] = at;
                    if (size[next] == bucket[next].length) {
                        bucket[next] = Arrays.copyOf(bucket[next], 2 * size[next]);
                    }
                    bucket[next][size[next]++] = to;
                    c = Math.min(c, next);
                }
            }
        }
        return new Climb(cost, parent, -1);
    }

    /** @param side 0 up, 1 down, 2 left, 3 right; -1 outside the world */
    int neighbour(int at, int side) {
        return switch (side) {
            case 0 -> at >= w ? at - w : -1;
            case 1 -> at < w * (h - 1) ? at + w : -1;
            case 2 -> at % w > 0 ? at - 1 : -1;
            default -> at % w < w - 1 ? at + 1 : -1;
        };
    }
}
