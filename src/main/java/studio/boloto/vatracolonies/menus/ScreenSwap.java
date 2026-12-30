package studio.boloto.vatracolonies.menus;

import com.mojang.logging.LogUtils;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.hints.HintConfig;

/**
 * Opens our own menus where the game would open its own. If one of them fails, that is logged once and the usual screen stays until the game is
 * started again. FancyMenu knows screens by their class, so its layouts only show up on the usual ones.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class ScreenSwap {
    private static final Logger LOG = LogUtils.getLogger();

    public enum Kind {
        PAUSE {
            @Override
            boolean replaces(Screen screen) {
                // F3 + Esc opens the same class without any buttons, to look at the world
                return screen.getClass() == PauseScreen.class && screen.getTitle().getContents() instanceof TranslatableContents text && text.getKey().equals("menu.game");
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.pause;
            }

            @Override
            Screen ours(Screen usual) {
                return new PauseMenu();
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return new PauseScreen(true);
            }
        },
        SETTINGS {
            @Override
            boolean replaces(Screen screen) {
                return screen.getClass() == OptionsScreen.class;
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.settings;
            }

            @Override
            Screen ours(Screen usual) {
                return new SettingsMenu(Minecraft.getInstance().screen);
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return new OptionsScreen(before, Minecraft.getInstance().options);
            }
        },
        MAIN {
            @Override
            boolean replaces(Screen screen) {
                return screen.getClass() == TitleScreen.class && !Minecraft.getInstance().isDemo();
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.main;
            }

            @Override
            Screen ours(Screen usual) {
                return new MainMenu();
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return new TitleScreen();
            }
        },
        WORLDS {
            @Override
            boolean replaces(Screen screen) {
                return screen.getClass() == SelectWorldScreen.class || screen instanceof WorldsMenu.Usual;
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.worlds;
            }

            @Override
            Screen ours(Screen usual) {
                return new WorldsMenu(usual instanceof WorldsMenu.Usual known ? known.before : Minecraft.getInstance().screen instanceof TitleScreen title ? title : null);
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return new SelectWorldScreen(before == null ? new TitleScreen() : before);
            }
        },
        /** If it breaks it just closes: the quest mods' windows open the next time. */
        JOURNAL {
            @Override
            boolean replaces(Screen screen) {
                return Journal.replaces(screen);
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.journal;
            }

            @Override
            Screen ours(Screen usual) {
                return new Journal(Minecraft.getInstance().screen, Journal.isStory(usual));
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** The windows of two mods in one book; if it breaks it just closes, like the journal. */
        FACTIONS {
            @Override
            boolean replaces(Screen screen) {
                return AllianceBook.replaces(screen);
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.factions;
            }

            @Override
            Screen ours(Screen usual) {
                return AllianceBook.inPlaceOf(usual, Minecraft.getInstance().screen);
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** Only ever opened by ourselves. */
        PARTY {
            @Override
            boolean replaces(Screen screen) {
                return false;
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.factions;
            }

            @Override
            Screen ours(Screen usual) {
                return usual;
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** Opened from the pause menu. If it breaks, the button opens Minecraft's own list. */
        /** The notice boards of the mod Bountiful. */
        BOARD {
            @Override
            boolean replaces(Screen screen) {
                return screen.getClass().getName().equals("io.ejekta.bountiful.client.BoardScreen");
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.board;
            }

            @Override
            Screen ours(Screen usual) {
                return NoticeBoard.of(usual);
            }

            @Override
            Screen usual(@Nullable Screen before) {
                Minecraft.getInstance().player.closeContainer();
                return null;
            }
        },
        /** In place of the animal mod's book. If it breaks, that one opens again. */
        STATS {
            @Override
            boolean replaces(Screen screen) {
                return false;
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.pause;
            }

            @Override
            Screen ours(Screen usual) {
                return usual;
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** In place of the animal mod's book. If it breaks, that one opens again. */
        ENCYCLOPEDIA {
            @Override
            boolean replaces(Screen screen) {
                return screen.getClass().getName().equals("com.github.alexthe666.alexsmobs.client.gui.GUIAnimalDictionary");
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.pause;
            }

            @Override
            Screen ours(Screen usual) {
                return new Encyclopedia(Minecraft.getInstance().screen);
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        SKILLS {
            @Override
            boolean replaces(Screen screen) {
                return screen.getClass().getName().equals("net.puffish.skillsmod.client.gui.SkillsScreen");
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.skills;
            }

            @Override
            Screen ours(Screen usual) {
                return SkillBook.inPlaceOf(usual, Minecraft.getInstance().screen);
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** If it breaks, the city mod's own window opens in its place. */
        BUILD {
            @Override
            boolean replaces(Screen screen) {
                return OtherMods.has("structurize") && BuildMenu.replaces(screen);
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.build;
            }

            @Override
            Screen ours(Screen usual) {
                return new BuildMenu((com.ldtteam.structurize.client.gui.WindowExtendedBuildTool) ((com.ldtteam.blockui.BOScreen) usual).getWindow());
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** If it breaks, the usual list of styles opens the next time. */
        STYLES {
            @Override
            boolean replaces(Screen screen) {
                return OtherMods.has("structurize") && StyleMenu.replaces(screen);
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.styles;
            }

            @Override
            Screen ours(Screen usual) {
                return new StyleMenu((com.ldtteam.structurize.client.gui.WindowSwitchPack) ((com.ldtteam.blockui.BOScreen) usual).getWindow());
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        },
        /** The crafting guide replaces no screen; without it the pages beside the crafting grid are Minecraft's own again. */
        GUIDE {
            @Override
            boolean replaces(Screen screen) {
                return false;
            }

            @Override
            ForgeConfigSpec.BooleanValue setting() {
                return MenusConfig.guide;
            }

            @Override
            Screen ours(Screen usual) {
                return usual;
            }

            @Override
            Screen usual(@Nullable Screen before) {
                return before;
            }
        };

        private boolean broken;

        abstract boolean replaces(Screen screen);

        abstract ForgeConfigSpec.BooleanValue setting();

        abstract Screen ours(Screen usual);

        /** @param before what our screen would go back to */
        abstract Screen usual(@Nullable Screen before);
    }

    /** The one screen that may open as it is. */
    @Nullable
    private static Screen allowed;

    private ScreenSwap() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void opening(ScreenEvent.Opening event) {
        Screen wanted = event.getNewScreen();
        if (wanted == null || wanted == allowed || !HintConfig.SPEC.isLoaded()) return;
        for (Kind kind : Kind.values()) {
            if (kind.broken || !kind.replaces(wanted) || !kind.setting().get()) continue;
            try {
                event.setNewScreen(kind.ours(wanted));
            } catch (Exception | LinkageError | AssertionError e) {
                broken(kind, e);
            }
            return;
        }
    }

    /** Opens a screen of the game that would otherwise be replaced. */
    static void openUsual(Screen screen) {
        allowed = screen;
        Minecraft.getInstance().setScreen(screen);
    }

    /** Whether a menu had to give up; the usual one opens then. */
    public static boolean isBroken(Kind kind) {
        return kind.broken;
    }

    public static void broken(Kind kind, Throwable e) {
        if (kind.broken) return;
        kind.broken = true;
        LOG.error("Vatra's own {} menu failed, so the usual one is used until the game restarts", kind.name().toLowerCase(java.util.Locale.ROOT), e);
        if (kind == Kind.GUIDE) OtherMods.itemList(true); // then there must be another way to look recipes up
    }

    /** Our menu failed while it was open: puts the usual one in its place, after this frame. */
    static void giveUp(Kind kind, @Nullable Screen before, Throwable e) {
        broken(kind, e);
        Minecraft.getInstance().tell(() -> openUsual(kind.usual(before)));
    }

    /** No health bars and hotbar behind our menus. */
    @SubscribeEvent
    public static void hud(RenderGuiEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof MenuScreen) event.setCanceled(true);
    }
}
