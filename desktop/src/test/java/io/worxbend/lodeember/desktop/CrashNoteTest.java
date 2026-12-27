package io.worxbend.lodeember.desktop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.worxbend.lodeember.client.app.GameApp;
import io.worxbend.lodeember.client.app.SettingsFile;
import io.worxbend.lodeember.client.app.Version;
import io.worxbend.lodeember.core.meta.Profile;
import io.worxbend.lodeember.core.meta.SaveStores;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrashNoteTest {
    @Test
    void theNoteNamesTheBuildAndNotThePerson() {
        String home = System.getProperty("user.home");
        Throwable e = new IllegalStateException("cannot read " + home + "/.local/share/lode-and-ember/save.json",
                new RuntimeException("/run/media/" + System.getProperty("user.name") + "/disk"));
        String note = CrashNote.note(e, List.of("Graphics: a card", "Contract: msn.haul, tier 2, seed 7"), "AppImage");
        assertTrue(note.startsWith("Lode & Ember " + Version.NAME + ", AppImage, " + System.getProperty("os.arch") + "\nJava "), note);
        assertTrue(note.contains("Graphics: a card\nContract: msn.haul, tier 2, seed 7\n\njava.lang.IllegalStateException"), note);
        assertTrue(note.contains("cannot read ~/.local/share/"), note);
        assertTrue(note.contains("/run/media/USER/disk"), note);
        assertFalse(note.contains(home), note);
    }

    @Test
    void onlyWholeNamesAreReplaced() {
        assertEquals("/home/USER/x /home/anna-2/y ann ~/z", CrashNote.anonymous("/home/ann/x /home/anna-2/y ann /root/ann/z", "/root/ann", "ann"));
        assertEquals("/a", CrashNote.anonymous("/a", "/", ""));
    }

    @Test
    void theVersionIsTheOneOfTheBuild() throws Exception {
        assertTrue(Files.readString(Path.of("../build.gradle.kts")).contains("version = \"" + Version.NAME + "\""), Version.NAME);
    }

    @Test
    void theKindOfPackageIsKnown(@TempDir Path dir) throws Exception {
        assertEquals("Flatpak", CrashNote.kind(Map.of("FLATPAK_ID", "x"), dir));
        assertEquals("AppImage", CrashNote.kind(Map.of("APPIMAGE", "x"), dir));
        assertEquals("built from source", CrashNote.kind(Map.of(), dir.resolve("runtime")));
        Files.writeString(dir.resolve("jvm.options"), "");
        assertEquals("tar.gz", CrashNote.kind(Map.of(), dir.resolve("runtime")));
    }

    @Test
    void aGameThatNeverOpenedStillReports() {
        GameApp game = new GameApp(new GameApp.Options(SaveStores.memory(Profile.fresh(1)), new SettingsFile(null), null, 1, false, false));
        assertEquals(List.of("Graphics: no window had opened"), game.report());
    }
}
