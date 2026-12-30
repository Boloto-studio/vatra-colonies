package studio.boloto.vatracolonies.menus;

import net.minecraftforge.common.ForgeConfigSpec;

/** The [menus] part of config/vatracolonies-client.toml: every replaced screen can be given back to the game (and to FancyMenu). */
public final class MenusConfig {
    static ForgeConfigSpec.BooleanValue pause, settings, main, biggerText, guide, guideBeside, itemWall, worlds, journal, tabs, factions, skills, build, styles, city, cityItems, board;

    private MenusConfig() {}

    public static boolean guideOn() {
        return studio.boloto.vatracolonies.hints.HintConfig.SPEC.isLoaded() && guide.get() && !ScreenSwap.isBroken(ScreenSwap.Kind.GUIDE);
    }

    public static boolean guideBeside() {
        return guideBeside.get();
    }

    public static void guideBeside(boolean open) {
        guideBeside.set(open);
        guideBeside.save();
    }

    public static boolean itemWall() {
        return itemWall.get();
    }

    public static boolean cityBook() {
        return studio.boloto.vatracolonies.hints.HintConfig.SPEC.isLoaded() && city.get();
    }

    public static boolean cityItems() {
        return studio.boloto.vatracolonies.hints.HintConfig.SPEC.isLoaded() && cityItems.get();
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("menus");
        pause = builder.comment("Vatra's own pause menu, with the character, the paths and buttons for the pack's screens. Off: the usual one.").define("newPauseMenu", true);
        settings = builder.comment("Vatra's own settings screen, with everything in plain words. Off: the usual one.").define("newSettings", true);
        main = builder.comment("Vatra's own main menu, with the boards on ropes. Off: the usual one with its FancyMenu layout.").define("newMainMenu", true);
        biggerText = builder.comment("Set by \"Bigger text\" in the settings: menus are one size bigger than the player chose.").define("biggerText", false);
        guide = builder.comment("Vatra's own crafting guide: a book in the pause menu and beside the crafting grid. Needs JEI. Off: Minecraft's recipe book.").define("newCraftingGuide", true);
        guideBeside = builder.comment("Whether the guide is open beside the crafting grid. The book button there changes it.").define("guideBesideGrid", true);
        itemWall = builder.comment("JEI's list of every item at the side of the screen.").define("itemWall", false);
        worlds = builder.comment("Vatra's own list of worlds and its New game page. Off: the usual ones.").define("newWorlds", true);
        journal = builder.comment("One journal for the story's quests and the first steps. Off: the quest mods' own windows. Whoever edits quests gets those anyway.").define("newJournal", true);
        tabs = builder.comment("Leather tabs above the inventory, in place of Custom NPCs' grey ones.").define("newTabs", true);
        factions = builder.comment("Vatra's own book of factions and alliances. Off: the windows of Custom NPCs and Recruits.").define("newFactions", true);
        skills = builder.comment("Vatra's own skill trees screen. Off: the one of Pufferfish's Skills.").define("newSkills", true);
        build = builder.comment("Vatra's own building window, with styles, variants and woods. Off: Structurize's.").define("newBuildingWindow", true);
        styles = builder.comment("Vatra's own page to choose a city's style on. Off: Structurize's list.").define("newStylePicker", true);
        city = builder.comment("The city's buildings and town hall as a book with a list of contents. Off: MineColonies' own windows with tabs at the side.").define("newCityBook", true);
        board = builder.comment("The notice boards in villages as a wooden board with pinned notes. Off: Bountiful's own window.").define("newNoticeBoard", true);
        cityItems = builder.comment("Racks, building chests, graves, citizens' bags and recipe teaching as drawn furniture. Off: MineColonies' grey ones.").define("newCityStorage", true);
        builder.pop();
    }
}
