package io.worxbend.lodeember.core.api;

import java.util.List;

/** The teleporter network, {@code gate.base} included. */
public interface Gates {
    void tick();

    /** Registers a finished {@code str.relay_gate}. It has power at once, unless the Deep is awake. */
    void addRelay(int x, int y);

    List<GateView> all();
}
