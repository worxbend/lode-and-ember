package io.worxbend.lodeember.core.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.core.api.Card;
import io.worxbend.lodeember.core.api.Command;
import io.worxbend.lodeember.core.api.Cost;
import io.worxbend.lodeember.core.api.Damage;
import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.Loot.Method;
import io.worxbend.lodeember.core.api.Nugget;
import io.worxbend.lodeember.core.api.RunPhase;
import io.worxbend.lodeember.core.cell.CellEvents;
import io.worxbend.lodeember.core.cell.Mat;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.UpgradeDef;
import io.worxbend.lodeember.core.meta.Upgrades;
import io.worxbend.lodeember.core.phys.Yield;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Yields, nuggets, the bag, paying, glimmer and cards. */
class LootTest {
    private static int units(Expedition run, String id) {
        return run.nuggets().stream().filter(n -> n.resourceId().equals(id)).mapToInt(Nugget::units).sum();
    }

    private static int won(int mat, int cells, Method method, String upgrade) {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            if (upgrade != null) {
                run.sheet().addRank(upgrade);
            }
            Yield y = new Yield();
            y.cells[mat] = cells;
            run.loot().mined(y, method, 200, 300);
            return run.nuggets().stream().filter(n -> !n.resourceId().equals("res.glimmer")).mapToInt(Nugget::units).sum();
        }
    }

    @Test
    void yieldFollowsTheMethod() {
        assertEquals(100, won(Mat.IRON, 1600, Method.DRILLED, null));
        assertEquals(50, won(Mat.IRON, 1600, Method.BLASTED, null));
        assertEquals(35, won(Mat.BLASTSPAR, 1600, Method.BLASTED, null));
        assertEquals(100, won(Mat.RIMEGLASS, 1600, Method.BLASTED, null));
        assertEquals(40, won(Mat.EMBER, 1600, Method.DRILLED, null));
        assertEquals(100, won(Mat.EMBER_QUENCHED, 1600, Method.DRILLED, null));
        assertEquals(200, won(Mat.MOLTEN_GOLD, 1600, Method.MELTED, null));
        assertEquals(0, won(Mat.STONE, 1600, Method.DRILLED, null));
        assertEquals(85, won(Mat.GOLD, 1600, Method.BLASTED, "up.clean_break"));
        assertEquals(60, won(Mat.BLASTSPAR, 1600, Method.BLASTED, "up.clean_break"));
        assertEquals(112, won(Mat.IRON, 1600, Method.DRILLED, "up.rich_seam"));
    }

    @Test
    void nothingIsLostToRounding() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            Yield y = new Yield();
            y.cells[Mat.IRON] = 3;
            for (int i = 0; i < 160; i++) {
                run.loot().mined(y, Method.BLASTED, 200, 300);
            }
            assertEquals(480 / 16 / 2, units(run, "res.iron"));
            assertEquals(480 / 16 / 2, run.summary().unitsLost());
            assertEquals(Map.of("BLASTED", 15), run.summary().unitsByMethod());
        }
    }

    @Test
    void burntAndEatenOreIsCountedAsLost() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            Yield eaten = new Yield();
            eaten.cells[Mat.GOLD] = 32;
            eaten.cells[Mat.STONE] = 500;
            run.loot().wasted(eaten);
            for (int i = 0; i < 16; i++) {
                run.events().emit(new GameEvent.Reaction(CellEvents.Type.ORE_BURNT, 1, 1, Mat.COAL));
                run.events().emit(new GameEvent.Reaction(CellEvents.Type.ORE_MELTED, 1, 1, Mat.GOLD));
            }
            assertEquals(3, run.summary().unitsLost(), "molten gold is not lost");
        }
    }

    @Test
    void nuggetsFallFloatAndStay() {
        try (Expedition run = RunRules.scenario("nuggets")) {
            RunRules.idle(run, 600);
            assertEquals(48, run.nuggets().stream().mapToInt(Nugget::units).sum(), "none lost");
            for (Nugget n : run.nuggets()) {
                assertTrue(n.y() > 660 && n.y() < 686, "on the floor or afloat, not at " + n);
                int here = run.world().mat((int) n.x(), (int) n.y());
                assertTrue(here == Mat.AIR || here == Mat.WATER, "not inside rock");
            }
        }
    }

    @Test
    void aFullBagLeavesLootOnTheGroundUntilThereIsRoom() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            RunRules.stand(run, 100);
            RunRules.idle(run, 2);
            // Not iron, which the contract would seal away.
            assertEquals(98, run.loot().stow("res.gold", 98));
            run.loot().drop("res.ember", 2, run.player().body().centerX(), 310);
            run.loot().drop("res.heartstone", 1, run.player().body().centerX(), 310);
            RunRules.idle(run, 120);
            pickCards(run);
            RunRules.idle(run, 120);
            assertEquals(1, run.bag().count("res.ember"), "weighs two");
            assertEquals(1, run.bag().count("res.heartstone"), "weighs nothing");
            assertEquals(100, run.bag().used());
            assertEquals(1, units(run, "res.ember"));
            assertTrue(RunRules.noticed(run, "msg.bag_full"));
            run.loot().take("res.gold", 50);
            RunRules.idle(run, 120);
            assertEquals(2, run.bag().count("res.ember"));
            assertEquals(0, run.loot().stow("res.coal", 0));
        }
    }

    @Test
    void theEventTellsAllThatWentIntoTheBag() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            RunRules.idle(run, 2);
            run.sheet().addRank("up.rich_seam");
            RunRules.events(run);
            run.loot().stow("res.gold", 50);
            int told = RunRules.events(run).stream().filter(e -> e instanceof GameEvent.PickedUp)
                    .mapToInt(e -> ((GameEvent.PickedUp) e).units()).sum();
            assertEquals(56, run.bag().count("res.gold"));
            assertEquals(56, told);
        }
    }

    @Test
    void whatIsPickedUpMayDropSomethingAtOnce() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            RunRules.idle(run, 2);
            // As the bot does when a level brings the card that pays iron.
            boolean[] once = {true};
            run.events().on(GameEvent.PickedUp.class, p -> {
                if (once[0]) {
                    once[0] = false;
                    run.loot().drop("res.coal", 3, p.x(), p.y());
                }
            });
            run.loot().drop("res.gold", 1, run.player().body().centerX(), 310);
            run.loot().drop("res.ember", 1, run.player().body().centerX(), 310);
            RunRules.idle(run, 120);
            assertEquals(3, run.bag().count("res.coal"));
        }
    }

    private static void pickCards(Expedition run) {
        while (!run.offer().isEmpty()) {
            // Not the one that makes the bag bigger.
            run.command(new Command.PickCard(run.offer().getFirst().upgradeId().equals("up.deep_pockets") ? 1 : 0));
        }
    }

    @Test
    void theBagPaysFirstAndTheBankOnlyAtHome() {
        try (Expedition run = RunRules.arena(Profile.fresh(1).withBank(Map.of("res.iron", 30)))) {
            run.loot().drop("res.iron", 5, run.player().body().centerX(), 310);
            RunRules.idle(run, 90);
            assertEquals(5, run.bag().count("res.iron"));
            Cost twelve = Cost.of("12 Fe");
            assertTrue(run.loot().pay(twelve));
            assertEquals(0, run.bag().count("res.iron"));
            assertEquals(23, run.profile().banked("res.iron"));
            RunRules.stand(run, 300);
            assertFalse(run.loot().pay(twelve));
            assertEquals(23, run.profile().banked("res.iron"), "nothing taken");
        }
    }

    @Test
    void aRefundGoesBackToWhoPaidAndIsNotBroughtHome() {
        Profile rich = Profile.fresh(1).withBank(Map.of("res.iron", 500, "res.coal", 100, "res.gold", 100))
                .withBuildings(Map.of("bld.hearth", 5, "bld.drafting", 5));
        try (Expedition run = RunRules.arena(rich)) {
            RunRules.idle(run, 2);
            assertTrue(run.atBase());
            assertEquals(run.profile().bank(), run.payable());
            int iron = run.profile().banked("res.iron");
            int x = Math.round(run.player().body().centerX()) + 20;
            int y = Math.round(run.player().body().footY()) - 12;
            int half = 0;
            for (int i = 0; i < 10; i++) {
                var plan = run.plan("str.turret", x, y, 0);
                assertEquals(null, plan.refusal());
                int price = plan.cost().units().get("res.iron");
                long before = run.hash();
                run.command(new Command.Build("str.turret", x, y, 0));
                RunRules.idle(run, 10);
                assertTrue(before != run.hash());
                assertEquals(iron - price, run.profile().banked("res.iron"));
                run.command(new Command.Dismantle(run.structures().getFirst().id()));
                RunRules.idle(run, 10);
                half = price / 2;
                iron += half - price;
                assertEquals(iron, run.profile().banked("res.iron"));
                assertEquals(0, units(run, "res.iron"));
            }
            assertTrue(half > 0);
            RunRules.idle(run, 120);
            assertEquals(0, run.bank().broughtHome());
            assertEquals(0, run.mission().done());
            assertTrue(RunRules.events(run).stream().anyMatch(e -> e instanceof GameEvent.Refunded r && r.units().containsKey("res.iron")));
        }
    }

    @Test
    void aPriceTheBagAndTheVaultShareIsReturnedInShares() {
        try (Expedition run = RunRules.arena(Profile.fresh(1).withBank(Map.of("res.iron", 30)))) {
            RunRules.idle(run, 2);
            run.loot().stow("res.iron", 5);
            assertEquals(35, run.payable().get("res.iron"));
            assertEquals(Map.of("res.iron", 7), run.loot().charge(Cost.of("12 Fe")).units());
            assertEquals(Map.of(), run.loot().charge(Cost.FREE).units());
            assertEquals(null, run.loot().charge(Cost.of("99 Fe")));
            RunRules.stand(run, 300);
            assertEquals(null, run.payable().get("res.iron"), "out here only the bag pays");
        }
    }

    @Test
    void lootThatFindsTheWorldFullStaysWhereItFell() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            RunRules.stand(run, 300);
            RunRules.idle(run, 2);
            float x = run.player().body().centerX();
            for (int i = 0; i < 399; i++) {
                run.loot().drop("res.iron", 1, x - 200, 310);
            }
            run.loot().drop("res.glimmer", 1, x - 200, 310);
            run.loot().drop("res.glimmer", 50, x + 40, 310);
            assertEquals(50, run.nuggets().stream().filter(n -> n.resourceId().equals("res.glimmer") && n.x() > x)
                    .mapToInt(Nugget::units).sum());
            assertEquals(399, units(run, "res.iron"), "nothing is lost");
            RunRules.idle(run, 1);
            assertTrue(run.nuggets().size() <= 400, "and there are no more lumps than before: " + run.nuggets().size());
            assertEquals(399, units(run, "res.iron"));
        }
    }

    /** Level-ups drop loot while a lump is being picked up. */
    @Test
    void whatDropsDuringAPickupNeitherLosesNorDoublesAnything() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            RunRules.stand(run, 300);
            RunRules.idle(run, 2);
            float x = run.player().body().centerX();
            float y = run.player().body().centerY();
            NuggetField field = new NuggetField(run);
            for (int i = 0; i < 400; i++) {
                field.drop("res.glimmer", 1, x, y);
            }
            int[] got = {0};
            boolean[] dropped = {false};
            NuggetField.Taker taker = (_, units, _, _) -> {
                if (units > 0 && !dropped[0]) {
                    dropped[0] = true;
                    field.drop("res.iron", 1, x, y);
                    field.drop("res.glimmer", 7, x, y);
                }
                got[0] += units;
                return units == 0 ? 1 : units;
            };
            for (int i = 0; i < 300; i++) {
                field.tick(RunPhase.OBJECTIVE, taker);
            }
            assertEquals(408, got[0] + field.all().stream().mapToInt(Nugget::units).sum());
        }
    }

    @Test
    void glimmerLevelsUpAndTheGameWaitsForTheCard() {
        try (Expedition run = RunRules.scenario("cards")) {
            RunRules.idle(run, 60);
            assertEquals(2, run.level());
            assertTrue(run.paused());
            assertEquals(3, run.offer().stream().map(Card::upgradeId).collect(Collectors.toSet()).size());
            long before = run.tick();
            RunRules.idle(run, 10);
            assertEquals(before, run.tick());
            List<Card> first = run.offer();
            run.command(new Command.RerollCards());
            assertEquals(0, run.rerollsLeft());
            assertFalse(first.equals(run.offer()));
            run.command(new Command.RerollCards());
            assertTrue(RunRules.noticed(run, "msg.limit_reached"));
            Card taken = run.offer().get(1);
            run.command(new Command.PickCard(1));
            assertEquals(1, run.stats().rank(taken.upgradeId()));
            assertFalse(run.paused());
            assertTrue(RunRules.events(run).contains(new GameEvent.Acquired(taken.upgradeId(), 1)));
        }
    }

    @Test
    void cardsNeverGoBeyondTheirRanksAndTheFillerClosesTheGap() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            int ranks = Upgrades.ALL.all().stream().filter(u -> !u.id().equals(Upgrades.FILLER)
                    && u.needs().met(run.profile(), run.level(), c -> Upgrades.ALL.get(c).needs().met(run.profile(), run.level()))).mapToInt(UpgradeDef::ranks).sum();
            for (int i = 0; i < ranks; i++) {
                run.levels().freeChoice();
                Set<String> ids = new HashSet<>();
                for (Card c : run.offer()) {
                    assertTrue(c.rank() <= Upgrades.ALL.get(c.upgradeId()).ranks());
                    assertTrue(ids.add(c.upgradeId()) || c.upgradeId().equals(Upgrades.FILLER));
                }
                // A pair card has the last place, also when nothing else is left.
                int real = 0;
                while (run.offer().get(real).upgradeId().equals(Upgrades.FILLER)) {
                    real++;
                }
                run.command(new Command.PickCard(real));
            }
            run.levels().freeChoice();
            assertEquals(Set.of(Upgrades.FILLER), run.offer().stream().map(Card::upgradeId).collect(Collectors.toSet()));
            run.command(new Command.PickCard(2));
            assertEquals(10, units(run, "res.iron"));
        }
    }

    @Test
    void rarityWeightsShowInTheCards() {
        int[] seen = new int[3];
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            for (int i = 0; i < 3000; i++) {
                if (run.offer().isEmpty()) {
                    run.levels().freeChoice();
                }
                seen[Upgrades.ALL.get(run.offer().getFirst().upgradeId()).rarity().ordinal()]++;
                run.levels().dealAgain();
            }
        }
        assertEquals(0.6, seen[0] / 3000.0, 0.05);
        assertEquals(0.3, seen[1] / 3000.0, 0.05);
        assertEquals(0.1, seen[2] / 3000.0, 0.03);
    }

    @Test
    void bloodIronHealsWithTheMining() {
        try (Expedition run = RunRules.arena(Profile.fresh(1))) {
            RunRules.stand(run, 300);
            run.player().damage(1, Damage.of(50, Damage.Kind.CRUSH, 0));
            run.sheet().addRank("up.blood_iron");
            float before = run.player().health();
            Yield y = new Yield();
            y.cells[Mat.IRON] = 16 * 25;
            run.loot().mined(y, Method.DRILLED, 100, 300);
            assertEquals(before + 4, run.player().health(), 0.01f);
        }
    }

    @Test
    void theFirstTwoLevelsAreCheap() {
        assertEquals(6, LevelSystem.glimmerFor(1));
        assertEquals(16, LevelSystem.glimmerFor(1) + LevelSystem.glimmerFor(2));
        assertEquals(20, LevelSystem.glimmerFor(3));
    }

    /** Where glimmer and iron are, 200 px from someone who stands still, three seconds after they fell. */
    private static int[] lyingAfterThreeSeconds(boolean siege) {
        try (Expedition run = RunRules.scenario(siege ? "finale" : "nuggets")) {
            RunRules.idle(run, 2);
            if (siege) {
                RunRules.stand(run, -100);
            }
            assertEquals(siege, run.phase() == RunPhase.SIEGE);
            float x = run.player().body().centerX();
            int[] before = {units(run, "res.glimmer"), units(run, "res.iron")};
            run.loot().drop("res.glimmer", 5, x + 200, run.player().body().centerY());
            run.loot().drop("res.iron", 5, x + 200, run.player().body().centerY());
            RunRules.idle(run, 180);
            return new int[] {units(run, "res.glimmer") - before[0], units(run, "res.iron") - before[1]};
        }
    }

    @Test
    void inTheSiegeGlimmerComesAndOreDoesNot() {
        int[] siege = lyingAfterThreeSeconds(true);
        assertTrue(siege[0] <= 0, "glimmer left: " + siege[0]);
        assertEquals(5, siege[1]);
        assertEquals(5, lyingAfterThreeSeconds(false)[0]);
    }
}
