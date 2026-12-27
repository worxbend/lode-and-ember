package io.worxbend.lodeember.client.screen;

import io.worxbend.lodeember.core.api.Bonus;
import io.worxbend.lodeember.core.api.ShardsView;
import io.worxbend.lodeember.core.api.SiegeAct;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.enemy.EnemyTypes;
import io.worxbend.lodeember.core.meta.Commissions;
import io.worxbend.lodeember.core.meta.Feats;
import io.worxbend.lodeember.core.meta.Resources;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Words for ids and numbers. */
final class Texts {
    private static final Map<String, String> MESSAGES = Map.ofEntries(
            Map.entry("msg.not_ready", "Not now"),
            Map.entry("msg.no_load", "No ore to load"), Map.entry("msg.load_gone", "The ore is gone: plain rounds"),
            Map.entry("msg.load_in", "Shoot the ore rounds first"),
            Map.entry("msg.bag_full", "Bag full"),
            Map.entry("msg.cannot_pay", "Not enough ore"),
            Map.entry("msg.joy.lodeback", "The lodeback carried something rare"),
            Map.entry("msg.bedrock", "Bedrock. No drill gets through"),
            Map.entry("msg.no_room", "No room here"),
            Map.entry("msg.limit_reached", "Limit reached"),
            Map.entry("msg.wake_warning", "Finishing this will wake the Deep"),
            Map.entry("msg.gate_unpowered", "That gate has no power"),
            Map.entry("msg.save_failed", "The save could not be written. Check the disk"),
            Map.entry("msg.vein_found", "The ground shifts: a new vein, marked on the map"),
            Map.entry("msg.wave_borers", "Borers: the rock is moving"),
            Map.entry("msg.wave_flood", "Skitterlings, a great many"),
            Map.entry("msg.wave_spitters", "Spitters are coming. Find cover"),
            Map.entry("msg.wave_cinderticks", "Cinderticks. Keep your distance"),
            Map.entry("msg.wave_rimebacks", "Rimebacks. Fire strips their armour"),
            Map.entry("msg.wave_magmaws", "Magmaws. Water stops them"),
            Map.entry("msg.with_borers", "And borers with them"),
            Map.entry("msg.with_spitters", "And spitters behind them"),
            Map.entry("msg.with_cinderticks", "And cinderticks among them"),
            Map.entry("msg.scout", "A scout. Kill it before it calls the others"),
            Map.entry("msg.scout_called", "The scout has called: the wave comes now"),
            Map.entry("msg.joy.scout", "The scout is silenced"),
            Map.entry("msg.joy.glutton", "A glutton! Its belly is full of ore"),
            Map.entry("msg.coat_tarred", "Tarred ones: fire spreads from them"),
            Map.entry("msg.coat_rimed", "Rimed ones burst into cold. Keep off"),
            Map.entry("msg.coat_slagged", "Slagged: water, cold or a blast cracks it"),
            Map.entry("msg.coat_gassed", "Gassed ones leave gas. Mind the sparks"),
            Map.entry("msg.coat_finned", "Finned ones swim as fast as they run"),
            Map.entry("msg.siege_left", "They come from the left"),
            Map.entry("msg.siege_right", "They come from the right"),
            Map.entry("msg.siege_heavy", "Something heavy is coming"),
            Map.entry("msg.siege_all", "All of them now"),
            Map.entry("msg.siege_nests", "Nests are landing. Break or burn them"),
            Map.entry("msg.siege_sappers", "Sappers: they run for walls and turrets"),
            Map.entry("msg.siege_balloons", "Balloons over the roofs. Shoot them early"),
            Map.entry("msg.siege_plan", "The swarm gathers at the base"),
            Map.entry("msg.weight_left", "Far weight stuck. Stand by it"),
            Map.entry("msg.weight_right", "Near weight stuck. Stand by it"),
            Map.entry("msg.shards_open", "Embershards above: the lava wants them"),
            Map.entry("msg.shard_taken", "Embershard: the lava climbs faster now"),
            Map.entry("msg.shard_lost", "The lava took an embershard"),
            Map.entry("msg.heavy_share", "Heavy ore: the Vault adds a quarter"),
            Map.entry("msg.ice_above", "Ice above the ceiling: shoot it down on her"),
            Map.entry("msg.joy.shift", "Shift done: more pay at the Ascender"),
            Map.entry("msg.joy.shift_unpaid", "Shift done: the guild pays for no more"),
            Map.entry("msg.joy.crate", "The crate is safe in the Vault"),
            Map.entry("msg.joy.layer_dust", "Dust Galleries: the roof is loose"),
            Map.entry("msg.joy.layer_blackdamp", "Blackdamp Works: mind the gas"),
            Map.entry("msg.joy.layer_drowned", "Drowned Halls: water everywhere"),
            Map.entry("msg.joy.layer_glass", "Glass Deep: slow rock, little lava"),
            Map.entry("msg.no_coal", "No coal. Press again to burn other ore instead"),
            Map.entry("msg.needs_water", "It needs water, not more coal"),
            Map.entry("msg.network_broken", "The network is broken: stand by the gate to crank it"),
            Map.entry("msg.gate_too_far", "That gate is too far for a broken network"),
            Map.entry("msg.relay_dark", "The Deep holds the network: stand by to crank it"),
            Map.entry("msg.works.t1", "Sunken store: hollow under the clay"),
            Map.entry("msg.works.t2", "Powder magazine: the tank is full"),
            Map.entry("msg.works.t3", "Frozen foundry: gold on a bed of coal"),
            Map.entry("msg.works.t4", "The dam: glimmer for drowning the lava"),
            Map.entry("msg.dam_glows", "Glimmer when the lava is cold: water above"),
            Map.entry("msg.vent_thick", "Too thick for the siphon: drown or drain it"),
            Map.entry("msg.queen_whole", "No new crack: hurt her while she steams"),
            Map.entry("msg.joy.queen_cracks", "Her plates crack, and stay cracked"),
            Map.entry("msg.joy.works", "Old works solved: glimmer for the finder"),
            Map.entry("msg.survey_old", "Nothing new on that page. Read another"),
            Map.entry("msg.joy.survey", "The survey is on your map"),
            Map.entry("msg.guardian", "Kill the guardian, or lure it away"));

    private static final Map<Stat, String> STATS = Map.ofEntries(
            Map.entry(Stat.MAX_HEALTH, "Health"), Map.entry(Stat.BASE_HEAL, "Healing per second"), Map.entry(Stat.REVIVES, "Revives per run"),
            Map.entry(Stat.FIRE_TAKEN, "Damage from heat"), Map.entry(Stat.BAG, "Bag"), Map.entry(Stat.PICKUP_RADIUS, "Pickup reach"), Map.entry(Stat.WEAPON_DAMAGE, "Weapon damage"),
            Map.entry(Stat.DRILL_POWER, "Drill power"), Map.entry(Stat.REROLLS, "Card rerolls per run"), Map.entry(Stat.GATE_FUEL, "Gate fuel"),
            Map.entry(Stat.GATE_CRANK, "Seconds to crank"), Map.entry(Stat.RECALL_LOSS, "Lost by a recall"),
            Map.entry(Stat.STRUCTURE_COST, "Price of structures"), Map.entry(Stat.RAMPART_TURRETS, "Turrets in the siege"),
            Map.entry(Stat.RAMPART_TURRET_DAMAGE, "Turret damage"), Map.entry(Stat.RAMPART_HEALTH, "Wall health"),
            Map.entry(Stat.POCKETS, "Packed magazines"));

    /** Good news, which has sounds of its own. */
    private static final String JOY = "msg.joy.";
    private static final String SEEN = "seen.";

    private Texts() {}

    /** Unknown ids are shown as they are, so that a mismatch is seen. */
    static String message(String id) {
        String commission = id.substring(id.indexOf('.') + 1);
        if (Commissions.ALL.has(commission)) {
            return "Commission done: " + Commissions.ALL.get(commission).name();
        }
        String joy = id.startsWith(JOY) ? id.substring(JOY.length()) : "";
        if (Feats.ALL.has(joy)) {
            return "Feat: " + Feats.ALL.get(joy).name();
        }
        if (joy.startsWith(SEEN)) {
            return "First kill: " + EnemyTypes.ALL.get(joy.substring(SEEN.length())).name();
        }
        return MESSAGES.getOrDefault(id, id);
    }

    /** "+6 iron, 1 gold back in the Vault". */
    static String refund(Map<String, Integer> units) {
        return "+" + units.entrySet().stream().map(e -> e.getValue() + " " + Resources.ALL.get(e.getKey()).name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(", ")) + " back in the Vault";
    }

    /** "Shards 2 of 3: +30 ore". Which ores, the summary tells. */
    static String shards(ShardsView s) {
        return "Shards " + s.carried() + " of " + s.opened() + ": +" + s.pay().units().values().stream().mapToInt(Integer::intValue).sum() + " ore";
    }

    static String stat(Stat stat) {
        return STATS.getOrDefault(stat, stat.name().toLowerCase(Locale.ROOT).replace('_', ' '));
    }

    static String value(Bonus b) {
        if (b.op() == Bonus.Op.PERCENT) {
            return (b.amount() > 0 ? "+" : "") + Math.round(b.amount() * 100) + "%";
        }
        return switch (b.stat()) {
            case RECALL_LOSS -> Math.round(b.amount() * 100) + "%";
            case RAMPART_TURRET_DAMAGE -> "x" + number(b.amount());
            default -> number(b.amount());
        };
    }

    /** At most one digit after the point, none if it is whole. */
    static String number(float x) {
        return x == Math.round(x) ? Integer.toString(Math.round(x)) : String.format(Locale.ROOT, "%.1f", x);
    }

    /** Minutes and seconds, rounded up, so that a countdown ends at 0:00. */
    static String clock(float seconds) {
        int s = Math.max(0, (int) Math.ceil(seconds - 1e-3));
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** What the player is waiting for, by {@code Channel} id. */
    static String channel(String id) {
        return switch (id) {
            case "recall" -> "Recalling";
            case "teleport" -> "Opening the gate";
            case "crank" -> "Cranking";
            case "repair" -> "Repairing";
            case "leave" -> "Leaving early";
            case "weight" -> "Freeing the weight";
            default -> id;
        };
    }

    /** What an act of the siege is about, for a list. */
    static String act(SiegeAct act) {
        return switch (act) {
            case ONE_SIDE -> "one side";
            case HEAVY -> "heavy ones";
            case ALL -> "all of them";
            case NESTS -> "nests";
            case SAPPERS -> "sappers";
            case BALLOONS -> "balloons";
        };
    }

    static String roman(int n) {
        return switch (n) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> Integer.toString(n);
        };
    }
}
