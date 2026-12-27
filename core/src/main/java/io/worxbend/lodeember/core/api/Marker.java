package io.worxbend.lodeember.core.api;

/**
 * A spot the map and the compass point out. Gates are not listed: they have {@link GateView}.
 *
 * @param type {@code objective}, {@code vein} (placed by the vein guard), {@code home}, {@code weight} (a counterweight that is stuck)
 *     {@code shard} (an embershard)
 *     or {@code ice} (a reservoir over the queen)
 * @param x centre @param y ground level
 */
public record Marker(String type, int x, int y) {}
