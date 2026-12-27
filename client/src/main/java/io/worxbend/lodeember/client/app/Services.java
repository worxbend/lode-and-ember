package io.worxbend.lodeember.client.app;

import io.worxbend.lodeember.client.audio.AudioOut;
import io.worxbend.lodeember.client.gfx.Canvas;
import io.worxbend.lodeember.client.input.Bindings;
import io.worxbend.lodeember.client.sprite.Sprites;
import io.worxbend.lodeember.core.meta.SaveStore;

/**
 * What every screen may use. Lives as long as the app.
 *
 * @param version what the title says of the build, or null to say nothing, as in captures
 */
public record Services(Canvas canvas, Sprites sprites, AudioOut audio, Settings settings, SettingsFile settingsFile, Bindings bindings,
        SaveStore saves, Navigator screens, String version) {
    public Services(Canvas canvas, Sprites sprites, AudioOut audio, Settings settings, SettingsFile settingsFile, Bindings bindings,
            SaveStore saves, Navigator screens) {
        this(canvas, sprites, audio, settings, settingsFile, bindings, saves, screens, null);
    }

    public void saveSettings() {
        settingsFile.save(settings, bindings);
    }
}
