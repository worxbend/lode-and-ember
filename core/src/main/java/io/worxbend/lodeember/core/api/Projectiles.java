package io.worxbend.lodeember.core.api;

/** Every shot in flight, friendly or hostile. */
public interface Projectiles {
    /**
     * @param sprite id in the sprite bank, for example {@code shot.rivet}
     * @param gravity share of normal gravity
     * @param digEnergy E spent on the cells it hits
     * @param blastRadius explodes on impact when above 0, with {@code blastPower} E per cell at the centre
     * @param statusSeconds how long {@code status} lasts, 0 for the usual time
     * @param sticks stays where it hits rock until its life runs out or {@link #detonate} is called, instead of being
     *     spent: rivets, satchel charges. A stuck shot has no speed; it hurts nobody by touch
     * @param spillMat material left where it lands, {@code spillCells} of it; may carry {@code Cell.BURNING}
     */
    record Spec(String sprite, float gravity, float radius, int lifeTicks, float damage, Damage.Kind kind, int status,
            float statusSeconds, boolean sticks, float digEnergy, int blastRadius, float blastPower, int spillMat, int spillCells, Flight flight) {
        /** A shot that ends where it hits. */
        public Spec(String sprite, float gravity, float radius, int lifeTicks, float damage, Damage.Kind kind, int status,
                float statusSeconds, boolean sticks, float digEnergy, int blastRadius, float blastPower, int spillMat, int spillCells) {
            this(sprite, gravity, radius, lifeTicks, damage, kind, status, statusSeconds, sticks, digEnergy, blastRadius, blastPower,
                    spillMat, spillCells, Flight.PLAIN);
        }

        public Spec with(Flight other) {
            return new Spec(sprite, gravity, radius, lifeTicks, damage, kind, status, statusSeconds, sticks, digEnergy, blastRadius,
                    blastPower, spillMat, spillCells, other);
        }
    }

    /**
     * What a shot does besides flying until it hits something.
     *
     * @param pierces bodies it passes through before the one that stops it; a shot that explodes stops at the first
     * @param hops times it leaps from a body to the nearest other one in sight, weaker each time
     * @param fuse explodes in the air as soon as an enemy it can see is this close in px, 0 for only on impact. Such a burst
     *     is a gentle one, see {@link io.worxbend.lodeember.core.phys.Blast}
     * @param load ore load it carries, for its looks; null for none
     * @param frost radius of the disc it freezes where it meets a liquid, which stops it; 0 for flying on through liquids
     */
    record Flight(int pierces, int hops, int fuse, String load, int frost) {
        public static final Flight PLAIN = new Flight(0, 0, 0, null);

        public Flight(int pierces, int hops, int fuse, String load) {
            this(pierces, hops, fuse, load, 0);
        }
    }

    /** @param source target id of the shooter */
    void fire(Spec spec, Team team, int source, float x, float y, float vx, float vy);

    /** Blows up every stuck shot of this shooter that has a blast radius. Returns how many there were. */
    int detonate(int source);

    int count();

    Spec spec(int i);

    Team team(int i);

    float x(int i);

    float y(int i);

    float vx(int i);

    float vy(int i);
}
