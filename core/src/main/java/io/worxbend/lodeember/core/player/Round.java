package io.worxbend.lodeember.core.player;

/**
 * What goes into one shot besides the weapon itself.
 *
 * @param load ore load id, null for plain rounds
 * @param fitting fitting id, null for the plain weapon, also if too few rounds are left for the fitted shot
 * @param left rounds in the magazine before this shot: what happens "every third round" counts by it
 */
record Round(String load, String fitting, int left) {
    static final Round PLAIN = new Round(null, null, 1);

    boolean third() {
        return left % 3 == 0;
    }

    boolean fitted(String id) {
        return id.equals(fitting);
    }

    boolean loaded(String id) {
        return id.equals(load);
    }
}
