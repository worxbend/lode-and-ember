package io.worxbend.lodeember.core.player;

import io.worxbend.lodeember.core.api.GameEvent;
import io.worxbend.lodeember.core.api.PlayerInput;
import io.worxbend.lodeember.core.api.PlayerView;
import io.worxbend.lodeember.core.api.RunContext;
import io.worxbend.lodeember.core.api.Stat;
import io.worxbend.lodeember.core.meta.Novelty;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The two weapon slots: magazines, reloading, ore loads and the pace of fire. What a shot does is in {@link Firing}.
 * Plain rounds never run out, and nothing here can leave a weapon without them: game-design.md 11.1.
 */
final class Arsenal {
    /** A magazine that is not full reloads by itself after so many seconds without a shot. */
    private static final float TOP_UP = 2.5f;
    /** A reload never ends sooner after a press than this, so that there is time for the next press. */
    private static final float SETTLE = 0.3f;

    private static final class Slot {
        final WeaponDef def;
        String fitting;
        int ammo;
        /** What the rounds in the magazine carry, null for plain ones. */
        String load;
        /** Seconds the running reload takes in all and has left; both 0 when none runs. */
        float reload;
        float reloadLeft;
        /** The load the running reload will bring, null for plain rounds. */
        String next;
        /** The running reload was asked for with the load key, so another press steps on. */
        boolean choosing;
        /** The running reload began by itself with rounds left; a shot ends it. */
        boolean idle;
        float sinceShot;
        float cooldown;

        Slot(WeaponDef def) {
            this.def = def;
        }

        void stop() {
            reload = 0;
            reloadLeft = 0;
            next = null;
            choosing = false;
            idle = false;
        }

        int hiddenState() {
            int h = Arrays.hashCode(new int[] {def.id().hashCode(), ammo, Float.floatToIntBits(reload), Float.floatToIntBits(reloadLeft),
                    Float.floatToIntBits(cooldown), Float.floatToIntBits(sinceShot), choosing ? 1 : 0, idle ? 1 : 0});
            return ((h * 31 + text(load)) * 31 + text(next)) * 31 + text(fitting);
        }
    }

    private final RunContext ctx;
    private final Firing firing;
    private final Slot[] slots = new Slot[2];
    /** Weapons put away during the run, as they were. */
    private final Map<String, Slot> rack = new TreeMap<>();
    private final Map<String, String> fittings = new TreeMap<>();
    /** Magazines packed at the Forge: load ids, null for an empty pocket. */
    private final String[] pockets = new String[Loads.MOST_PACKED];
    private int hand;
    /** The load used last, which the key offers first. */
    private String last;
    private boolean loadHeld;

    Arsenal(RunContext ctx, Firing firing) {
        this.ctx = ctx;
        this.firing = firing;
    }

    private static int text(String id) {
        return id == null ? 0 : id.hashCode();
    }

    /** A weapon arrives with a full magazine. One that was put away with an ore load still has it. */
    void equip(int place, String id) {
        if (id == null || slots[place] == null || !slots[place].def.id().equals(id)) {
            Slot old = slots[place];
            slots[place] = null;
            if (id != null) {
                slots[place] = take(1 - place, id);
            }
            if (old != null) {
                rack.put(old.def.id(), old);
            }
        }
        if (slots[hand] == null && slots[1 - hand] != null) {
            hand = 1 - hand;
        }
    }

    private Slot take(int other, String id) {
        if (slots[other] != null && slots[other].def.id().equals(id)) {
            Slot s = slots[other];
            slots[other] = null;
            return s;
        }
        Slot s = rack.remove(id);
        if (s == null) {
            s = new Slot(Weapons.ALL.get(id));
            s.fitting = fittings.get(id);
        }
        s.stop();
        if (s.load == null) {
            s.ammo = magazine(s.def);
        }
        return s;
    }

    /** Changes the fitting of a weapon, null for the plain one. The magazine stays as it is. */
    void fit(String weapon, String fitting) {
        if (fitting == null) {
            fittings.remove(weapon);
        } else {
            fittings.put(weapon, fitting);
        }
        for (Slot s : slots) {
            if (s != null && s.def.id().equals(weapon)) {
                s.fitting = fitting;
            }
        }
        if (rack.containsKey(weapon)) {
            rack.get(weapon).fitting = fitting;
        }
    }

    void select(int place) {
        if (place >= 0 && place < slots.length && slots[place] != null) {
            hand = place;
        }
    }

    /** One more shot for a weapon that is carried, up to a full magazine. */
    void load(String weapon) {
        for (Slot s : slots) {
            if (s != null && s.def.id().equals(weapon) && s.reload == 0) {
                s.ammo = Math.min(magazine(s.def), s.ammo + 1);
            }
        }
    }

    int hand() {
        return hand;
    }

    private int magazine(WeaponDef def) {
        return Math.max(1, Math.round(def.magazine() * ctx.stats().get(Stat.MAGAZINE)));
    }

    /** @param free false while the hands are busy with the drill */
    void tick(PlayerInput in, Aim aim, boolean free, float fury, float dt) {
        for (Slot s : slots) {
            if (s != null) {
                pass(s, aim, dt);
            }
        }
        Slot s = slots[hand];
        boolean pressed = in.is(PlayerInput.LOAD) && !loadHeld;
        loadHeld = in.is(PlayerInput.LOAD);
        if (s != null) {
            use(s, in, aim, free, pressed, fury);
        }
        firing.tick();
    }

    private void use(Slot s, PlayerInput in, Aim aim, boolean free, boolean pressed, float fury) {
        if (in.is(PlayerInput.RELOAD)) {
            plain(s, aim);
        } else if (pressed && ctx.shows(Novelty.LOADS)) {
            choose(s, aim);
        }
        boolean ready = s.reload == 0 || s.idle;
        // A hair of tolerance, or rounding would cost every shot a tick.
        if (in.is(PlayerInput.FIRE) && free && ready && s.cooldown <= 1e-4f) {
            s.stop();
            shoot(s, aim, fury);
        }
        firing.fitted.tick(s.def, s.fitting, in.is(PlayerInput.FIRE) && free, s.reload == 0 || s.idle, aim);
    }

    private void shoot(Slot s, Aim aim, float fury) {
        FittingDef f = s.fitting == null ? null : Fittings.ALL.get(s.fitting);
        // With too few rounds left the weapon shoots like a plain one, so the last ones are never stuck.
        boolean fitted = f != null && s.ammo >= f.rounds();
        s.cooldown += 1 / ((fitted ? f.rate() : s.def.rate()) * ctx.stats().get(Stat.FIRE_RATE));
        s.sinceShot = 0;
        Round round = new Round(s.load, fitted ? s.fitting : null, s.ammo);
        s.ammo -= fitted ? f.rounds() : 1;
        firing.shoot(s.def, round, aim, fury);
        if (s.ammo <= 0) {
            s.load = null;
            start(s, null, aim);
        }
    }

    /** Both weapons reload, the one on the back too. */
    private void pass(Slot s, Aim aim, float dt) {
        // The rest of a tick carries over while firing goes on, so the average rate is exact.
        s.cooldown = Math.max(-dt, s.cooldown - dt);
        s.sinceShot = Math.min(TOP_UP, s.sinceShot + dt);
        if (s.reload > 0) {
            s.reloadLeft -= dt;
            if (s.reloadLeft <= 0) {
                finish(s);
            }
        } else if (s.load == null && s.ammo < magazine(s.def) && s.sinceShot >= TOP_UP) {
            start(s, null, aim);
            s.idle = true;
        }
    }

    // Reloading

    private void start(Slot s, String load, Aim aim) {
        s.idle = false;
        s.next = load;
        s.reload = seconds(s.def, load);
        s.reloadLeft = s.reload;
        ctx.events().cue("sfx.reload_start", aim.x(), aim.y());
    }

    private float seconds(WeaponDef def, String load) {
        float usual = Math.max(RunContext.DT, def.reload() * ctx.stats().get(Stat.RELOAD_TIME));
        return load != null && pocketWith(load) >= 0 ? Math.min(usual, Loads.PACKED_RELOAD) : usual;
    }

    /** The ore is taken only now, so changing one's mind on the way costs nothing. */
    private void finish(Slot s) {
        String load = s.next;
        if (load != null && !spend(Loads.ALL.get(load))) {
            ctx.events().emit(new GameEvent.Notice("msg.load_gone"));
            load = null;
        }
        s.stop();
        s.load = load;
        s.ammo = magazine(s.def);
        if (load != null) {
            last = load;
            ctx.events().cue("sfx.load_" + load.substring("load.".length()), ctx.player().body().centerX(), ctx.player().body().centerY());
        }
        ctx.events().cue("sfx.reload_end", ctx.player().body().centerX(), ctx.player().body().centerY());
    }

    /** A packed magazine first, else ore from the bag. Never the Vault: nobody should spend it by mistake. */
    private boolean spend(LoadDef load) {
        int pocket = pocketWith(load.id());
        if (pocket >= 0) {
            pockets[pocket] = null;
            return true;
        }
        return carried(load) && ctx.loot().pay(load.cost());
    }

    private boolean carried(LoadDef load) {
        return ctx.loot().bag().count(load.resource()) >= load.units();
    }

    /** The reload key: plain rounds. Ore rounds that are left stay, so that a habit does not throw them away. */
    private void plain(Slot s, Aim aim) {
        if (s.reload > 0) {
            s.next = null;
            s.choosing = false;
            s.idle = false;
            if (s.load != null) {
                s.stop();
            }
        } else if (s.load != null) {
            ctx.events().emit(new GameEvent.Notice("msg.load_in"));
        } else if (s.ammo < magazine(s.def)) {
            start(s, null, aim);
        }
    }

    // Ore loads

    /** What the weapon takes and the player can pay right now, in the order of the key: the contract's ore last. */
    private List<String> ring(Slot s) {
        List<String> ring = new ArrayList<>();
        String wanted = null;
        for (LoadDef d : Loads.ALL.all()) {
            if (d.fits(s.def.id()) && (pocketWith(d.id()) >= 0 || carried(d))) {
                if (d.resource().equals(ctx.spec().resourceId())) {
                    wanted = d.id();
                } else {
                    ring.add(d.id());
                }
            }
        }
        if (wanted != null) {
            ring.add(wanted);
        }
        return ring;
    }

    /** The load key: the load used last, then with every press the next one, plain rounds after the last of them. */
    private void choose(Slot s, Aim aim) {
        List<String> ring = ring(s);
        boolean full = s.ammo == magazine(s.def);
        if (s.reload == 0 && full) {
            // Nothing would change.
            ring.remove(s.load);
        }
        if (s.reload > 0 && s.choosing) {
            int at = ring.indexOf(s.next) + 1;
            change(s, at < ring.size() ? ring.get(at) : null);
        } else if (ring.isEmpty()) {
            ctx.events().emit(new GameEvent.Notice("msg.no_load"));
            ctx.events().cue("sfx.ui_deny", aim.x(), aim.y());
        } else {
            String first = ring.contains(last) ? last : ring.getFirst();
            if (s.reload > 0) {
                s.idle = false;
                change(s, first);
            } else {
                start(s, first, aim);
                s.reloadLeft = Math.max(s.reloadLeft, SETTLE);
            }
            s.choosing = true;
        }
    }

    /** Another load for the running reload; the time already spent counts. Plain rounds need none if some are left. */
    private void change(Slot s, String load) {
        if (load == null && (s.load != null || s.ammo == magazine(s.def))) {
            s.stop();
            return;
        }
        float spent = s.reload - s.reloadLeft;
        s.next = load;
        s.reload = seconds(s.def, load);
        s.reloadLeft = Math.max(SETTLE, s.reload - spent);
        s.reload = Math.max(s.reload, s.reloadLeft);
    }

    // Packed magazines

    private int pocketWith(String load) {
        return Arrays.asList(pockets).indexOf(load);
    }

    void pack(int pocket, String load) {
        pockets[pocket] = load;
    }

    /** One entry per pocket the Forge gives, null for an empty one. */
    List<String> pockets() {
        int n = Math.clamp(Math.round(ctx.stats().get(Stat.POCKETS)), 0, pockets.length);
        return Arrays.asList(Arrays.copyOf(pockets, n));
    }

    List<PlayerView.WeaponView> views() {
        List<PlayerView.WeaponView> views = new ArrayList<>();
        for (Slot s : slots) {
            if (s == null) {
                views.add(null);
                continue;
            }
            // A magazine that is topped up by itself can be fired from all the time, so it counts as ready.
            float reload01 = s.reload == 0 || s.idle ? 0 : Math.clamp(1 - s.reloadLeft / s.reload, 0.01f, 1);
            views.add(new PlayerView.WeaponView(s.def.id(), Math.max(0, s.ammo), magazine(s.def), reload01, s.load, s.next, s.choosing,
                    s.fitting));
        }
        return views;
    }

    int hiddenState() {
        int h = hand * 31 + text(last);
        for (Slot s : slots) {
            h = h * 31 + (s == null ? 0 : s.hiddenState());
        }
        for (Slot s : rack.values()) {
            h = h * 31 + s.hiddenState();
        }
        for (String p : pockets) {
            h = h * 31 + text(p);
        }
        return ((h * 31 + fittings.hashCode()) * 31 + (loadHeld ? 1 : 0)) * 31 + firing.hiddenState();
    }
}
