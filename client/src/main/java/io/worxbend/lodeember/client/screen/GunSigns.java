package io.worxbend.lodeember.client.screen;

import io.worxbend.lodeember.client.gfx.Canvas;
import io.worxbend.lodeember.client.gfx.Glyph;
import io.worxbend.lodeember.client.gfx.LoadInk;
import io.worxbend.lodeember.client.gfx.Palette;
import io.worxbend.lodeember.client.gfx.PixelFont;
import io.worxbend.lodeember.core.api.PlayerView;
import io.worxbend.lodeember.core.api.PlayerView.WeaponView;
import io.worxbend.lodeember.core.api.RunView;
import io.worxbend.lodeember.core.meta.Resources;
import io.worxbend.lodeember.core.player.Fittings;
import io.worxbend.lodeember.core.player.LoadDef;
import io.worxbend.lodeember.core.player.Loads;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** What the HUD says about the magazines: the ore in them, the one being chosen, packed ones, and the reload at the reticle. */
final class GunSigns {
    /** Ticks the line about the chosen ore stays after the reload. */
    static final int STAY = 36;
    /** Ticks for which the key of the other weapon calls: two blinks. */
    static final int CALL = 32;
    private static final int BLINK = 8;
    private static final int DOTS = 12;
    private static final int MOST_TICKS = 6;

    /** @param load null for plain rounds; @param owed the ore is the one the contract asks for */
    record Choice(String load, String text, boolean owed) {}

    private final RunView run;
    private Choice choice;
    private int choiceAge = STAY;
    private boolean wasChoosing;
    private String wasNext;
    private int wasSlot;
    private boolean trigger;
    private int callAge = CALL;

    GunSigns(RunView run) {
        this.run = run;
    }

    private WeaponView hand() {
        return weapon(run.player().weaponSlot());
    }

    private WeaponView weapon(int slot) {
        List<WeaponView> all = run.player().weapons();
        return slot < all.size() ? all.get(slot) : null;
    }

    /** Once per tick of the run. */
    void tick() {
        callAge = Math.min(CALL, callAge + 1);
        choiceAge = Math.min(STAY, choiceAge + 1);
        WeaponView w = hand();
        int slot = run.player().weaponSlot();
        boolean choosing = w != null && w.choosing();
        if (choosing) {
            choice = say(w.next());
            choiceAge = 0;
        } else if (wasChoosing && slot == wasSlot && w != null && !Objects.equals(w.load(), wasNext)) {
            // The last press went past the last ore, or the ore was gone: it stays what it is.
            choice = w.load() == null ? say(null) : new Choice(w.load(), Loads.ALL.get(w.load()).name() + " stays in", false);
        }
        wasChoosing = choosing;
        wasNext = choosing ? w.next() : null;
        wasSlot = slot;
    }

    private Choice say(String load) {
        if (load == null) {
            return new Choice(null, "Plain rounds", false);
        }
        LoadDef d = Loads.ALL.get(load);
        if (run.player().pockets().contains(load)) {
            return new Choice(load, d.name() + ": packed", false);
        }
        return new Choice(load, d.name() + ": " + d.units() + " of " + run.bag().count(d.resource()) + " "
                + Resources.ALL.get(d.resource()).name().toLowerCase(Locale.ROOT), owed(d));
    }

    private boolean owed(LoadDef d) {
        return d.resource().equals(run.spec().resourceId()) && run.mission().progress01() < 1;
    }

    /** The line to show, or null. */
    Choice choice() {
        return choiceAge < STAY ? choice : null;
    }

    /** Would the load key do something for this weapon? */
    boolean offers(WeaponView w) {
        PlayerView p = run.player();
        return w != null && p.loads() && w.load() == null && Loads.ALL.all().stream().anyMatch(d -> d.fits(w.id())
                && (p.pockets().contains(d.id()) || run.bag().count(d.resource()) >= d.units()));
    }

    /**
     * Told in every tick whether fire is held. True if it was pressed just now and the gun could not answer; then the key of the
     * other weapon calls, if that one could.
     */
    boolean dry(boolean held) {
        boolean pressed = held && !trigger;
        trigger = held;
        WeaponView w = hand();
        if (!pressed || w == null || w.reload01() == 0 || run.player().dead()) {
            return false;
        }
        WeaponView other = weapon(1 - run.player().weaponSlot());
        if (other != null && other.reload01() == 0) {
            callAge = 0;
        }
        return true;
    }

    /** Should the key of this slot be lit up now? @param still without blinking */
    boolean calls(int slot, boolean still) {
        return slot != run.player().weaponSlot() && callAge < CALL && (still || callAge / BLINK % 2 == 0);
    }

    // Drawing

    /** The ore in a magazine: a strip along the bottom of the slot, and its picture left of the number. */
    static void loaded(Canvas c, String load, int ammo, int x, int y, int width) {
        c.fill(x + 1, y + 21, width - 2, 2, LoadInk.color(load), 1);
        int left = x + width - 2 - PixelFont.width(Integer.toString(ammo)) - 10;
        c.fill(left - 1, y + 13, 9, 8, Palette.INK[0], 0.8f);
        LoadInk.sign(c, load, left, y + 13);
    }

    /** Magazines packed at home, side by side. Empty pockets say nothing. */
    static void packed(Canvas c, List<String> pockets, int x, int y) {
        int at = x;
        for (String load : pockets) {
            if (load == null) {
                continue;
            }
            c.fill(at - 1, y - 1, 15, 9, Palette.INK[0], 0.8f);
            // A cartridge: a bright tip on a brass case.
            c.fill(at + 1, y, 3, 1, LoadInk.color(load), 1);
            c.fill(at, y + 1, 5, 3, LoadInk.color(load), 1);
            c.fill(at, y + 4, 5, 3, Palette.BRASS[3], 1);
            LoadInk.sign(c, load, at + 6, y);
            at += 16;
        }
    }

    /** Where the line about the choice stands: left, top, width, height. */
    float[] line(int x, int bottom, List<float[]> taken) {
        Choice now = choice();
        int w = PixelFont.width(now.text()) + (now.load() == null ? 0 : 10) + (now.owed() ? 10 : 0) + 6;
        int y = bottom - 11;
        for (int pass = 0; pass < taken.size(); pass++) {
            for (float[] o : taken) {
                if (Math.abs(o[0] - x - w / 2f) < o[2] + w / 2f && Math.abs(o[1] - y - 5.5f) < o[3] + 5.5f) {
                    y = Math.round(o[1] - o[3]) - 12;
                }
            }
        }
        return new float[] {x, y, w, 11};
    }

    void choice(Canvas c, float[] at) {
        Choice now = choice();
        c.fill(at[0], at[1], at[2], at[3], Palette.INK[0], 0.8f);
        float x = at[0] + 3;
        if (now.load() != null) {
            LoadInk.sign(c, now.load(), x, at[1] + 2);
            x += 10;
        }
        c.text(now.text(), x, at[1] + 2, Palette.BONE[5]);
        if (now.owed()) {
            // The mark of what the contract wants, as on its arrows.
            c.glyph(Glyph.TARGET, at[0] + at[2] - 10, at[1] + 2);
        }
    }

    /** Pulls of the trigger that are left: a fitted shot takes several rounds, and what is too few for one goes out as plain rounds. */
    static int shots(WeaponView w) {
        int rounds = w.fitting() == null ? 1 : Fittings.ALL.get(w.fitting()).rounds();
        return w.ammo() / rounds + w.ammo() % rounds;
    }

    /** Dots around the reticle that fill clockwise, or short ticks below it when little is left. Nothing while all is well. */
    static void atReticle(Canvas c, WeaponView w, float x, float y, int size, int rgb) {
        if (w.reload01() > 0) {
            int full = (int) (w.reload01() * DOTS);
            int color = w.next() == null ? rgb : LoadInk.color(w.next());
            int radius = 7 + size;
            for (int i = 0; i < DOTS; i++) {
                double a = Math.PI * 2 * i / DOTS - Math.PI / 2;
                float px = x + Math.round(Math.cos(a) * radius);
                float py = y + Math.round(Math.sin(a) * radius);
                boolean on = i <= full;
                if (on) {
                    c.fill(px, py, 2, 2, Palette.INK[0], 0.8f);
                }
                c.fill(px, py, 1, 1, on ? color : Palette.INK[0], on ? 1 : 0.6f);
            }
            if (w.next() != null) {
                c.fill(x + radius, y + radius, 9, 9, Palette.INK[0], 0.7f);
                LoadInk.sign(c, w.next(), x + radius + 1, y + radius + 1);
            }
        } else if (w.ammo() * 4 <= w.magazine()) {
            int n = Math.min(MOST_TICKS, shots(w));
            float left = x - (n * 3 - 2) / 2;
            float top = y + 10 + size * 2;
            for (int i = 0; i < n; i++) {
                c.fill(left + i * 3 + 1, top + 1, 1, 3, Palette.INK[0], 0.7f);
                c.fill(left + i * 3, top, 1, 3, rgb, 1);
            }
        }
    }
}
