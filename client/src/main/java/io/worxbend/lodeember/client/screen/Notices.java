package io.worxbend.lodeember.client.screen;

import io.worxbend.lodeember.client.gfx.Palette;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/** The short lines of news at the top of the HUD: which stand there now, and which have to wait or go. */
final class Notices {
    /** Ticks a line stays, and how many stand there at once. */
    private static final int STAY = 150;
    private static final int LINES = 2;
    /** Praise that may wait for its turn. */
    private static final int WAITING = 2;
    /** Ticks after which something that explains a place or a foe is no longer worth telling. */
    private static final int STALE = 12 * 60;

    /** What goes first when there is not room for all. */
    enum Rank { WARNING, NEWS, LESSON, PRAISE }

    static final class Line {
        private final String text;
        private final int rgb;
        private final Rank rank;
        private int age;
        private int waited;

        private Line(String text, int rgb, Rank rank) {
            this.text = text;
            this.rgb = rgb;
            this.rank = rank;
        }

        String text() {
            return text;
        }

        /** Fades at the end. */
        int color() {
            return age < STAY - 20 ? rgb : Palette.mix(rgb, Palette.INK[1], (age - STAY + 20) / 25f);
        }
    }

    private final List<Line> shown = new ArrayList<>();
    private final Deque<Line> praise = new ArrayDeque<>();
    /** What is new to somebody: one at a time, and never beside a warning. */
    private final Deque<Line> lessons = new ArrayDeque<>();

    static Rank rank(String id) {
        if (id.startsWith("msg.siege_") || id.startsWith("msg.wave_") || id.startsWith("msg.with_") || id.startsWith("msg.scout") || id.startsWith("msg.weight_") || id.equals("msg.wake_warning")) {
            return Rank.WARNING;
        }
        if (id.startsWith("msg.joy.layer_") || id.startsWith("msg.works.") || id.startsWith("msg.coat_") || id.equals("msg.shards_open")) {
            return Rank.LESSON;
        }
        // A glutton runs away; the rest of the good news can wait.
        return id.startsWith("msg.joy.") && !id.equals("msg.joy.glutton") ? Rank.PRAISE : Rank.NEWS;
    }

    /** Warnings first, and they push praise out. Of praise one line at a time: the next waits, and what is too much is dropped. */
    void say(String text, int rgb, Rank rank) {
        Line line = new Line(text, rgb, rank);
        if (rank == Rank.PRAISE) {
            if (praise.size() < WAITING && !has(praise, text) && !has(shown, text)) {
                praise.add(line);
            }
            cheer();
            return;
        }
        if (rank == Rank.LESSON) {
            if (!has(lessons, text) && !has(shown, text)) {
                lessons.add(line);
            }
            teach();
            return;
        }
        if (rank == Rank.WARNING) {
            praise.clear();
            shown.removeIf(l -> l.rank == Rank.PRAISE);
            for (Line l : List.copyOf(shown)) {
                if (l.rank == Rank.LESSON) {
                    putOff(l);
                }
            }
        }
        shown.removeIf(l -> l.text.equals(text));
        int at = 0;
        while (at < shown.size() && shown.get(at).rank.compareTo(rank) < 0) {
            at++;
        }
        shown.add(at, line);
        while (shown.size() > LINES) {
            Line last = shown.getLast();
            if (last.rank == Rank.LESSON) {
                putOff(last);
            } else {
                shown.removeLast();
            }
        }
    }

    /** Somebody who had no time to read it sees it again when the warning has gone. */
    private void putOff(Line l) {
        shown.remove(l);
        if (l.age < STAY / 2) {
            l.age = 0;
            l.waited = 0;
            lessons.addFirst(l);
        }
    }

    private void teach() {
        boolean free = shown.size() < LINES && shown.stream().noneMatch(l -> l.rank == Rank.WARNING || l.rank == Rank.LESSON);
        if (free && !lessons.isEmpty()) {
            Line next = lessons.remove();
            int at = (int) shown.stream().filter(l -> l.rank == Rank.NEWS).count();
            shown.add(at, next);
        }
    }

    private static boolean has(Iterable<Line> lines, String text) {
        for (Line l : lines) {
            if (l.text.equals(text)) {
                return true;
            }
        }
        return false;
    }

    /** Lets the next praise in when there is room for it and nothing to warn of. */
    private void cheer() {
        if (!praise.isEmpty() && shown.size() < LINES && shown.stream().allMatch(l -> l.rank == Rank.NEWS)) {
            shown.add(praise.remove());
        }
    }

    void tick() {
        shown.forEach(l -> l.age++);
        shown.removeIf(l -> l.age > STAY);
        lessons.forEach(l -> l.waited++);
        lessons.removeIf(l -> l.waited > STALE);
        teach();
        cheer();
    }

    List<Line> shown() {
        return Collections.unmodifiableList(shown);
    }
}
