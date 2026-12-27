package io.worxbend.lodeember.core.player;

/**
 * The shots of weapons that carry a fitting, game-design.md 11.2. How often they fire and how many rounds they take stands
 * in {@link Fittings}; every shot they launch gets its ore load from {@link Charge}, like those of plain weapons.
 */
final class Fitted {
    /**
     * @param damage of one hit of the plain weapon, with all bonuses
     * @return false if this fitting has no shot of its own, so the plain weapon fires
     */
    boolean shoot(WeaponDef gun, Round with, Aim aim, float damage) {
        return false;
    }

    /**
     * Every tick for the weapon in hand, after its shot: for what happens when the trigger is let go or goes on by itself.
     *
     * @param fitting of that weapon, null for none
     * @param trigger true while fire is held and the hands are free
     * @param ready false while it reloads
     */
    void tick(WeaponDef gun, String fitting, boolean trigger, boolean ready, Aim aim) {}

    /** What the views do not show and decides the future. */
    int hiddenState() {
        return 0;
    }
}
