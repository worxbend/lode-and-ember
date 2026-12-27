package io.worxbend.lodeember.core.api;

/** Decides what spawns, where and when. */
public interface Director extends DirectorView {
    /**
     * OFF spawns nothing and stops the threat clock. CYCLE is the normal lull, build and surge. SURGE holds the surge
     * beat while it is set, for a boiler that has to be defended; the cycle goes on from where it was. FLIGHT is the
     * climb from the tide. SIEGE attacks the base.
     */
    enum Mode { OFF, CYCLE, SURGE, FLIGHT, SIEGE }

    void tick();

    void mode(Mode mode);

    /**
     * What the present act of the siege is about. Call it after {@link #mode} and whenever the act changes; without it a siege is the same from start to end.
     *
     * @param side -1 or 1, where {@link SiegeAct#ONE_SIDE} comes from, and the first of those who come by turns
     */
    void act(SiegeAct act, int side);

    /** The same by number, from 1. */
    default void act(int act, int side) {
        act(SiegeAct.values()[act - 1], side);
    }

    /** Share of the usual points that a siege gets while its charge is held up. */
    default void slack(float share) {}

    /** The attacks of a siege get harder with every shift stayed after it, counted from 1. */
    default void overtime(int shift) {}

    /** Something the swarm wants has been picked up: points at once, in whatever mode. */
    default void lure(int points) {}

    /** Loud acts bring points of the next lull forward. */
    void noise(int points);
}
