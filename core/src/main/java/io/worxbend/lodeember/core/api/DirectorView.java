package io.worxbend.lodeember.core.api;

public interface DirectorView {
    enum Beat { CALM, LULL, BUILD, SURGE }

    Beat beat();

    /** Seconds until the next surge beat. */
    float untilSurge();

    /** Minutes on the threat clock. */
    float minute();

    /** The scout that is about to call the next wave, or null. */
    default ScoutView scout() {
        return null;
    }
}
