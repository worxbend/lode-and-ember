package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Cost;
import java.util.List;
import java.util.Map;

/**
 * An ore that can be packed into a magazine: what the shots carry. How they fly is the business of a {@link FittingDef}.
 *
 * @param name what the rounds are called, one word
 * @param about what a hit does, in a few words
 * @param resource the ore
 * @param units of it for one magazine, whatever the weapon
 * @param guns the weapons that take it
 */
public record LoadDef(String id, String name, String about, String resource, int units, List<String> guns) {
    public Cost cost() {
        return new Cost(Map.of(resource, units));
    }

    public boolean fits(String weapon) {
        return guns.contains(weapon);
    }
}
