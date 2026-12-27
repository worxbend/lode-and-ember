package io.worxbend.lodeember.core.meta;

/**
 * What waits until a player has brought a few contracts home, so that nobody meets everything at once: game-design.md
 * 17.1. The first contract teaches the ground rules and one stuck weight, the second adds short ways and old works.
 */
public enum Novelty {
    /** Ore loads, and the key for them. */
    LOADS(1),
    /** What changes a contract or a layer: conditions on the board, coats on the skitterlings, the contract about vents. */
    CONDITIONS(2), COATS(2), VENTS(2),
    /** Acts of the siege other than one side, heavy ones and all of them, and the plan that tells of them. */
    SIEGE_PLANS(2),
    SHARDS(3), SCOUTS(3);

    /** Contracts done by somebody from whom nothing is held back. */
    public static final int VETERAN = 99;

    private final int after;

    Novelty(int after) {
        this.after = after;
    }

    /** @param contracts brought home so far */
    public boolean shownAfter(int contracts) {
        return contracts >= after;
    }
}
