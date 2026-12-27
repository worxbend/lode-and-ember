package io.worxbend.lodeember.core.gen;

/** A {@link Fork} while it is being planned: a tube down to the hall, the hall, and a tube from there back to the route. */
record Branch(Room hall, Tube in, Tube out, int from, int to) {
    /** Height of the walking level above the bottom of the hall: room for a pit. */
    static final int PIT = 40;
    static final int W = 200;
    static final int H = 100;
    static final int SHELL = 14;
    /** Height of the mouths. */
    static final int DOOR = 34;

    /** Rows from the upper to the lower end. */
    static final int DROP = 350;
    /** From the upper to the lower end, sideways. */
    static final int ASIDE = 258;
    private static final int LEVEL = 130;

    /** @param dir where the long way swings to; the short one goes to the other side */
    static Branch between(Tube route, int tier, Fork.Hazard hazard, float x, int y, int dir) {
        int from = route.routeIndex(y);
        int to = route.routeIndex(y + DROP);
        int floor = y + LEVEL;
        int feet = floor - 15;
        Room hall = new Room(Room.Kind.FORK, hazard.ref, tier, Math.round(x) - dir * (15 + SHELL + W / 2), floor + PIT, W, H, SHELL, -dir,
                hazard.mat);
        Tube in = Tube.through(new float[] {route.x()[from], x, x + dir * 3, x - dir * 22},
                new float[] {route.y()[from], y + 50, feet - 4, feet}, 2);
        float end = x - dir * ASIDE;
        Tube out = Tube.through(new float[] {end + dir * 24, end - dir * 5, end - dir * 5, route.x()[to]},
                new float[] {feet, feet + 6, floor + 60, route.y()[to]}, 2);
        return new Branch(hall, in, out, from, to);
    }

    /** The walking level of the hall. */
    int floor() {
        return hall.y() - PIT;
    }

    float length() {
        return in.length() + W + 2 * SHELL + out.length();
    }

    Fork fork() {
        int across = (W + 2 * SHELL) / 4;
        int n = in.size() + across + out.size();
        int[] x = new int[n];
        int[] y = new int[n];
        for (int i = 0; i < n; i++) {
            int after = i - in.size();
            if (after < 0) {
                x[i] = Math.round(in.x()[i]);
                y[i] = Math.round(in.y()[i]);
            } else if (after < across) {
                x[i] = hall.x() + hall.side() * (after * 4 - W / 2 - SHELL);
                y[i] = floor() - 15;
            } else {
                x[i] = Math.round(out.x()[after - across]);
                y[i] = Math.round(out.y()[after - across]);
            }
        }
        return new Fork(hall.tier(), Fork.Hazard.of(hall.fill()), x, y, hall.left(), hall.top(), hall.w(), hall.h());
    }
}
