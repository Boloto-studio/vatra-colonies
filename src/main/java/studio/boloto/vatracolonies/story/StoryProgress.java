package studio.boloto.vatracolonies.story;

import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.QuestData;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Reads the world's storylines, tells the players, and does the two things Custom NPCs can't: an objective of several parts starts and ends as
 * one, and an objective can start by itself when the one before is finished. Looks once a second and only at what players have, so there's
 * nothing to save or to get out of step.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class StoryProgress {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MOST = 200_000;

    private static Storylines lines = Storylines.NONE;
    private static String text = "";
    private static long changed = -1;

    private StoryProgress() {}

    /** The order of this world's story, on the server's side. */
    public static Storylines lines() {
        return lines;
    }

    /** The file can change while the world runs: the workshop writes it. */
    private static boolean look(MinecraftServer server) {
        Path file = server.getWorldPath(new LevelResource("customnpcs")).resolve("storylines.json");
        try {
            long now = Files.isRegularFile(file) ? Files.getLastModifiedTime(file).toMillis() : 0;
            if (now == changed) return false;
            changed = now;
            String read = now == 0 ? "" : Files.readString(file, StandardCharsets.UTF_8);
            Storylines found = now == 0 ? Storylines.NONE : Storylines.read(read);
            if (found == null || read.length() > MOST) {
                LOG.warn("{} can't be used, so the story keeps its last order", file);
                return false;
            }
            lines = found;
            text = read;
            return true;
        } catch (Exception e) {
            LOG.warn("Could not read {}", file, e);
            return false;
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        look(player.server);
        Network.sendTo(player, new Network.StoryOrder(text));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 20 != 0 || !ModList.get().isLoaded("customnpcs")) return;
        if (event.getServer().getTickCount() % 100 == 0 && look(event.getServer()))
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) Network.sendTo(player, new Network.StoryOrder(text));
        if (lines.lines().isEmpty()) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers())
            for (Storylines.Line line : lines.lines()) for (Storylines.Quest quest : line.quests()) Quests.follow(player, quest.objectives());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        lines = Storylines.NONE;
        text = "";
        changed = -1;
    }

    /** Apart, so that it's only loaded when Custom NPCs is there. */
    private static final class Quests {
        static void follow(ServerPlayer player, List<Storylines.Objective> objectives) {
            for (int k = 0; k < objectives.size(); k++) {
                Storylines.Objective each = objectives.get(k);
                boolean begun = begun(player, each);
                if (begun ? each.parts().size() > 1 : each.auto() && ready(player, objectives, k)) start(player, each, begun);
            }
        }

        private static boolean begun(ServerPlayer player, Storylines.Objective objective) {
            for (Storylines.Part part : objective.parts()) if (PlayerQuestController.isQuestActive(player, part.quest()) || PlayerQuestController.isQuestFinished(player, part.quest())) return true;
            return false;
        }

        private static boolean finished(ServerPlayer player, Storylines.Objective objective) {
            for (Storylines.Part part : objective.parts()) if (!PlayerQuestController.isQuestFinished(player, part.quest())) return false;
            return !objective.parts().isEmpty();
        }

        /** Not when the player is already past it, as in a world from before the objective was added. */
        private static boolean ready(ServerPlayer player, List<Storylines.Objective> objectives, int k) {
            for (int later = k + 1; later < objectives.size(); later++) if (begun(player, objectives.get(later))) return false;
            for (Storylines.Objective before : objectives) if (objectives.get(k).after().contains(before.id()) && finished(player, before)) return true;
            return false;
        }

        /** Only the first part is announced: to the player it is one objective. */
        private static void start(ServerPlayer player, Storylines.Objective objective, boolean announced) {
            for (Storylines.Part part : objective.parts()) {
                var quest = (noppes.npcs.controllers.data.Quest) QuestController.instance.quests.get(part.quest());
                if (quest == null || PlayerQuestController.isQuestActive(player, part.quest()) || PlayerQuestController.isQuestFinished(player, part.quest())) continue;
                if (!announced) {
                    PlayerQuestController.addActiveQuest(quest, player);
                    announced = true;
                    continue;
                }
                PlayerData data = PlayerData.get(player);
                data.questData.activeQuests.put(quest.id, new QuestData(quest));
                data.updateClient = true;
            }
        }
    }
}
