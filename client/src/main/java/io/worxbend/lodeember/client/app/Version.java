package io.worxbend.lodeember.client.app;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Which build this is. */
public final class Version {
    /** For example {@code 0.2.0}, or {@code dev} when Gradle did not build it. */
    public static final String NAME = read();

    private Version() {}

    private static String read() {
        try (InputStream in = Version.class.getResourceAsStream("/io/worxbend/lodeember/client/version.txt")) {
            String text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
            return text.isEmpty() || text.startsWith("$") ? "dev" : text;
        } catch (IOException e) {
            return "dev";
        }
    }

    /** As the title shows it: {@code v0.2.0} or {@code dev}. */
    static String label() {
        return Character.isDigit(NAME.charAt(0)) ? "v" + NAME : NAME;
    }
}
