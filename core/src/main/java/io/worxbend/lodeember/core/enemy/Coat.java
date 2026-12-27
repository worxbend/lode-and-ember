package io.worxbend.lodeember.core.enemy;

import io.worxbend.lodeember.core.gen.Variants;

/**
 * What a skitterling of the deeper layers wears: the same creature, but where and how it dies matters. The order is that
 * of {@code EnemyView.variant}.
 */
enum Coat {
    NONE(null),
    /** Spills oil when it dies, or fire if it dies burning. */
    TARRED("msg.coat_tarred"),
    /** Tougher, and bursts into cold: it chills who is near and freezes water. */
    RIMED("msg.coat_rimed"),
    /** A crust that hardly lets anything through until water, cold or a blast breaks it. */
    SLAGGED("msg.coat_slagged"),
    /** Leaves gas behind, in the Blackdamp Works. */
    GASSED("msg.coat_gassed"),
    /** Swims as fast as it runs, in the Drowned Halls. */
    FINNED("msg.coat_finned");

    /** {@code EnemyView.variant} of a slagged one while its crust is broken. */
    static final int BARE = 6;
    /** Share of the skitterlings that come with a coat. */
    static final float SHARE = 0.4f;

    /** Told the first time one is seen in an expedition; null for none. */
    final String notice;

    Coat(String notice) {
        this.notice = notice;
    }

    /** What is worn in a layer. The first has none, so that the plain ones are learnt first. */
    static Coat of(int tier, Variants.Variant variant) {
        return switch (tier) {
            case 2 -> variant == Variants.Variant.BLACKDAMP ? GASSED : TARRED;
            case 3 -> variant == Variants.Variant.DROWNED ? FINNED : RIMED;
            case 4 -> SLAGGED;
            default -> NONE;
        };
    }
}
