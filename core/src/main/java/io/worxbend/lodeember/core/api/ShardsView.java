package io.worxbend.lodeember.core.api;

/**
 * The embershards of the way home, game-design.md 15.
 *
 * @param opened how many the heat has opened, 0 if there are none in this run @param carried how many the player has
 * @param left how many can still be fetched @param pay what those carried add to the pay
 */
public record ShardsView(int opened, int carried, int left, Cost pay) {
    public static final ShardsView NONE = new ShardsView(0, 0, 0, Cost.FREE);
}
