package io.worxbend.lodeember.core.api;

import io.worxbend.lodeember.core.phys.Body;
import java.util.List;

public interface PlayerView {
    Body body();

    float health();

    float maxHealth();

    /** 0 to 1. */
    float air();

    /** 0 to 1. */
    float fuel();

    /** Aim point in world px. */
    float aimX();

    float aimY();

    /** {@link Status} bits. */
    int status();

    /** Names of art-audio.md 5.2: idle, run, jump, fall, fly, land, drill, hurt, crank, teleport, die. */
    String anim();

    /** Ticks since that animation began. */
    int animTick();

    boolean facingLeft();

    /** The two weapon slots; an empty slot is null. */
    List<WeaponView> weapons();

    /** Slot in hand, 0 or 1. */
    int weaponSlot();

    /** {@code tool.satchel}, {@code tool.siphon} or null. */
    String utility();

    /** Satchel charges, or siphon cells held. */
    int utilityAmount();

    /** Material in the siphon's tank, 0 when empty or not a siphon. */
    default int utilityMat() {
        return 0;
    }

    /** Points of {@code up.rock_shield} left. */
    default float barrier() {
        return 0;
    }

    boolean drilling();

    /** How close dry blastspar under the drill is to going off, 0 to 1. Pulsing the drill lets it cool. */
    default float drillHeat() {
        return 0;
    }

    boolean dead();

    /** Magazines packed at the Forge: load ids, one entry per pocket, null for an empty one. */
    default List<String> pockets() {
        return List.of();
    }

    /** False while ore loads are held back from a newcomer. */
    default boolean loads() {
        return false;
    }

    /**
     * @param reload01 0 when ready, else how far the reload has come
     * @param load what the rounds in the magazine carry, a {@code load.} id, null for plain ones
     * @param next what the running reload brings, null for plain rounds
     * @param choosing the load key has been pressed for the running reload and can be pressed again
     * @param fitting the part from the Forge, a {@code fit.} id, null for the plain weapon
     */
    record WeaponView(String id, int ammo, int magazine, float reload01, String load, String next, boolean choosing, String fitting) {
        /** A plain weapon with plain rounds. */
        public WeaponView(String id, int ammo, int magazine, float reload01) {
            this(id, ammo, magazine, reload01, null, null, false, null);
        }
    }
}
