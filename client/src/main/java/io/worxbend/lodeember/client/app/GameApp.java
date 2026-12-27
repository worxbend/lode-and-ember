package io.worxbend.lodeember.client.app;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Cursor;
import com.badlogic.gdx.graphics.GL20;
import io.worxbend.lodeember.client.audio.AudioEngine;
import io.worxbend.lodeember.client.audio.AudioOut;
import io.worxbend.lodeember.client.gfx.Canvas;
import io.worxbend.lodeember.client.input.Bindings;
import io.worxbend.lodeember.client.input.InputState;
import io.worxbend.lodeember.client.render.RenderScenarios;
import io.worxbend.lodeember.client.screen.PlayScreen;
import io.worxbend.lodeember.client.screen.TitleScreen;
import io.worxbend.lodeember.client.screen.UiScenarios;
import io.worxbend.lodeember.client.sprite.Sprites;
import io.worxbend.lodeember.core.api.RunSpec;
import io.worxbend.lodeember.core.api.RunView;
import io.worxbend.lodeember.core.meta.SaveStore;
import io.worxbend.lodeember.core.scenario.Scenario;
import io.worxbend.lodeember.core.scenario.Scenarios;
import io.worxbend.lodeember.core.util.Registry;
import java.util.ArrayList;
import java.util.List;

/** The application: one loop, one stack of screens. */
public final class GameApp extends ApplicationAdapter {
    /**
     * @param settings where preferences are kept
     * @param scenario opens this instead of the title; may be null
     * @param stepped one tick per frame whatever the clock says, for captures; also leaves window and sound alone
     * @param interactive the person or tool at the controls plays a scenario instead of its script
     */
    public record Options(SaveStore saves, SettingsFile settings, Scenario scenario, long seed, boolean stepped,
            boolean interactive) {}

    private final Options options;
    private final FixedStep clock = new FixedStep();
    private final Settings settings = new Settings();
    private final Bindings bindings = new Bindings();
    private final InputState input = new InputState(bindings);
    private Services services;
    /** Kept from the start: the driver may be past answering when somebody asks. */
    private String graphics;
    private boolean fullscreen;
    private boolean vsync = true;
    /** The system's pointer is to be seen. */
    private boolean pointer = true;
    private int windowWidth = Canvas.W * 2;
    private int windowHeight = Canvas.H * 2;

    public GameApp(Options options) {
        this.options = options;
    }

    /** Core scenarios plus those that need the client. */
    public static Registry<Scenario> scenarios() {
        Registry<Scenario> all = Scenarios.all();
        RenderScenarios.register(all);
        UiScenarios.register(all);
        return all;
    }

    @Override
    public void create() {
        options.settings().load(settings, bindings);
        input.obey(settings);
        AudioOut audio = options.stepped() ? AudioOut.silent() : new AudioEngine(Gdx.audio, settings);
        services = new Services(new Canvas(), new Sprites(), audio, settings, options.settings(), bindings, options.saves(),
                new Navigator(), options.stepped() ? null : Version.label());
        graphics = Gdx.gl.glGetString(GL20.GL_RENDERER) + ", OpenGL " + Gdx.gl.glGetString(GL20.GL_VERSION);
        services.canvas().style(settings.largeText, settings.panelOpacity);
        Gdx.input.setInputProcessor(input);
        Gdx.input.setCatchKey(Keys.TAB, true);
        Scenario s = options.scenario();
        if (s == null) {
            services.screens().show(TitleScreen.first(services));
        } else if (s.screen() == null) {
            services.screens().show(new PlayScreen(services, s.start(options.seed()), options.interactive() ? null : s.script()));
        } else {
            services.screens().show(UiScenarios.open(s.screen(), services, s, options.seed()));
        }
    }

    @Override
    public void render() {
        if (!options.stepped()) {
            followVideoSettings();
            followPointer();
        }
        poll();
        settings.live(!options.stepped() && options.scenario() == null);
        advance(options.stepped() ? 1 : clock.advance(Gdx.graphics.getDeltaTime()));
        draw();
    }

    /** Reads the pointer. Part of {@link #render}, as are the next two; the control mode calls them one by one. */
    public void poll() {
        services.canvas().style(settings.largeText, settings.panelOpacity);
        input.poll(services.canvas());
    }

    /** Runs this many ticks now, whatever the clock says. */
    public void advance(int ticks) {
        for (int i = 0; i < ticks; i++) {
            if (input.pressedKey(Keys.F11)) {
                settings.fullscreen = !settings.fullscreen;
                services.saveSettings();
            }
            services.screens().tick(input);
            services.audio().tick();
            input.endTick();
        }
    }

    /** Draws the current state without advancing it. */
    public void draw() {
        services.canvas().style(settings.largeText, settings.panelOpacity);
        services.screens().draw(services.canvas());
    }

    private void followPointer() {
        if (services.screens().top().ownPointer() == pointer) {
            pointer = !pointer;
            Gdx.graphics.setSystemCursor(pointer ? Cursor.SystemCursor.Arrow : Cursor.SystemCursor.None);
        }
    }

    private void followVideoSettings() {
        if (settings.vsync != vsync) {
            vsync = settings.vsync;
            Gdx.graphics.setVSync(vsync);
        }
        if (settings.fullscreen == fullscreen) {
            return;
        }
        fullscreen = settings.fullscreen;
        if (fullscreen) {
            windowWidth = Gdx.graphics.getWidth();
            windowHeight = Gdx.graphics.getHeight();
            Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        } else {
            Gdx.graphics.setWindowedMode(windowWidth, windowHeight);
        }
    }

    /** Puts the pointer on a point of the world until the next {@link #poll}. For tools, on a screen that plays a run. */
    public void aim(float worldX, float worldY) {
        Screen top = services.screens().top();
        float zoom = services.canvas().zoom();
        input.point((worldX - top.worldLeft()) * zoom, (worldY - top.worldTop()) * zoom);
    }

    /** The open screens, for tools that look at the game from outside. */
    public Navigator screens() {
        return services.screens();
    }

    /** For a crash note: the graphics card, the open screens and the contract, as far as the game got. */
    public List<String> report() {
        List<String> lines = new ArrayList<>();
        lines.add("Graphics: " + (graphics == null ? "no window had opened" : graphics));
        if (services != null) {
            List<Screen> open = services.screens().open();
            lines.add("Screen: " + String.join(" > ", open.stream().map(s -> s.getClass().getSimpleName()).toList()));
            for (Screen s : open) {
                RunView run = s.run();
                if (run != null) {
                    lines.add(about(run.spec()) + ", " + run.phase() + " at tick " + run.tick());
                }
            }
        }
        return lines;
    }

    static String about(RunSpec s) {
        return "Contract: " + s.contractId() + ", tier " + s.tier() + ", hazard " + s.hazard() + ", " + s.resourceId() + " " + s.target()
                + (s.condition() == null ? "" : ", " + s.condition()) + (s.firstRun() ? ", first expedition" : "") + ", seed " + s.seed();
    }

    /** For captures: presses a key as if by hand. */
    public InputState input() {
        return input;
    }

    @Override
    public void pause() {
        input.releaseAll();
        services.screens().top().away();
    }

    @Override
    public void dispose() {
        services.screens().closeAll();
        services.audio().dispose();
        services.sprites().dispose();
        services.canvas().dispose();
    }
}
