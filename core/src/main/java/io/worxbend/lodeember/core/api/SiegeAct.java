package io.worxbend.lodeember.core.api;

/** What one act of a siege is about. The first three make the siege of a first expedition, in this order. */
public enum SiegeAct {
    /** All from the left or all from the right. */
    ONE_SIDE,
    /** Led by the heavy ones of the contract's layer. */
    HEAVY,
    /** Everyone, from everywhere: always the last act. */
    ALL,
    /** Slag nests land in the base and hatch skitterlings until they are broken. */
    NESTS,
    /** Pairs of cinderticks that run for walls and turrets first. */
    SAPPERS,
    /** Two lines of gasbags over the roofs, which come down where the player is. */
    BALLOONS
}
