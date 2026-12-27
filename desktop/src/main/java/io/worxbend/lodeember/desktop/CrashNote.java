package io.worxbend.lodeember.desktop;

import io.worxbend.lodeember.client.app.Version;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Tells a player what went wrong when there is no game to say it in. */
final class CrashNote {
    private static final String REPORT = "https://github.com/worxbend/lode-and-ember/issues";

    private CrashNote() {}

    /** What may help, in plain words. */
    static String advice(Throwable e) {
        String all = trace(e);
        if (all.contains("GLFW") || all.contains("OpenGL") || all.contains("Couldn't create window")) {
            return "No window could be opened. Lode & Ember needs a desktop session and a graphics driver with OpenGL 3.2.";
        }
        return "Lode & Ember has stopped because of an error. What was banked is saved.";
    }

    static String trace(Throwable e) {
        StringWriter text = new StringWriter();
        e.printStackTrace(new PrintWriter(text, true));
        return text.toString();
    }

    /**
     * The file for a report: which build, on what, doing what, and where it broke.
     *
     * @param about lines of the game itself
     */
    static String note(Throwable e, List<String> about, String kind) {
        String text = "Lode & Ember " + Version.NAME + ", " + kind + ", " + System.getProperty("os.arch") + "\n"
                + "Java " + System.getProperty("java.version") + ", " + System.getProperty("os.name") + " " + System.getProperty("os.version") + "\n"
                + String.join("\n", about) + "\n\n" + trace(e);
        return anonymous(text, System.getProperty("user.home"), System.getProperty("user.name"));
    }

    /** People post this in public, so it must not name them. */
    static String anonymous(String text, String home, String user) {
        String out = text;
        if (home != null && home.length() > 1) {
            out = out.replace(home, "~");
        }
        return user == null || user.isEmpty() ? out : out.replaceAll("(?<=/)" + Pattern.quote(user) + "(?![\\w.-])", "USER");
    }

    /** What the player installed. */
    static String kind(Map<String, String> env, Path java) {
        if (env.containsKey("FLATPAK_ID")) {
            return "Flatpak";
        }
        if (env.containsKey("APPIMAGE")) {
            return "AppImage";
        }
        // packaging/launcher.sh runs the Java next to it.
        Path beside = java.resolveSibling("jvm.options");
        return java.endsWith("runtime") && Files.exists(beside) ? "tar.gz" : "built from source";
    }

    /** The temporary folder of a Flatpak is gone with it; its data folder can be reached from outside. */
    private static Path folder() {
        String data = System.getenv("XDG_DATA_HOME");
        return Path.of(System.getenv("FLATPAK_ID") != null && data != null ? data : System.getProperty("java.io.tmpdir"));
    }

    /** Leaves the details in a file and, if nobody watches a terminal, opens a message box with the desktop's own tool. */
    static void show(Throwable e, String advice, List<String> about) {
        String text = advice;
        Path file = folder().resolve("lode-and-ember-error-" + ProcessHandle.current().pid() + ".txt");
        try {
            Files.writeString(file, note(e, about, kind(System.getenv(), Path.of(System.getProperty("java.home")))));
            text += "\n\nPlease report it at " + REPORT + " and attach this file:\n" + file;
        } catch (IOException unwritable) {
            System.err.println("No error file: " + unwritable.getMessage());
        }
        System.err.println(text);
        if (System.getenv("DISPLAY") == null && System.getenv("WAYLAND_DISPLAY") == null || System.console() != null) {
            return;
        }
        for (List<String> box : List.of(List.of("zenity", "--error", "--no-markup", "--title=Lode & Ember", "--text=" + text),
                List.of("kdialog", "--title", "Lode & Ember", "--error", text))) {
            try {
                new ProcessBuilder(box).inheritIO().start().waitFor(10, TimeUnit.MINUTES);
                return;
            } catch (IOException notInstalled) {
                // Try the next one.
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
