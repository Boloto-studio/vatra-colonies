package studio.boloto.vatracolonies.skills;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** Which decoration a player's HUD gets. {@code /vatra_look PLAYERS LOOK} is for admins and stories; "title" goes back to following the title. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Looks {
    private static final List<String> ALL = List.of("common", "kozak", "plastun", "molfar", "hutsul", "maister");

    private Looks() {}

    /** @param title the short name of a title, see Titles */
    public static String of(String title) {
        if (title.endsWith("_molfar")) return "molfar";
        return switch (title) {
            case "sabre_master", "master_rider", "shield_master", "spear_master", "sword_master", "bulava_master", "kharakternyk" -> "kozak";
            case "bow_master", "crossbow_master", "beast_master", "knife_master", "poison_master", "shadow_master", "lisovyk", "big_game_hunter" -> "plastun";
            case "forest_keeper" -> "hutsul";
            case "master_engineer" -> "maister";
            default -> "common";
        };
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vatra_look").requires(s -> s.hasPermission(2)).then(Commands.argument("players", EntityArgument.players())
                .then(Commands.argument("look", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(ALL.stream(), Stream.of("title")), b))
                        .executes(c -> {
                            String look = StringArgumentType.getString(c, "look");
                            if (!look.equals("title") && !ALL.contains(look)) {
                                c.getSource().sendFailure(Component.translatable("vatracolonies.look.unknown", look));
                                return 0;
                            }
                            var players = EntityArgument.getPlayers(c, "players");
                            for (ServerPlayer player : players) Titles.look(player, look.equals("title") ? "" : look);
                            c.getSource().sendSuccess(() -> Component.translatable("vatracolonies.look.changed", look, players.size()), true);
                            return players.size();
                        }))));
    }
}
