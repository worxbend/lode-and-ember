package io.worxbend.lodeember.core.api;

/** The player as other core systems may change it. */
public interface Player extends PlayerView, TargetGroup {
    void tick(PlayerInput input);

    void heal(float amount);

    /** Puts the feet at a point, stops all motion and pushes out of solids. */
    void teleport(int x, int footY);

    /** Ignores hits for a while. */
    void shield(float seconds);

    /** Holds the player still in an animation for this tick: {@code crank}, {@code teleport}. Call before the player ticks. */
    void pose(String anim);

    /** Slot 0 and 1 are weapons, 2 is the utility tool. Null empties a slot. */
    void equip(int slot, String itemId);

    void selectWeapon(int slot);

    /** The part from the Forge a weapon carries from now on, null for none. */
    default void fit(String weaponId, String fittingId) {}

    /** Puts a packed magazine into a pocket, null to empty it. Who pays is not its business. */
    default void pack(int pocket, String loadId) {}

    /** Gives back one charge or shell that has been used. */
    default void resupply() {}

    /** What its view does not show and decides the future. */
    default int hiddenState() {
        return 0;
    }
}
