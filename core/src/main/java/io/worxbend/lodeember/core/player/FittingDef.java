package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.Unlock;

/**
 * A part from the Forge that changes how one weapon shoots. A choice against the plain weapon, not a step up.
 *
 * @param about what it does
 * @param price what it gives up, to be read after "Gives up:"
 * @param rounds taken from the magazine by one shot
 * @param rate shots per second, in place of the weapon's own
 */
public record FittingDef(String id, String weapon, String name, String about, String price, int rounds, float rate, Unlock unlock) {}
