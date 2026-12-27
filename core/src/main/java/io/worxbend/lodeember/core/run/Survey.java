package io.worxbend.lodeember.core.run;

import io.worxbend.lodeember.core.api.Marker;
import io.worxbend.lodeember.core.cell.Materials;
import io.worxbend.lodeember.core.gen.BiomeDef;
import io.worxbend.lodeember.core.gen.Biomes;
import io.worxbend.lodeember.core.gen.Place;
import io.worxbend.lodeember.core.meta.Caches;
import io.worxbend.lodeember.core.meta.Resources;
import io.worxbend.lodeember.core.meta.Surveys;
import io.worxbend.lodeember.core.phys.Body;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What the lecterns have told: spots for the map that go when the player has been there. */
final class Survey {
    private static final int REACHED = 60;

    private final Expedition run;
    private final List<Marker> known = new ArrayList<>();

    Survey(Expedition run) {
        this.run = run;
    }

    void tick() {
        if (known.isEmpty()) {
            return;
        }
        Body b = run.player().body();
        known.removeIf(m -> Math.abs(b.centerX() - m.x()) < REACHED && Math.abs(b.centerY() - m.y()) < REACHED);
    }

    List<Marker> known() {
        return List.copyOf(known);
    }

    /** The ore the contract wants if the layer has it, else the best there is. */
    static String wanted(String resourceId, int tier) {
        BiomeDef b = Biomes.BY_TIER.get(tier);
        boolean here = Resources.ALL.has(resourceId) && b.veins().stream().anyMatch(v -> v.mat() == Resources.ALL.get(resourceId).ore());
        return here ? resourceId : Caches.ore(tier).resourceId();
    }

    /** @param at the lectern @param shut chests and shrines that still hold something @return false if there was nothing new */
    boolean tell(Place at, int choice, List<Place> shut) {
        int tier = at.tier();
        int before = known.size();
        switch (choice) {
            case Surveys.FINDS -> {
                nearest(at, shut, Place.Type.CACHE, "cache");
                nearest(at, shut, Place.Type.SHRINE, "shrine");
            }
            case Surveys.ORE -> {
                String mat = Materials.id(Resources.ALL.get(wanted(run.spec().resourceId(), tier)).ore());
                int id = Materials.byId(mat);
                run.layout().places(Place.Type.VEIN).stream().filter(p -> p.tier() == tier && p.ref().equals(mat) && cells(p, id) > 0)
                        .sorted(Comparator.comparingInt((Place p) -> -cells(p, id))).limit(Surveys.VEINS)
                        .forEach(p -> known.add(new Marker("lode", p.x(), p.y() - p.h() / 2)));
            }
            default -> {
                return run.gateSystem().chart("gate.t" + tier + "_b");
            }
        }
        return known.size() > before;
    }

    private void nearest(Place from, List<Place> shut, Place.Type type, String name) {
        shut.stream().filter(p -> p.type() == type && p.tier() == from.tier())
                .min(Comparator.comparingInt(p -> (p.x() - from.x()) * (p.x() - from.x()) + (p.y() - from.y()) * (p.y() - from.y())))
                .ifPresent(p -> known.add(new Marker(name, p.x(), p.y())));
    }

    private int cells(Place p, int mat) {
        int n = 0;
        for (int y = p.y() - p.h(); y < p.y(); y++) {
            for (int x = p.x() - p.w() / 2; x <= p.x() + p.w() / 2; x++) {
                n += run.world().mat(x, y) == mat ? 1 : 0;
            }
        }
        return n;
    }

    int hiddenState() {
        return known.hashCode();
    }
}
