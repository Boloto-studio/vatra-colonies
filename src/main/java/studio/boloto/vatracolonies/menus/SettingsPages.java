package studio.boloto.vatracolonies.menus;

import static studio.boloto.vatracolonies.menus.SettingsMenu.PAGE_X;
import static studio.boloto.vatracolonies.menus.SettingsMenu.text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.ChatOptionsScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.MouseSettingsScreen;
import net.minecraft.client.gui.screens.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.SoundOptionsScreen;
import net.minecraft.client.gui.screens.controls.ControlsScreen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraftforge.client.gui.ModListScreen;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.camera.CameraConfig;
import studio.boloto.vatracolonies.camera.StartView;
import studio.boloto.vatracolonies.deck.DeckConfig;
import studio.boloto.vatracolonies.fighting.FightConfig;
import studio.boloto.vatracolonies.hints.HintConfig;
import studio.boloto.vatracolonies.hints.ScreenHints;
import studio.boloto.vatracolonies.hud.HudConfig;
import studio.boloto.vatracolonies.menu.MenuConfig;
import studio.boloto.vatracolonies.menus.SettingsMenu.Line;
import studio.boloto.vatracolonies.report.ReportConfig;

/** What is on each page of the settings. The approved settings come first; below them is the way to everything else the game and the pack can change. */
final class SettingsPages {
    private static final int SLIDER_X = PAGE_X + 207, SWITCH_X = PAGE_X + 341, BUTTON_X = PAGE_X + 257;
    private static final int[] FRAMES = {30, 60, 90, 120, 160, 260};
    private static final int NO_LIMIT = 260, FARTHEST = 512, NEAREST = 32;

    /**
     * One of the quick choices; the numbers come from {@link SpeedTest}. {@code land} is how far the world is awake around a player in single-player, {@code detail} and
     * {@code threads} are for the horizon, {@code shader} is a quality level of the pack's shaders, {@link OtherMods#MELLOW} for the other ones, or null for none.
     */
    private record Choice(String name, int view, int land, int horizon, String detail, int threads, double busy, @Nullable String shader, int shadows, int frames, boolean plain, double creatures) {
        boolean chosen(Options options) {
            boolean shaders = shader != null;
            return options.renderDistance().get() == Math.min(view, farthestView(options)) && (!OtherMods.has("distanthorizons") || OtherMods.horizon() == horizon)
                    && (!OtherMods.has("oculus") || OtherMods.shaders() == shaders) && (!shaders || OtherMods.shadows() < 0 || OtherMods.shadows() == shadows);
        }

        void take(Options options) {
            options.renderDistance().set(Math.min(view, farthestView(options)));
            options.simulationDistance().set(land);
            options.framerateLimit().set(frames);
            options.graphicsMode().set(GraphicsStatus.FANCY); // fast leaves are solid, and Better Foliage's tufts on them turn into green panes
            options.particles().set(plain ? ParticleStatus.DECREASED : ParticleStatus.ALL);
            options.entityShadows().set(!plain);
            options.entityDistanceScaling().set(creatures);
            options.save();
            OtherMods.horizon(horizon);
            OtherMods.horizonDetail(detail);
            OtherMods.horizonEffects(name.equals("balanced") || name.equals("beautiful"));
            // never more than half of what the processor has
            OtherMods.horizonThreads(Math.max(1, Math.min(threads, Runtime.getRuntime().availableProcessors() / 2)), busy);
            if (OtherMods.MELLOW.equals(shader)) OtherMods.mellow(); // loads them too
            else {
                OtherMods.leaveMellow();
                if (shader != null) OtherMods.shaderProfile(shader, OtherMods.shaders()); // otherwise read when the shaders load, which the next line makes them do
                OtherMods.shaders(shader != null);
            }
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) minecraft.levelRenderer.allChanged();
        }
    }

    private static final Choice[] CHOICES = {
            new Choice("potato", 6, 6, 128, "LOW", 1, .5, null, 0, 60, true, .5),
            new Choice("light", 8, 6, 128, "LOW", 2, .75, "POTATO", 0, 60, false, .75),
            new Choice("balanced", 10, 8, 192, "MEDIUM", 4, 1, "LOW", 1, 60, false, 1),
            new Choice("beautiful", 12, 10, 384, "MEDIUM", 6, 1, "HIGH", 3, 120, false, 1),
    };

    /** Stands in Light's place on a Steam Deck, with a faster shader. */
    private static final Choice DECK = new Choice("deck", 8, 6, 192, "MEDIUM", 2, .75, OtherMods.MELLOW, 0, 60, false, .75);

    /** Takes one of the quick choices by its name. */
    static void take(String name, Options options) {
        if (DECK.name.equals(name)) DECK.take(options);
        for (Choice each : CHOICES) if (each.name.equals(name)) each.take(options);
    }

    private final SettingsMenu menu;
    private final Minecraft minecraft = Minecraft.getInstance();
    private final Options options = minecraft.options;
    private final List<Line> lines = new ArrayList<>();

    SettingsPages(SettingsMenu menu) {
        this.menu = menu;
    }

    List<Line> lines(SettingsMenu.Tab tab) {
        switch (tab) {
            case VIDEO -> graphics();
            case SOUND -> sound();
            case KEYS -> controls();
            case CAMERA -> camera();
            case SCREEN -> screen();
            case LANG -> language();
            case EYE -> accessibility();
            case DECK -> deck();
        }
        return lines;
    }

    // ---- pages

    private void graphics() {
        List<Wood> cards = new ArrayList<>();
        boolean deck = FirstGraphics.deck(com.mojang.blaze3d.platform.GlUtil.getRenderer());
        for (int k = 0; k < CHOICES.length; k++) cards.add(new Card(PAGE_X + 3 + k * 95, deck && CHOICES[k].name.equals("light") ? DECK : CHOICES[k]));
        lines.add(new Line(88, null, null, cards));

        int most = farthestView(options);
        slider("view", () -> (options.renderDistance().get() - 2) / (most - 2.0), 1 / (most - 2.0), v -> text("chunks", 2 + (int) Math.round(v * (most - 2))),
                v -> options.renderDistance().set(2 + (int) Math.round(v * (most - 2))), true);
        if (OtherMods.has("distanthorizons")) {
            int steps = (FARTHEST - NEAREST) / 32;
            slider("horizon", () -> (OtherMods.horizon() - NEAREST) / (double) (FARTHEST - NEAREST), 1.0 / steps, v -> text("chunks", NEAREST + 32 * (int) Math.round(v * steps)),
                    v -> OtherMods.horizon(NEAREST + 32 * (int) Math.round(v * steps)), true);
        }
        boolean shaders = OtherMods.has("oculus");
        if (shaders) toggle("shaders", OtherMods::shaders, on -> {
            OtherMods.shaders(on);
            menu.refresh();
        });
        choose("frames", FRAMES.length, nearest(FRAMES, options.framerateLimit().get()), k -> FRAMES[k] == NO_LIMIT ? text("frames.none") : text("frames.value", FRAMES[k]),
                k -> options.framerateLimit().set(FRAMES[k]));
        if (shaders) {
            int now = OtherMods.shadows();
            Wood shadows = choose("shadows", 5, Math.max(0, now), k -> now < 0 ? text("shadows.none") : text("shadows." + k), k -> OtherMods.shadows(k, true));
            shadows.active = now >= 0;
            open("shader_packs", () -> OtherMods.shaderPacks(menu));
        }
        if (OtherMods.has("distanthorizons")) open("horizon_more", () -> OtherMods.horizonSettings(menu));
        open("graphics_more", () -> OtherMods.video(menu));
    }

    private void sound() {
        volume("sound.all", SoundSource.MASTER);
        volume("sound.music", SoundSource.MUSIC);
        volume("sound.nature", SoundSource.AMBIENT, SoundSource.WEATHER);
        volume("sound.creatures", SoundSource.NEUTRAL, SoundSource.HOSTILE);
        volume("sound.voices", SoundSource.VOICE);
        if (OtherMods.has("voicechat")) toggle("voice_chat", OtherMods::voiceOn, OtherMods::voice);
        toggle("subtitles", options.showSubtitles());
        if (OtherMods.has("voicechat")) open("voice_more", () -> OtherMods.voiceSettings(menu));
        screen("sound_more", () -> new SoundOptionsScreen(menu, options));
    }

    private void controls() {
        button("keys", text("keys.button"), () -> minecraft.setScreen(new KeyBindsScreen(menu, options)));
        percent("mouse_speed", options.sensitivity(), 200);
        toggle("auto_battle", FightConfig.autoBattleMode());
        hold("sprint", options.toggleSprint());
        toggle("mouse_upside_down", options.invertYMouse());
        if (studio.boloto.vatracolonies.deck.DeckHere.YES) button("deck_page", text("controller.button"), () -> minecraft.setScreen(new SettingsMenu(menu.before).at(SettingsMenu.Tab.DECK)));
        else button("controller", text("controller.button"), () -> {}).active = false; // no mod for it in the pack yet
        hold("sneak", options.toggleCrouch());
        screen("mouse_more", () -> new MouseSettingsScreen(menu, options));
        screen("controls_more", () -> new ControlsScreen(menu, options));
    }

    /** The Steam Deck's own page. */
    private void deck() {
        toggle("deck.on", DeckConfig.on);
        button("deck.buttons", text("deck.buttons.button"), () -> minecraft.setScreen(new DeckButtons(menu)));
        range("deck.look", DeckConfig.look, 20, 300, 5, v -> Component.literal(v + "%"));
        range("deck.up", DeckConfig.up, 20, 150, 5, v -> Component.literal(v + "%"));
        range("deck.aim", DeckConfig.aim, 10, 100, 5, v -> Component.literal(v + "%"));
        toggle("deck.down", DeckConfig.lookDown);
        DeckConfig.Gyro[] all = DeckConfig.Gyro.values();
        choose("deck.gyro", all.length, DeckConfig.gyro.get().ordinal(), k -> text("deck.gyro." + k), k -> {
            DeckConfig.gyro.set(all[k]);
            DeckConfig.gyro.save();
        });
        range("deck.gyro_speed", DeckConfig.gyroSpeed, 50, 600, 25, v -> Component.literal(v + "%"));
        toggle("deck.gyro_side", DeckConfig.gyroSide);
        toggle("deck.gyro_up", DeckConfig.gyroUp);
        toggle("deck.pad", DeckConfig.padLook);
        range("deck.pad_speed", DeckConfig.padSpeed, 20, 300, 10, v -> Component.literal(v + "%"));
        range("deck.left_rest", DeckConfig.leftRest, 0, 50, 1, v -> Component.literal(v + "%"));
        range("deck.right_rest", DeckConfig.rightRest, 0, 50, 1, v -> Component.literal(v + "%"));
        toggle("deck.hints", DeckConfig.hints);
    }

    private void camera() {
        choose("start_view", 2, CameraConfig.startBehind.get() ? 1 : 0, k -> text("start_view." + k), k -> StartView.set(k == 1));
        slider("fov", () -> (options.fov().get() - 30) / 80.0, 1 / 80.0, v -> Component.literal(Integer.toString(30 + (int) Math.round(v * 80))),
                v -> options.fov().set(30 + (int) Math.round(v * 80)), false);
        toggle("smooth_view", CameraConfig.smooth);
        toggle("free_camera", CameraConfig.free);
        percent("shake", options.damageTiltStrength(), 100);
        toggle("bobbing", options.bobView());
        percent("fov_effects", options.fovEffectScale(), 100);
        toggle("skip_front", CameraConfig.skipFront);
        range("turn_speed", CameraConfig.turnSpeed, 10, 100, 5, v -> Component.literal(v + "%"));
        range("face_time", CameraConfig.faceTicks, 5, 200, 5, v -> text("seconds", String.format(java.util.Locale.ROOT, "%.1f", v / 20f)));
        range("follow", CameraConfig.followYaw, 0, 90, 5, v -> text("degrees", v));
    }

    private void screen() {
        int sizes = minecraft.getWindow().calculateScale(AutoSize.LARGEST, minecraft.isEnforceUnicode()) + 1;
        choose("size", sizes, Math.min(options.guiScale().get(), sizes - 1), k -> k == 0 ? text("size.auto") : Component.literal(Integer.toString(k)), k -> {
            set(MenusConfig.biggerText, false);
            size(k);
        });
        if (OtherMods.has("xaerominimap")) {
            choose("minimap", 3, OtherMods.minimap(), k -> text("minimap." + k), OtherMods::minimap);
            open("minimap_more", () -> OtherMods.settings("xaerominimap", menu));
        }
        toggle("hints", HintConfig.SHOW);
        if (OtherMods.has("jei")) choose("items", 2, OtherMods.itemList() ? 0 : 1, k -> text("items." + k), k -> {
            OtherMods.itemList(k == 0);
            set(MenusConfig.itemWall, k == 0);
        });
        TextButton[] again = new TextButton[1];
        again[0] = button("hints_again", text("hints_again.button"), () -> {
            ScreenHints.forgetSeen();
            again[0].setMessage(text("hints_again.done"));
            again[0].active = false;
        });
        button("mods", text("mods.button"), () -> minecraft.setScreen(new ModListScreen(menu)));

        toggle("hud", HudConfig.newHud());
        range("effects_top", HudConfig.effectsStart(), 0, 300, 5, v -> Component.literal(Integer.toString(v)));
        toggle("living_menu", MenuConfig.enabled);
        toggle("walk_off", MenuConfig.walkOff);
        toggle("reports", ReportConfig::sends, ReportConfig::send);
        if (minecraft.level != null && minecraft.hasSingleplayerServer()) difficulty();
        screen("chat", () -> new ChatOptionsScreen(menu, options));
        screen("clothes", () -> new SkinCustomizationScreen(menu, options));
        screen("packs", () -> new PackSelectionScreen(minecraft.getResourcePackRepository(), chosen -> {
            options.updateResourcePacks(chosen);
            minecraft.setScreen(menu);
        }, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
        screen("online", () -> OnlineOptionsScreen.createOnlineOptionsScreen(minecraft, menu, options));
        screen("telemetry", () -> new TelemetryInfoScreen(menu, options));
        screen("credits", () -> new CreditsAndAttributionScreen(menu));
        open("all", () -> {
            ScreenSwap.openUsual(new OptionsScreen(menu, options));
            return true;
        });
    }

    private void difficulty() {
        Difficulty[] all = Difficulty.values();
        Wood button = choose("difficulty", all.length, minecraft.level.getDifficulty().ordinal(), k -> all[k].getDisplayName(),
                k -> minecraft.getConnection().send(new ServerboundChangeDifficultyPacket(all[k])));
        button.active = !minecraft.level.getLevelData().isDifficultyLocked() && !minecraft.level.getLevelData().isHardcore();
    }

    private void language() {
        List<Wood> buttons = new ArrayList<>();
        String[] codes = {"en_us", "uk_ua"}, names = {"English", "\u0423\u043a\u0440\u0430\u0457\u043d\u0441\u044c\u043a\u0430"};
        for (int k = 0; k < codes.length; k++) {
            String code = codes[k];
            buttons.add(new TextButton(PAGE_X + 92, 40 + k * 32, 200, Component.literal(names[k]), () -> speak(code)).red(code.equals(minecraft.getLanguageManager().getSelected())));
        }
        buttons.add(new TextButton(PAGE_X + 92, 40 + 2 * 32, 200, text("lang.more"), () -> minecraft.setScreen(new LanguageSelectScreen(menu, options, minecraft.getLanguageManager()))));
        lines.add(new Line(208, null, null, buttons));
    }

    private void speak(String code) {
        if (code.equals(minecraft.getLanguageManager().getSelected())) return;
        minecraft.getLanguageManager().setSelected(code);
        options.languageCode = code;
        options.save();
        minecraft.reloadResourcePacks();
        menu.refresh();
    }

    private void accessibility() {
        int most = minecraft.getWindow().calculateScale(AutoSize.LARGEST, minecraft.isEnforceUnicode()), now = AutoSize.used(options.guiScale().get());
        toggle("bigger_text", MenusConfig.biggerText::get, on -> {
            set(MenusConfig.biggerText, on);
            int next = Math.max(1, Math.min(most, now + (on ? 1 : -1)));
            size(!on && next == AutoSize.used(0) ? 0 : next);
        }).active = MenusConfig.biggerText.get() || now < most;
        toggle("dark_text", () -> options.textBackgroundOpacity().get() > 0, on -> options.textBackgroundOpacity().set(on ? .5 : 0));
        toggle("flashes", () -> !options.hideLightningFlash().get(), on -> options.hideLightningFlash().set(!on));
        toggle("less_motion", HudConfig.lessMotion()::get, on -> {
            set(HudConfig.lessMotion(), on);
            options.damageTiltStrength().set(on ? 0. : 1.);
        });
        toggle("read_aloud", () -> options.narrator().get() != NarratorStatus.OFF, on -> options.narrator().set(on ? NarratorStatus.ALL : NarratorStatus.OFF))
                .active = minecraft.getNarrator().isActive();
        percent("distortion", options.screenEffectScale(), 100);
        percent("darkness", options.darknessEffectScale(), 100);
        screen("access_more", () -> new AccessibilityOptionsScreen(menu, options));
    }

    // ---- kinds of rows

    private <T extends Wood> T row(String name, int y, T control) {
        control.setY(y);
        lines.add(new Line(25, text(name), text(name + ".tip"), List.of(control)));
        return control;
    }

    private void slider(String name, DoubleSupplier now, double step, DoubleFunction<Component> label, DoubleConsumer change, boolean late) {
        row(name, 3, new Slider(SLIDER_X, 0, now, step, label, change, late));
    }

    private void percent(String name, OptionInstance<Double> option, int full) {
        slider(name, option::get, .01, v -> Component.literal(Math.round(v * full) + "%"), option::set, false);
    }

    private void range(String name, ForgeConfigSpec.IntValue setting, int from, int to, int step, IntFunction<Component> label) {
        int steps = (to - from) / step;
        slider(name, () -> (setting.get() - from) / (double) (to - from), 1.0 / steps, v -> label.apply(from + step * (int) Math.round(v * steps)), v -> {
            setting.set(from + step * (int) Math.round(v * steps));
            setting.save();
        }, true);
    }

    private void volume(String name, SoundSource first, SoundSource... others) {
        slider(name, () -> options.getSoundSourceVolume(first), .01, v -> v <= 0 ? text("sound.off") : Component.literal(Math.round(v * 100) + "%"), v -> {
            options.getSoundSourceOptionInstance(first).set(v);
            for (SoundSource other : others) options.getSoundSourceOptionInstance(other).set(v);
        }, false);
    }

    private Switch toggle(String name, BooleanSupplier now, Consumer<Boolean> change) {
        return row(name, 4, new Switch(SWITCH_X, 0, now, change));
    }

    private void toggle(String name, OptionInstance<Boolean> option) {
        toggle(name, option::get, option::set);
    }

    private void toggle(String name, ForgeConfigSpec.BooleanValue setting) {
        toggle(name, setting::get, on -> set(setting, on));
    }

    private void hold(String name, OptionInstance<Boolean> option) {
        choose(name, 2, option.get() ? 1 : 0, k -> text("hold." + k), k -> option.set(k == 1));
    }

    private TextButton button(String name, Component label, Runnable action) {
        return row(name, 3, new TextButton(BUTTON_X, 0, 120, label, action));
    }

    /** Opens a screen of another mod. If that doesn't work, the button says so. */
    private void open(String name, BooleanSupplier opens) {
        TextButton[] button = new TextButton[1];
        button[0] = button(name, text("open"), () -> {
            if (opens.getAsBoolean()) return;
            button[0].setMessage(text("failed"));
            button[0].active = false;
        });
    }

    /** Opens a screen of the game. */
    private void screen(String name, java.util.function.Supplier<Screen> screen) {
        button(name, text("open"), () -> minecraft.setScreen(screen.get()));
    }

    /** A button that goes through a few choices, backwards with Shift. */
    private TextButton choose(String name, int count, int now, IntFunction<Component> label, IntConsumer change) {
        int[] at = {now};
        TextButton[] button = new TextButton[1];
        return button[0] = button(name, label.apply(now), () -> {
            at[0] = Math.floorMod(at[0] + (Screen.hasShiftDown() ? -1 : 1), count);
            button[0].setMessage(label.apply(at[0]));
            change.accept(at[0]);
        });
    }

    // ---- small things

    private static void set(ForgeConfigSpec.BooleanValue setting, boolean on) {
        setting.set(on);
        setting.save();
    }

    private void size(int size) {
        options.guiScale().set(size);
        minecraft.resizeDisplay();
    }

    private static int farthestView(Options options) {
        return options.renderDistance().values() instanceof OptionInstance.IntRange range ? range.maxInclusive() : 32;
    }

    private static int nearest(int[] all, int value) {
        int best = 0;
        for (int k = 1; k < all.length; k++) if (Math.abs(all[k] - value) < Math.abs(all[best] - value)) best = k;
        return best;
    }

    /** A quick choice: a picture of what it looks like, with its name. */
    private final class Card extends Wood {
        private static final int WIDTH = 88;
        private final Choice choice;
        private final boolean chosen;

        Card(int x, Choice choice) {
            super(x, 18, WIDTH, 62, text("choice." + choice.name), () -> {
                choice.take(options);
                menu.refresh();
            });
            this.choice = choice;
            chosen = choice.chosen(options);
            tip(text("choice." + choice.name + ".tip"));
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (choice == CHOICES[0]) Art.text(g, text("choice").getString(), 1, -15, Art.INK, 0);
            if (chosen) g.fill(-3, -3, WIDTH + 3, 65, 0xFFE0AC48);
            g.fill(-1, -1, WIDTH + 1, 63, Art.DARK);
            g.fill(0, 0, WIDTH, 62, chosen ? Art.PALE_GOLD : lit() ? Art.GOLD : 0xFF845937);
            g.fill(2, 2, WIDTH - 2, 60, chosen ? 0xFF93171D : lit() ? 0xFF683F23 : 0xFF45230F);
            Art.see();
            g.blit(Art.of("choice_" + (choice == DECK ? "light" : choice.name)), 3, 3, WIDTH - 6, 38, 45, 0, (WIDTH - 6) * 3, 114, 342, 114); // the middle of the picture
            Art.centered(g, getMessage().getString(), WIDTH / 2f, 47, 0xFFFFFFFF, 0);
        }
    }
}
