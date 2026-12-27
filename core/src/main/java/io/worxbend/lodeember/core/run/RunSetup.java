package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.gen.WorldGen;
import io.worxbend.lodeember.core.meta.Novelty;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.SaveStore;

/**
 * @param saves written on every banking, purchase and run end
 * @param damageTaken assist: factor on all damage to the player. Part of the run, so the same setup plays out the same
 * @param practice contracts brought home before: decides what {@link Novelty} still holds back. Scenarios and tests see everything
 */
public record RunSetup(RunSpec spec, Profile profile, SaveStore saves, WorldGen gen, float damageTaken, int practice) {
    public RunSetup(RunSpec spec, Profile profile, SaveStore saves, WorldGen gen) {
        this(spec, profile, saves, gen, 1);
    }

    public RunSetup(RunSpec spec, Profile profile, SaveStore saves, WorldGen gen, float damageTaken) {
        this(spec, profile, saves, gen, damageTaken, Novelty.VETERAN);
    }
}
