package io.worxbend.lodeember.core.meta;

/** What a lectern at a landing tells: one of three things, game-design.md section 5. */
public final class Surveys {
    /** The choices of {@code Command.ReadSurvey}. */
    public static final int FINDS = 0;
    public static final int ORE = 1;
    public static final int GATE = 2;
    public static final int CHOICES = 3;

    /** Veins it tells of. */
    public static final int VEINS = 3;
    /** How far the second gate is cranked then. */
    public static final float CRANKED = 0.5f;
    /** Points of noise. */
    public static final int NOISE = 8;

    private Surveys() {}
}
