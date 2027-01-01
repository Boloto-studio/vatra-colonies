package studio.boloto.vatracolonies.menus;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.workerbuildings.ITownHallView;
import com.mojang.logging.LogUtils;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.puffish.skillsmod.client.SkillsClientMod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Opens other mods' screens. Every mod is optional: its button is grey without it. Screens that are public are opened directly; the others
 * by counting one press of the mod's own key, which works no matter what key it is on, or if it has none.
 */
public final class OtherMods {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> COMPLAINED = new HashSet<>();

    private interface Task {
        void run() throws Throwable;
    }

    private OtherMods() {}

    public static boolean has(String mod) {
        return ModList.get().isLoaded(mod);
    }

    /** @return whether it worked; if not, that is logged once for each thing */
    private static boolean attempt(String what, Task task) {
        try {
            task.run();
            return true;
        } catch (Throwable e) {
            if (e instanceof VirtualMachineError error) throw error;
            if (COMPLAINED.add(what)) LOG.error("Could not use {}", what, e instanceof InvocationTargetException called ? called.getCause() : e);
            return false;
        }
    }

    // ---- keys

    @Nullable
    static KeyMapping key(String id) {
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) if (key.getName().equals(id)) return key;
        return null;
    }

    /** A name with its key behind it, if it has one. */
    static Component withKey(Component name, String id) {
        KeyMapping key = key(id);
        if (key == null || key.isUnbound()) return name;
        return name.copy().append(Component.literal(" (").append(key.getTranslatedKeyMessage()).append(")").withStyle(s -> s.withColor(Art.SAND & 0xFFFFFF)));
    }

    /** Closes the menu and lets the mod think its key was pressed once. The mods look at that on the next tick. */
    static boolean press(String id) {
        return attempt(id, () -> {
            KeyMapping key = key(id);
            if (key == null) throw new IllegalStateException("There is no key called " + id);
            Minecraft.getInstance().setScreen(null);
            Integer count = ObfuscationReflectionHelper.getPrivateValue(KeyMapping.class, key, "f_90818_"); // clickCount
            ObfuscationReflectionHelper.setPrivateValue(KeyMapping.class, key, count == null ? 1 : count + 1, "f_90818_");
        });
    }

    // ---- quests

    private static final String QUESTS = "dev.ftb.mods.ftbquests.client.ClientQuestFile";

    static boolean quests() {
        return attempt("the quest book", () -> Class.forName(QUESTS).getMethod("openGui").invoke(null));
    }

    /** How many quests have a reward waiting. */
    static int questRewards(Player player) {
        int[] count = {0};
        if (has("ftbquests")) attempt("the number of finished quests", () -> {
            Class<?> type = Class.forName(QUESTS);
            if (!(boolean) type.getMethod("exists").invoke(null)) return;
            Object file = type.getField("INSTANCE").get(null), team = type.getField("selfTeamData").get(file);
            if (team == null) return;
            var waiting = team.getClass().getMethod("hasUnclaimedRewards", UUID.class, Class.forName("dev.ftb.mods.ftbquests.quest.QuestObject"));
            Consumer<Object> look = quest -> {
                try {
                    if ((boolean) waiting.invoke(team, player.getUUID(), quest)) count[0]++;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            };
            type.getMethod("forAllQuests", Consumer.class).invoke(file, look);
        });
        return count[0];
    }

    // ---- the rest

    /** @return false if the player has no city, or it has no town hall yet */
    static boolean city(Player player) {
        boolean[] opened = {false};
        attempt("the city", () -> {
            ITownHallView hall = City.hall(player);
            if (hall == null) return;
            hall.openGui(false);
            opened[0] = true;
        });
        return opened[0];
    }

    private static final class City { // only loaded when MineColonies is there
        @Nullable
        static ITownHallView hall(Player player) {
            IColony colony = IColonyManager.getInstance().getIColonyByOwner(player.level(), player);
            if (colony == null) { // a member of someone else's city
                IColonyView near = IColonyManager.getInstance().getClosestColonyView(player.level(), player.blockPosition());
                if (near != null && near.getPermissions().isColonyMember(player)) colony = near;
            }
            return colony instanceof IColonyView view && view.hasTownHall() ? view.getTownHall() : null;
        }
    }

    static boolean factions(Player player) {
        return attempt("the factions", () -> open((Screen) Class.forName("com.talhanation.recruits.client.gui.faction.FactionMainScreen")
                .getConstructor(Player.class).newInstance(player)));
    }

    static boolean bestiary() {
        return attempt("the bestiary", () -> {
            ItemStack book = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("alexsmobs", "animal_dictionary")));
            open((Screen) Class.forName("com.github.alexthe666.alexsmobs.client.gui.GUIAnimalDictionary").getConstructor(ItemStack.class).newInstance(book));
        });
    }

    /** @param tree which tree to show first, or null for the last one */
    static boolean skills(@Nullable ResourceLocation tree) {
        return attempt("the skill trees", () -> Skills.open(tree));
    }

    private static final class Skills {
        static void open(@Nullable ResourceLocation tree) {
            SkillsClientMod.getInstance().openScreen(Optional.ofNullable(tree));
        }
    }

    /** One of the pack's own FancyMenu pages, or null if it isn't there. */
    @Nullable
    static Screen page(String name, Screen before) {
        Screen[] page = new Screen[1];
        attempt("the page " + name, () -> {
            Class<?> pages = Class.forName("de.keksuccino.fancymenu.customization.customgui.CustomGuiHandler");
            if ((boolean) pages.getMethod("guiExists", String.class).invoke(null, name)) page[0] = (Screen) pages.getMethod("constructInstance", String.class, Screen.class, Screen.class).invoke(null, name, before, null);
        });
        return page[0];
    }

    // ---- for the settings

    /** A mod's own settings, the way Forge's list of mods opens them. */
    static boolean settings(String mod, Screen before) {
        return attempt("the settings of " + mod, () -> open(ModList.get().getModContainerById(mod).flatMap(c -> ConfigScreenHandler.getScreenFactoryFor(c.getModInfo()))
                .orElseThrow(() -> new IllegalStateException("It has no settings screen")).apply(Minecraft.getInstance(), before)));
    }

    static boolean video(Screen before) {
        return attempt("the video settings", () -> open(has("embeddium")
                ? (Screen) Class.forName("me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI").getConstructor(Screen.class).newInstance(before)
                : new VideoSettingsScreen(before, Minecraft.getInstance().options)));
    }

    static boolean horizonSettings(Screen before) {
        return attempt("the horizon settings", () -> {
            String name = "com.seibel.distanthorizons.common.wrappers.gui.GetConfigScreen";
            Method screen;
            try { // one file for two loaders: the mod renames the right class while the game starts
                screen = Class.forName(name).getMethod("getScreen", Screen.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                screen = Class.forName(name + "_forge").getMethod("getScreen", Screen.class);
            }
            open((Screen) screen.invoke(null, before));
        });
    }

    static boolean voiceSettings(Screen before) {
        return attempt("the voice chat settings", () -> open((Screen) Class.forName("de.maxhenkel.voicechat.gui.VoiceChatSettingsScreen").getConstructor(Screen.class).newInstance(before)));
    }

    private static Object voice() throws ReflectiveOperationException {
        return Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager").getMethod("getPlayerStateManager").invoke(null);
    }

    static boolean voiceOn() {
        boolean[] on = {false};
        attempt("the voice chat switch", () -> on[0] = !(boolean) voice().getClass().getMethod("isDisabled").invoke(voice()));
        return on[0];
    }

    static void voice(boolean on) {
        attempt("the voice chat switch", () -> voice().getClass().getMethod("setDisabled", boolean.class).invoke(voice(), !on));
    }

    private static Object items() throws ReflectiveOperationException {
        return Class.forName("mezz.jei.common.Internal").getMethod("getClientToggleState").invoke(null);
    }

    private static Object ask(String type, Object of, String what) throws ReflectiveOperationException {
        return Class.forName(type).getMethod(what).invoke(of);
    }

    static boolean itemList() {
        boolean[] on = {false};
        attempt("the item list switch", () -> on[0] = (boolean) ask("mezz.jei.common.config.IClientToggleState", items(), "isOverlayEnabled"));
        return on[0];
    }

    public static void itemList(boolean on) {
        if (itemList() != on) attempt("the item list switch", () -> ask("mezz.jei.common.config.IClientToggleState", items(), "toggleOverlayEnabled"));
    }

    // Xaero's Minimap

    private static final String MAP = "xaero.hud.minimap.common.config.option.MinimapProfiledConfigOptions", OPTION = "xaero.lib.common.config.option.ConfigOption";

    private static Object mapSettings() throws ReflectiveOperationException {
        Class<?> hud = Class.forName("xaero.common.HudMod");
        return hud.getMethod("getHudConfigs").invoke(hud.getField("INSTANCE").get(null));
    }

    private static Object mapProfile() throws ReflectiveOperationException {
        Object manager = ask("xaero.lib.common.config.channel.ConfigChannel", mapSettings(), "getClientConfigManager");
        return ask("xaero.lib.client.config.ClientConfigManager", manager, "getCurrentProfile");
    }

    /** @return 0 round, 1 square, 2 off */
    static int minimap() {
        int[] shape = {2};
        attempt("the minimap's settings", () -> {
            Method get = Class.forName("xaero.lib.common.config.Config").getMethod("get", Class.forName(OPTION));
            Class<?> options = Class.forName(MAP);
            if (Boolean.TRUE.equals(get.invoke(mapProfile(), options.getField("DISPLAY_MINIMAP").get(null)))) shape[0] = (int) get.invoke(mapProfile(), options.getField("SHAPE").get(null)) == 1 ? 0 : 1;
        });
        return shape[0];
    }

    static void minimap(int shape) {
        attempt("the minimap's settings", () -> {
            Object profile = mapProfile();
            Class<?> options = Class.forName(MAP);
            Method set = profile.getClass().getMethod("set", Class.forName(OPTION), Object.class);
            set.invoke(profile, options.getField("DISPLAY_MINIMAP").get(null), shape != 2);
            if (shape != 2) set.invoke(profile, options.getField("SHAPE").get(null), shape == 0 ? 1 : 0);
            Object files = ask("xaero.lib.common.config.channel.ConfigChannel", mapSettings(), "getClientConfigProfileIO");
            for (Method save : files.getClass().getMethods()) {
                if (!save.getName().equals("save") || save.getParameterCount() != 1 || !save.getParameterTypes()[0].isInstance(profile)) continue;
                save.invoke(files, profile);
                return;
            }
            throw new NoSuchMethodException("save");
        });
    }

    // Distant Horizons

    private static final String FAR = "com.seibel.distanthorizons.api.";

    private static Object farDistance() throws ReflectiveOperationException {
        Object all = Class.forName(FAR + "DhApi$Delayed").getField("configs").get(null);
        if (all == null) throw new IllegalStateException("Distant Horizons isn't ready");
        Object graphics = ask(FAR + "interfaces.config.IDhApiConfig", all, "graphics");
        return ask(FAR + "interfaces.config.client.IDhApiGraphicsConfig", graphics, "chunkRenderDistance");
    }

    /** Whether Distant Horizons has started. Before that its settings can't be read. */
    static boolean horizonReady() {
        boolean[] ready = {false};
        if (has("distanthorizons")) attempt("the horizon's start", () -> ready[0] = Class.forName(FAR + "DhApi$Delayed").getField("configs").get(null) != null);
        return ready[0];
    }

    /** Whether the player has the horizon on. */
    static boolean horizonOn() {
        boolean[] on = {false};
        attempt("whether the horizon is on", () -> {
            Object graphics = ask(FAR + "interfaces.config.IDhApiConfig", Class.forName(FAR + "DhApi$Delayed").getField("configs").get(null), "graphics");
            on[0] = (boolean) ask(FAR + "interfaces.config.IDhApiConfigValue", ask(FAR + "interfaces.config.client.IDhApiGraphicsConfig", graphics, "renderingEnabled"), "getValue");
        });
        return on[0];
    }

    /** Whether the shaders would be told about the horizon if they were read now. */
    static boolean shadersSeeHorizon() {
        boolean[] see = {true}; // if it can't be asked, don't wait for it
        attempt("the shaders' horizon", () -> see[0] = (boolean) Class.forName("net.irisshaders.iris.compat.dh.DHCompat").getMethod("hasRenderingEnabled").invoke(null));
        return see[0];
    }

    static void readShadersAgain() {
        attempt("the shaders", () -> Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null));
    }

    /** How far the horizon is, in chunks, or 0 if there is none. */
    static int horizon() {
        int[] far = {0};
        if (has("distanthorizons")) attempt("the horizon's distance", () -> far[0] = (int) ask(FAR + "interfaces.config.IDhApiConfigValue", farDistance(), "getValue"));
        return far[0];
    }

    static void horizon(int chunks) {
        if (!has("distanthorizons")) return;
        attempt("the horizon's distance", () -> {
            // the mod's own setting, which it saves; one set through its API is gone after a restart
            Object value = Class.forName("com.seibel.distanthorizons.core.config.Config$Client$Advanced$Graphics$Quality").getField("lodChunkRenderDistanceRadius").get(null);
            value.getClass().getMethod("set", Object.class).invoke(value, chunks);
        });
    }

    private static void horizonSetting(String group, String name, Object value) throws ReflectiveOperationException {
        Object entry = Class.forName("com.seibel.distanthorizons.core.config.Config$" + group).getField(name).get(null);
        // what the player's file says: "get" gives what shaders put over it while they run
        Object now = entry.getClass().getMethod("getTrueValue").invoke(entry);
        if (now instanceof Enum<?> old && value instanceof String word) {
            for (Object each : old.getDeclaringClass().getEnumConstants()) if (((Enum<?>) each).name().equals(word)) value = each;
        }
        if (!value.equals(now)) entry.getClass().getMethod("set", Object.class).invoke(entry, value);
    }

    /** How finely the horizon is drawn: LOW, MEDIUM or HIGH. */
    static void horizonDetail(String level) {
        if (!has("distanthorizons")) return;
        attempt("the horizon's detail", () -> {
            horizonSetting("Client$Advanced$Graphics$Quality", "horizontalQuality", level);
            horizonSetting("Client$Advanced$Graphics$Quality", "verticalQuality", level);
            horizonSetting("Client$Advanced$Graphics$Quality", "maxHorizontalResolution", level.equals("LOW") ? "TWO_BLOCKS" : "BLOCK");
        });
    }

    /** How much of the processor the horizon may use: so many threads, each working this part of the time. */
    static void horizonThreads(int threads, double part) {
        if (!has("distanthorizons")) return;
        attempt("the horizon's threads", () -> {
            horizonSetting("Common$MultiThreading", "numberOfThreads", threads);
            horizonSetting("Common$MultiThreading", "threadRunTimeRatio", part);
        });
    }

    /**
     * The horizon's finer effects. They are worked out for the whole screen in every frame, however far one sees, and take two thirds of the time on
     * graphics built into a processor. The clouds belong to the horizon too and stay.
     */
    static void horizonEffects(boolean on) {
        if (!has("distanthorizons")) return;
        horizonTry("/enableSsao/%1$s,/enableAntiAliasing/%1$s,Quality/ditherDhFade/%1$s,Quality/vanillaFadeMode/%2$s,Fog/enableDhFog/%1$s,Texture/enableTexturedLods/%1$s,Model/enableBlockModels/%1$s,NoiseTexture/enableNoiseTexture/%1$s"
                .formatted(on, on ? "DOUBLE_PASS" : "NONE"));
    }

    /** For the speed test: any settings of Distant Horizons, written as Group/name/value and separated by commas. */
    static void horizonTry(String settings) {
        attempt("the horizon's settings", () -> {
            for (String each : settings.split(",")) {
                String[] part = each.split("/");
                horizonSetting("Client$Advanced$Graphics" + (part[0].isEmpty() ? "" : "$" + part[0]), part[1], part[2].matches("true|false") ? Boolean.valueOf(part[2]) : part[2]);
            }
        });
    }

    static void horizonShown(boolean on) {
        if (!has("distanthorizons")) return;
        attempt("the horizon", () -> {
            Object all = Class.forName(FAR + "DhApi$Delayed").getField("configs").get(null);
            Object value = ask(FAR + "interfaces.config.client.IDhApiGraphicsConfig", ask(FAR + "interfaces.config.IDhApiConfig", all, "graphics"), "renderingEnabled");
            Class.forName(FAR + "interfaces.config.IDhApiConfigValue").getMethod("setValue", Object.class).invoke(value, on);
        });
    }

    // Oculus

    private static final String SHADERS = "net.irisshaders.iris.", QUALITY = "SHADOW_QUALITY", REACH = "shadowDistance";
    /** Quality and reach of the shadows, in the words of the pack's shaders (Complementary). */
    private static final String[][] SHADOWS = {{"-1", "64.0"}, {"0", "96.0"}, {"1", "128.0"}, {"2", "192.0"}, {"3", "224.0"}};

    private static Object shaderSettings() throws ReflectiveOperationException {
        Object api = Class.forName(SHADERS + "api.v0.IrisApi").getMethod("getInstance").invoke(null);
        return ask(SHADERS + "api.v0.IrisApi", api, "getConfig");
    }

    static boolean shaders() {
        boolean[] on = {false};
        if (has("oculus")) attempt("the shader switch", () -> on[0] = (boolean) ask(SHADERS + "api.v0.IrisApiConfig", shaderSettings(), "areShadersEnabled"));
        return on[0];
    }

    static void shaders(boolean on) {
        if (has("oculus")) attempt("the shader switch", () -> Class.forName(SHADERS + "api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(shaderSettings(), on));
    }

    static boolean shaderPacks(Screen before) {
        return attempt("the shader packs", () -> {
            Object api = Class.forName(SHADERS + "api.v0.IrisApi").getMethod("getInstance").invoke(null);
            open((Screen) Class.forName(SHADERS + "api.v0.IrisApi").getMethod("openMainIrisScreenObj", Object.class).invoke(api, before));
        });
    }

    /** @return which of the levels the shadows are on, or -1 if there are no shaders or they don't know these levels */
    static int shadows() {
        int[] level = {-1};
        if (has("oculus")) attempt("the shadow setting", () -> {
            Optional<?> pack = (Optional<?>) Class.forName(SHADERS + "Iris").getMethod("getCurrentPack").invoke(null);
            if (pack.isEmpty()) return;
            Object options = pack.get().getClass().getMethod("getShaderPackOptions").invoke(pack.get());
            Object known = options.getClass().getMethod("getOptionSet").invoke(options);
            Map<?, ?> texts = (Map<?, ?>) known.getClass().getMethod("getStringOptions").invoke(known);
            if (!texts.containsKey(QUALITY) || !texts.containsKey(REACH)) return;
            Object values = options.getClass().getMethod("getOptionValues").invoke(options);
            String now = (String) Class.forName(SHADERS + "shaderpack.option.values.OptionValues").getMethod("getStringValueOrDefault", String.class).invoke(values, QUALITY);
            level[0] = Math.max(0, Math.min(SHADOWS.length - 1, Integer.parseInt(now.trim()) + 1));
        });
        return level[0];
    }

    /** @param now whether to load the shaders again right away */
    @SuppressWarnings("unchecked")
    static void shadows(int level, boolean now) {
        if (has("oculus")) attempt("the shadow setting", () -> {
            Class<?> iris = Class.forName(SHADERS + "Iris");
            Map<String, String> next = (Map<String, String>) iris.getMethod("getShaderPackOptionQueue").invoke(null);
            next.put(QUALITY, SHADOWS[level][0]);
            next.put(REACH, SHADOWS[level][1]);
            if (now) iris.getMethod("reload").invoke(null);
        });
    }

    /** The quality levels of the pack's shaders (Complementary), copied from its own list. */
    private static final Map<String, String> PROFILES = Map.of(
            "POTATO", "SHADOW_QUALITY=-1 shadowDistance=64.0 WATER_REFLECT_QUALITY=1 BLOCK_REFLECT_QUALITY=0 LIGHTSHAFT_QUALI_DEFINE=0 FXAA_DEFINE=-1 DETAIL_QUALITY=0 CLOUD_QUALITY=1",
            "VERYLOW", "SHADOW_QUALITY=0 shadowDistance=64.0 WATER_REFLECT_QUALITY=1 BLOCK_REFLECT_QUALITY=0 LIGHTSHAFT_QUALI_DEFINE=0 FXAA_DEFINE=-1 DETAIL_QUALITY=0 CLOUD_QUALITY=1",
            "LOW", "SHADOW_QUALITY=0 shadowDistance=96.0 WATER_REFLECT_QUALITY=2 BLOCK_REFLECT_QUALITY=1 LIGHTSHAFT_QUALI_DEFINE=0 FXAA_DEFINE=-1 DETAIL_QUALITY=2 CLOUD_QUALITY=2",
            "MEDIUM", "SHADOW_QUALITY=1 shadowDistance=128.0 WATER_REFLECT_QUALITY=2 BLOCK_REFLECT_QUALITY=1 LIGHTSHAFT_QUALI_DEFINE=1 FXAA_DEFINE=1 DETAIL_QUALITY=2 CLOUD_QUALITY=2",
            "HIGH", "SHADOW_QUALITY=2 shadowDistance=192.0 WATER_REFLECT_QUALITY=2 BLOCK_REFLECT_QUALITY=3 LIGHTSHAFT_QUALI_DEFINE=2 FXAA_DEFINE=1 DETAIL_QUALITY=2 CLOUD_QUALITY=2");

    /** @param now whether to load the shaders again right away */
    @SuppressWarnings("unchecked")
    static void shaderProfile(String name, boolean now) {
        if (has("oculus")) attempt("the shader quality", () -> {
            Class<?> iris = Class.forName(SHADERS + "Iris");
            Map<String, String> next = (Map<String, String>) iris.getMethod("getShaderPackOptionQueue").invoke(null);
            for (String each : PROFILES.get(name).split(" ")) next.put(each.substring(0, each.indexOf('=')), each.substring(each.indexOf('=') + 1));
            if (now) iris.getMethod("reload").invoke(null);
        });
    }

    /** Our edited copy of the Mellow shaders (tools/mellow in the pack): much faster than Complementary, with nicer water and evenings than its makers gave it. */
    static final String MELLOW = "Mellow-Vatra.zip";
    private static final String USUAL = "ComplementaryUnbound_r5.4.zip";

    static void mellow() {
        shaderTry(MELLOW + ",!BLOOM,CLOUD_STYLE=1,WATER_NORMALS,WATER_TEXTURE_MODE=2,REFLECTIONS=2,TAA_MODE=0,!SMAA,!GODRAYS,!SSAO,!USE_LQ_DEPTH,!IMAGE_SHARPENING");
    }

    /** Back to the usual shaders, but only from Mellow: a pack the player picked stays. */
    static void leaveMellow() {
        if (has("oculus")) attempt("the usual shader pack", () -> {
            Object config = Class.forName(SHADERS + "Iris").getMethod("getIrisConfig").invoke(null);
            if (!config.getClass().getMethod("getShaderPackName").invoke(config).equals(Optional.of(MELLOW))) return;
            config.getClass().getMethod("setShaderPackName", String.class).invoke(config, USUAL);
            config.getClass().getMethod("save").invoke(config);
        });
    }

    /** Another shader pack with some of its options, such as {@code Mellow.zip,CLOUD_STYLE=0,!BLOOM}. Asking for a reset as well would throw these away. */
    @SuppressWarnings("unchecked")
    static void shaderTry(String words) {
        if (has("oculus")) attempt("another shader pack", () -> {
            String[] parts = words.split(",");
            Class<?> iris = Class.forName(SHADERS + "Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            config.getClass().getMethod("setShaderPackName", String.class).invoke(config, parts[0]);
            Map<String, String> next = (Map<String, String>) iris.getMethod("getShaderPackOptionQueue").invoke(null);
            next.clear();
            for (int k = 1; k < parts.length; k++) {
                int at = parts[k].indexOf('=');
                if (at > 0) next.put(parts[k].substring(0, at), parts[k].substring(at + 1));
                else next.put(parts[k].replace("!", ""), String.valueOf(!parts[k].startsWith("!")));
            }
            shaders(true);
            LogUtils.getLogger().info("Shaders now: {}, problem: {}", iris.getMethod("getCurrentPackName").invoke(null), iris.getMethod("getStoredError").invoke(null));
        });
    }

    private static void open(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }
}
