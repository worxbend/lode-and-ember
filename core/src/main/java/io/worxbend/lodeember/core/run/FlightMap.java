package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.cell.Cell;
import io.worxbend.lodeember.core.cell.CellWorld;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.cell.Materials;
import java.util.Arrays;

/**
 * Where one can get to on foot and by jetpack without digging, between the player and the base as the mountain is right now. One
 * node per 8 x 8 px, like the map world generation checks its caves with, but read row by row over many ticks.
 */
final class FlightMap {
    static final int STEP = 8;
    /** What a tank lifts even with three embershards on the back, with a margin: a full one is good for 190 px. */
    static final int CLIMB = 150;
    /** Rows of nodes read in one tick. */
    private static final int ROWS = 6;
    private static final int[] NUDGE = {0, -2, 2};
    private static final int NEVER = Integer.MAX_VALUE;

    private final CellWorld world;
    private final int top;
    final int w;
    final int h;
    private final boolean[] open;
    private final boolean[] stand;
    private int read;

    /** @param top first row in px @param bottom last row in px */
    FlightMap(CellWorld world, int top, int bottom) {
        this.world = world;
        this.top = Math.max(0, top) / STEP;
        w = world.w / STEP;
        h = Math.min(world.h, bottom) / STEP - this.top;
        open = new boolean[w * h];
        stand = new boolean[w * h];
    }

    /** Reads on. True once all of it is known. */
    boolean read() {
        for (int end = Math.min(h, read + ROWS); read < end; read++) {
            for (int i = 0; i < w; i++) {
                int x = i * STEP - 1;
                int y = (top + read) * STEP - 10;
                open[read * w + i] = fits(x, y);
                stand[read * w + i] = open[read * w + i] && !free(x, y + 18, 8);
            }
        }
        return read == h;
    }

    /** At most 2 px beside the square, as world generation measures its ways. */
    private boolean fits(int x, int y) {
        for (int k = 0; k < 9; k++) {
            if (free(x + NUDGE[k % 3], y + NUDGE[k / 3], 18)) {
                return true;
            }
        }
        return false;
    }

    int progress() {
        return read;
    }

    private boolean free(int x, int y, int tall) {
        if (x < 0 || y < 0 || x + 10 > world.w || y + tall > world.h) {
            return false;
        }
        for (int yy = y; yy < y + tall; yy++) {
            for (int i = world.idx(x, yy), end = i + 10; i < end; i++) {
                int mat = world.cells[i] & Cell.MAT_MASK;
                if (Materials.blocks(mat) || mat == Mat.LAVA || mat == Mat.ACID) {
                    return false;
                }
            }
        }
        return true;
    }

    int x(int node) {
        return node % w * STEP + 4;
    }

    /** Where the feet of somebody are who stands in this node. */
    int foot(int node) {
        return (top + node / w + 1) * STEP;
    }

    boolean stands(int node) {
        return stand[node];
    }

    /** The open node nearest to somebody with the feet here, or -1. */
    int near(float x, float foot) {
        int cx = (int) x / STEP;
        int cy = (int) (foot - 1) / STEP - top;
        for (int r = 0; r <= 4; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    int i = cx + dx;
                    int j = cy + dy;
                    if (Math.max(Math.abs(dx), Math.abs(dy)) == r && i >= 0 && j >= 0 && i < w && j < h && open[j * w + i]) {
                        return j * w + i;
                    }
                }
            }
        }
        return -1;
    }

    /**
     * Every node in reach on a tank that only fills up on the ground: rising costs its height, sideways in the air 6 px a node, falling
     * nothing.
     *
     * @param parent filled with the node each was first reached from, -1 where it did not get @param stop ends it at one of these, or null
     * @return the node of the stop set it found, or -1
     */
    int climb(int from, int[] parent, boolean[] stop) {
        int[] cost = new int[w * h];
        Arrays.fill(cost, NEVER);
        Arrays.fill(parent, -1);
        int[][] bucket = new int[CLIMB + 1][64];
        int[] size = new int[CLIMB + 1];
        cost[from] = 0;
        parent[from] = from;
        bucket[0][size[0]++] = from;
        for (int c = 0; c <= CLIMB; ) {
            if (size[c] == 0) {
                c++;
                continue;
            }
            int at = bucket[c][--size[c]];
            if (cost[at] != c) {
                continue;
            }
            if (stop != null && stop[at]) {
                return at;
            }
            for (int side = 0; side < 4; side++) {
                int to = neighbour(at, side);
                if (to < 0 || !open[to]) {
                    continue;
                }
                int next = stand[to] ? 0 : c + (side == 0 ? STEP : side == 1 ? 0 : 6);
                if (next <= CLIMB && next < cost[to]) {
                    cost[to] = next;
                    // Only the first: a node reached again with less behind it would tie the way into a loop.
                    parent[to] = parent[to] < 0 ? at : parent[to];
                    if (size[next] == bucket[next].length) {
                        bucket[next] = Arrays.copyOf(bucket[next], 2 * size[next]);
                    }
                    bucket[next][size[next]++] = to;
                    c = Math.min(c, next);
                }
            }
        }
        return -1;
    }

    /** How many nodes each one is away from a way, up to a limit; more than the limit where it is further. */
    int[] beside(boolean[] way, int limit) {
        int[] far = new int[w * h];
        int[] queue = new int[w * h];
        int n = 0;
        for (int i = 0; i < far.length; i++) {
            far[i] = way[i] ? 0 : limit + 1;
            if (way[i]) {
                queue[n++] = i;
            }
        }
        for (int k = 0; k < n; k++) {
            int at = queue[k];
            for (int side = 0; side < 4 && far[at] < limit; side++) {
                int to = neighbour(at, side);
                if (to >= 0 && open[to] && far[to] > far[at] + 1) {
                    far[to] = far[at] + 1;
                    queue[n++] = to;
                }
            }
        }
        return far;
    }

    /** @param side 0 up, 1 down, 2 left, 3 right; -1 outside */
    private int neighbour(int at, int side) {
        return switch (side) {
            case 0 -> at >= w ? at - w : -1;
            case 1 -> at < w * (h - 1) ? at + w : -1;
            case 2 -> at % w > 0 ? at - 1 : -1;
            default -> at % w < w - 1 ? at + 1 : -1;
        };
    }
}
