package studio.boloto.vatracolonies.skills;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Master titles next to a player's name: chat, player list and above the head. A new title is shown at once, and
 * the pause menu or /mytitle picks another one you've earned. Clients learn it from the player list, see client/TitleNames.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Titles {
    public static final String MARK = "vatra:title";
    public static final String NONE = "none";
    private static final String CHOSEN = "vatra.title", LOOK = "vatra.look", SEEN = "vatra.titles_seen";
    private static final Map<String, String> ALL = new LinkedHashMap<>(); // skill tag, or name of a whole tree -> language key
    private static final Map<String, ResourceLocation> TREES = new HashMap<>();

    static {
        for (String s : List.of("sabre_master", "master_rider", "shield_master", "spear_master", "sword_master", "bulava_master", "kharakternyk")) {
            ALL.put(Skills.kozak(s), "vatra.title." + s);
        }
        for (String s : List.of("bow_master", "crossbow_master", "beast_master", "knife_master", "poison_master", "shadow_master", "lisovyk")) {
            ALL.put(Skills.plastun(s), "vatra.title." + s);
        }
        for (String s : SkillAttributes.SCHOOLS) ALL.put(Skills.molfar(s + "_molfar"), "vatra.title." + s + "_molfar");
        // no single skill ends these two paths: the title is for learning everything in the tree
        TREES.put(Skills.HUTSUL.toString(), Skills.HUTSUL);
        ALL.put(Skills.HUTSUL.toString(), "vatra.title.forest_keeper");
        TREES.put(Skills.MAISTER.toString(), Skills.MAISTER);
        ALL.put(Skills.MAISTER.toString(), "vatra.title.master_engineer");
        ALL.put("vatra.quest.big_game_hunter", "vatra.title.big_game_hunter"); // given by the quest "The Big Hunt"
    }

    private Titles() {}

    private static CompoundTag data(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return all.getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static List<String> earned(Player player) {
        return ALL.keySet().stream().filter(title -> TREES.containsKey(title) ? player instanceof ServerPlayer p && Skills.finished(p, TREES.get(title)) : player.getTags().contains(title)).toList();
    }

    static void update(ServerPlayer player) {
        if (player.tickCount == 20) tell(player); // when logging in the skill trees may not have been ready
        CompoundTag data = data(player);
        List<String> earned = earned(player);
        String seen = String.join(",", earned);
        if (seen.equals(data.getString(SEEN))) return;
        List<String> before = List.of(data.getString(SEEN).split(","));
        String chosen = data.getString(CHOSEN);
        for (String title : earned) if (!before.contains(title)) chosen = title;
        if (!chosen.equals(NONE) && !earned.contains(chosen)) chosen = earned.isEmpty() ? "" : earned.get(earned.size() - 1);
        data.putString(CHOSEN, chosen);
        data.putString(SEEN, seen);
        refresh(player);
    }

    private static void refresh(ServerPlayer player) {
        player.refreshDisplayName();
        player.refreshTabListName();
        tell(player);
    }

    /** The pause menu lists the earned titles; clients can't see a player's tags. */
    private static void tell(ServerPlayer player) {
        if (player.connection == null || player instanceof FakePlayer) return;
        Network.sendTo(player, new Network.TitleList(earned(player).stream().map(Titles::id).toList(), chosen(player), data(player).getString(LOOK)));
    }

    /** @param look a decoration for the HUD, or "" to follow the title */
    static void look(ServerPlayer player, String look) {
        data(player).putString(LOOK, look);
        tell(player);
    }

    private static String chosen(Player player) {
        String title = data(player).getString(CHOSEN);
        return ALL.containsKey(title) ? id(title) : NONE;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) tell(player);
    }

    /** @param wanted the short name of a title, or "none" @return false if the player hasn't earned it */
    public static boolean choose(ServerPlayer player, String wanted) {
        String title = wanted.equals(NONE) ? NONE : earned(player).stream().filter(t -> id(t).equals(wanted)).findFirst().orElse(null);
        if (title == null) return false;
        data(player).putString(CHOSEN, title);
        refresh(player);
        return true;
    }

    /** A title in the reader's language, from its short name. */
    public static MutableComponent text(String id) {
        String key = "vatra.title." + id;
        return Component.translatableWithFallback(key, english(key));
    }

    private static MutableComponent title(Player player) {
        String chosen = chosen(player);
        return chosen.equals(NONE) ? null : Component.literal(" ").append(text(chosen))
                .withStyle(s -> s.withColor(ChatFormatting.GOLD).withInsertion(MARK));
    }

    @SubscribeEvent
    public static void onName(PlayerEvent.NameFormat event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MutableComponent title = title(player);
        if (title != null) event.setDisplayname(event.getDisplayname().copy().append(title));
    }

    @SubscribeEvent
    public static void onListName(PlayerEvent.TabListNameFormat event) {
        MutableComponent title = title(event.getEntity());
        if (title != null) event.setDisplayName(Component.empty().append(PlayerTeam.formatNameForTeam(event.getEntity().getTeam(), event.getEntity().getName())).append(title));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mytitle").then(Commands.argument("title", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                        java.util.stream.Stream.concat(earned(c.getSource().getPlayerOrException()).stream().map(Titles::id), java.util.stream.Stream.of(NONE)), b))
                .executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    if (!choose(player, StringArgumentType.getString(c, "title"))) {
                        c.getSource().sendFailure(Component.translatable("vatra.title.not_earned"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("vatra.title.changed", player.getDisplayName()), false);
                    return 1;
                })));
    }

    /** For the server's own log, which has no translations: "sabre_master" -> "Sabre Master". */
    private static String english(String key) {
        return org.apache.commons.lang3.text.WordUtils.capitalizeFully(last(key).replace('_', ' '));
    }

    /** What a title is called in the command and in messages: "sabre_master". */
    private static String id(String title) {
        return last(ALL.get(title));
    }

    private static String last(String key) {
        return key.substring(key.lastIndexOf('.') + 1);
    }
}
