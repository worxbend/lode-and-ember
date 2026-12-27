package io.worxbend.lodeember.core.phys;

/**
 * An explosion.
 *
 * @param power E per cell at the centre, falling to 20% at the edge
 * @param damage at the centre, falling the same way
 * @param source target id of whoever caused it, or {@code TargetGroup.ofMaterial} of what blew up
 * @param ignites sets fire to the outer third
 * @param gentle an air burst: spares whoever caused it and what he built, breaks nothing solid, so blastspar
 *     sleeps on, and only blows loose cells about
 */
public record Blast(int x, int y, int radius, float power, float damage, int source, boolean ignites, boolean gentle) {
    public Blast(int x, int y, int radius, float power, float damage, int source, boolean ignites) {
        this(x, y, radius, power, damage, source, ignites, false);
    }
}
