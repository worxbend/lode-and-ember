package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.GateView;
import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.Prop;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.meta.Surveys;
import io.worxbend.lodeember.core.scenario.Scenarios;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The lecterns of the landings. */
@ResourceLock("big-world")
class SurveyTest {
    private static final PlayerInput IDLE = new PlayerInput(0, 0, 0);

    private static Prop lectern(Expedition run) {
        return run.props().stream().filter(p -> p.type().equals("poi.lectern") && run.layout().tierAt(p.x(), p.y()) == 2).findFirst().orElseThrow();
    }

    private static void read(Expedition run, int choice) {
        run.command(new Command.ReadSurvey(lectern(run).id(), choice));
        run.tick(IDLE);
    }

    @Test
    void oneThingOfThreeAndOnlyOnce() {
        try (Expedition run = Scenarios.all().get("landing2").start(5); Expedition other = Scenarios.all().get("landing2").start(5)) {
            run.tick(IDLE);
            other.tick(IDLE);
            assertEquals("poi.lectern", run.focus().type());
            assertEquals(run.hash(), other.hash());
            assertTrue(run.known().isEmpty(), "nothing by itself");
            read(run, Surveys.ORE);
            read(other, Surveys.FINDS);
            assertNotEquals(run.hash(), other.hash());

            assertEquals(List.of("lode", "lode", "lode"), run.known().stream().map(Marker::type).toList());
            for (Marker m : run.known()) {
                assertTrue(run.layout().places(Place.Type.VEIN).stream().anyMatch(p -> p.tier() == 2 && p.ref().equals("mat.gold") && p.x() == m.x()));
            }
            assertEquals(List.of("cache", "shrine"), other.known().stream().map(Marker::type).toList());
            assertEquals("open", lectern(run).state());
            read(run, Surveys.FINDS);
            assertEquals(3, run.known().size(), "the other pages are gone");

            Marker cache = other.known().getFirst();
            other.player().teleport(cache.x(), cache.y());
            other.tick(IDLE);
            assertEquals(List.of("shrine"), other.known().stream().map(Marker::type).toList(), "it goes when one is there");
        }
    }

    @Test
    void theSecondGateIsHalfCranked() {
        try (Expedition run = Scenarios.all().get("landing2").start(5)) {
            run.player().teleport(lectern(run).x() + 60, lectern(run).y());
            read(run, Surveys.GATE);
            assertEquals("idle", lectern(run).state(), "too far away to read");
            run.player().teleport(lectern(run).x(), lectern(run).y());
            read(run, Surveys.GATE);
            GateView g = run.gates().stream().filter(v -> v.id().equals("gate.t2_b")).findFirst().orElseThrow();
            assertTrue(g.found() && !g.powered());
            assertEquals(Surveys.CRANKED, g.crank01(), 0.001f);
        }
    }

    /** A page without news must not use up the lectern. */
    @Test
    void aPageThatTellsNothingNewCostsNothing() {
        try (Expedition run = Scenarios.all().get("landing2").start(5)) {
            List<String> heard = new ArrayList<>();
            Prop at = lectern(run);
            GateView g = run.gates().stream().filter(v -> v.id().equals("gate.t2_b")).findFirst().orElseThrow();
            run.player().teleport(g.x(), g.y());
            for (int i = 0; i < 60 * 40 && run.gates().stream().noneMatch(v -> v.id().equals(g.id()) && v.powered()); i++) {
                run.tick(IDLE);
            }
            assertTrue(run.gates().stream().anyMatch(v -> v.id().equals(g.id()) && v.powered()));
            run.player().teleport(at.x(), at.y());
            run.drain(_ -> { });
            read(run, Surveys.GATE);
            run.drain(e -> heard.add(e instanceof GameEvent.Notice n ? n.id() : e instanceof GameEvent.GateFound ? "found" : ""));
            assertEquals("idle", lectern(run).state(), "still to be read");
            assertTrue(heard.contains("msg.survey_old") && !heard.contains("found") && !heard.contains("msg.joy.survey"), heard.toString());
            read(run, Surveys.ORE);
            assertEquals(3, run.known().size());
        }
    }
}
