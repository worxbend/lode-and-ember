package io.worxbend.lodeember.core.api;

import io.worxbend.lodeember.core.phys.Body;

public interface EnemyView {
    /** Target id. */
    int id();

    /** For example {@code enm.skitterling}. */
    String type();

    Body body();

    float health01();

    /** {@link Status} bits. */
    int status();

    /** Animation name of art-audio.md 5.2. */
    String anim();

    int animTick();

    /**
     * Which look of the type to draw, 0 being the normal one. Lodeback: 0 to 2 by how much ore it carries. Rimeback: 1
     * without armour. Magmaw: 1 hardened. Mother Furnace: 1 quenched, 2 venting. Skitterling: 1 tarred, 2 rimed, 3
     * slagged, 4 gassed, 5 finned, 6 slagged with a broken crust.
     */
    default int variant() {
        return 0;
    }

    /** Rivets that stick in it: from the fifth on, further ones hurt more. */
    default int rivets() {
        return 0;
    }

    boolean facingLeft();

    /** Surface normal it clings to; 0, -1 when on the floor. */
    int upX();

    int upY();
}
