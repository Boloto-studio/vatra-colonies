package studio.boloto.vatracolonies.party;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import noppes.npcs.NoppesUtilPlayer;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.constants.EnumQuestRepeat;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestData;
import noppes.npcs.packets.server.SPacketQuestCompletionCheck;
import noppes.npcs.quests.QuestDialog;
import noppes.npcs.quests.QuestItem;
import noppes.npcs.quests.QuestKill;
import noppes.npcs.quests.QuestManual;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.mixin.npcs.CompletionAccess;
import studio.boloto.vatracolonies.story.GoalNames;
import studio.boloto.vatracolonies.story.StoryProgress;
import studio.boloto.vatracolonies.story.Storylines;

/**
 * Quests done together: what one member starts, the others get too; what one does counts for all; when one hands it in, all have finished it.
 * Custom NPCs keeps every player's quests apart, so this keeps them equal. Only loaded when Custom NPCs is there.
 */
public final class PartyQuests {
    private static final int ITEMS = 0, DIALOGS = 1, KILLS = 2, LOCATIONS = 3, AREA_KILLS = 4;
    private static final String[] PLACES = {"LocationFound", "Location2Found", "Location3Found"};

    /** How far the counting of one quest was, and who was in it. */
    private static final class Shared {
        final Map<String, Integer> counts = new HashMap<>();
        final Set<UUID> who = new HashSet<>();
    }

    private static final class Memory {
        final Map<UUID, Set<Integer>> seen = new HashMap<>();
        final Map<Integer, Shared> shared = new HashMap<>();
        final Map<Integer, String> by = new HashMap<>();
        /** Quests waiting for a player's answer. */
        final Map<UUID, Map<Integer, String>> asked = new HashMap<>();
        /** Who still has to be given the end of a quest that another member finished. */
        final List<Runnable> next = new ArrayList<>();
    }

    private static final Map<UUID, Memory> MEMORY = new HashMap<>();
    /** The player who right now gets the end of a quest without having to do it. */
    @Nullable
    private static ServerPlayer given;

    private PartyQuests() {}

    static void forget() {
        MEMORY.clear();
    }

    private static Memory memory(Party party) {
        return MEMORY.computeIfAbsent(party.id, k -> new Memory());
    }

    @Nullable
    private static Quest quest(int id) {
        return (Quest) QuestController.instance.quests.get(id);
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, QuestData> active(Player player) {
        return PlayerData.get(player).questData.activeQuests;
    }

    private static List<ServerPlayer> holders(List<ServerPlayer> here, int quest) {
        return here.stream().filter(p -> active(p).containsKey(quest)).toList();
    }

    // ---- every tick

    /** @return whether something changed that has to be saved */
    static boolean tick(Party party, List<ServerPlayer> here, int now) {
        Memory memory = memory(party);
        boolean changed = !memory.next.isEmpty();
        List<Runnable> next = List.copyOf(memory.next);
        memory.next.clear();
        next.forEach(Runnable::run);
        Set<Integer> all = new HashSet<>();
        for (ServerPlayer player : here) all.addAll(active(player).keySet());
        for (int id : all) {
            List<ServerPlayer> holders = holders(here, id);
            Quest quest = quest(id);
            if (quest != null && holders.size() > 1) count(memory, quest, holders, now);
            else memory.shared.remove(id);
        }
        memory.shared.keySet().retainAll(all);
        if (now % 10 == 0) changed |= started(party, memory, here);
        if (now % 20 == 0) Parties.tell(here.get(0).server, party);
        return changed;
    }

    private static void count(Memory memory, Quest quest, List<ServerPlayer> holders, int now) {
        switch (quest.type) {
            case ITEMS -> {
                if (now % 20 == 0) for (ServerPlayer each : holders) PlayerData.get(each).questData.checkQuestCompletion(each, ITEMS);
            }
            case DIALOGS -> {
                for (Object dialog : ((QuestDialog) quest.questInterface).dialogs.values()) {
                    if (holders.stream().noneMatch(p -> PlayerData.get(p).dialogData.dialogsRead.contains(dialog))) continue;
                    for (ServerPlayer each : holders) if (PlayerData.get(each).dialogData.dialogsRead.add((Integer) dialog)) changed(each, quest);
                }
            }
            case LOCATIONS -> {
                for (String place : PLACES) {
                    if (holders.stream().noneMatch(p -> active(p).get(quest.id).extraData.getBoolean(place))) continue;
                    for (ServerPlayer each : holders) {
                        CompoundTag found = active(each).get(quest.id).extraData;
                        if (found.getBoolean(place)) continue;
                        found.putBoolean(place, true);
                        changed(each, quest);
                    }
                }
            }
            default -> numbers(memory, quest, holders);
        }
    }

    /** Kills, and goals that scripts count. What each has done since the last look is added up for all. */
    @SuppressWarnings("unchecked")
    private static void numbers(Memory memory, Quest quest, List<ServerPlayer> holders) {
        Function<QuestData, Map<String, Integer>> read;
        Map<String, Integer> targets;
        if (quest.questInterface instanceof QuestKill kill) {
            read = kill::getKilled;
            targets = kill.targets;
        } else if (quest.questInterface instanceof QuestManual manual) {
            read = manual::getManual;
            targets = manual.manuals;
        } else return;
        Map<ServerPlayer, Map<String, Integer>> each = new HashMap<>();
        for (ServerPlayer player : holders) each.put(player, read.apply(active(player).get(quest.id)));
        Shared shared = memory.shared.computeIfAbsent(quest.id, k -> new Shared());
        for (Map.Entry<String, Integer> target : targets.entrySet()) {
            String name = target.getKey();
            int before = shared.counts.getOrDefault(name, 0), sum = 0, most = 0, joined = 0;
            for (ServerPlayer player : holders) {
                int count = each.get(player).getOrDefault(name, 0), more = Math.max(0, count - before);
                if (!shared.who.contains(player.getUUID())) joined = Math.max(joined, count); // somebody new brings what they had, but it isn't added
                else {
                    sum += more;
                    most = Math.max(most, more);
                }
            }
            // an area quest already gives one kill to everybody who stands near
            int count = Math.min(target.getValue(), Math.max(joined, before + (quest.type == AREA_KILLS ? most : sum)));
            shared.counts.put(name, count);
        }
        shared.who.clear();
        for (ServerPlayer player : holders) {
            shared.who.add(player.getUUID());
            HashMap<String, Integer> mine = new HashMap<>(each.get(player));
            boolean changed = false;
            for (Map.Entry<String, Integer> count : shared.counts.entrySet()) {
                if (count.getValue() <= mine.getOrDefault(count.getKey(), 0)) continue;
                mine.put(count.getKey(), count.getValue());
                changed = true;
            }
            if (!changed) continue;
            QuestData data = active(player).get(quest.id);
            if (quest.questInterface instanceof QuestKill kill) kill.setKilled(data, mine);
            else ((QuestManual) quest.questInterface).setManual(data, mine);
            changed(player, quest);
        }
    }

    private static void changed(ServerPlayer player, Quest quest) {
        PlayerData data = PlayerData.get(player);
        data.questData.checkQuestCompletion(player, quest.type);
        data.updateClient = true;
    }

    /** A member without the quest, who has perhaps done it long ago, still helps the others with it. */
    public static void killed(ServerPlayer killer, LivingEntity victim) {
        List<ServerPlayer> here = Parties.with(killer);
        if (here.size() < 2) return;
        String type = victim instanceof Player ? "Player" : ForgeRegistries.ENTITY_TYPES.getKey(victim.getType()).toString(), name = victim.getName().getString();
        Set<Integer> done = new HashSet<>(active(killer).keySet());
        for (ServerPlayer player : here) for (QuestData data : List.copyOf(active(player).values())) {
            if (data.quest == null || !(data.quest.questInterface instanceof QuestKill kill) || !done.add(data.quest.id)) continue;
            String target = kill.targets.containsKey(name) ? name : type;
            if (!kill.targets.containsKey(target)) continue;
            @SuppressWarnings("unchecked") HashMap<String, Integer> killed = kill.getKilled(data);
            int count = killed.getOrDefault(target, 0);
            if (count >= (Integer) kill.targets.get(target)) continue;
            killed.put(target, count + 1);
            kill.setKilled(data, killed);
            changed(player, data.quest);
        }
    }

    // ---- starting

    private static boolean started(Party party, Memory memory, List<ServerPlayer> here) {
        boolean changed = false;
        for (ServerPlayer player : here) {
            Set<Integer> now = Set.copyOf(active(player).keySet());
            Set<Integer> before = memory.seen.put(player.getUUID(), new HashSet<>(now));
            if (before == null) continue; // what somebody brings along stays their own until they share it
            for (int id : now) if (!before.contains(id) && !party.helps(player.getUUID(), id)) changed |= offer(party, memory, player, id, here);
        }
        return changed;
    }

    private static boolean offer(Party party, Memory memory, ServerPlayer from, int id, List<ServerPlayer> here) {
        Quest quest = quest(id);
        if (quest == null) return false;
        memory.by.putIfAbsent(id, from.getScoreboardName());
        boolean changed = false;
        for (ServerPlayer other : here) {
            if (other == from || !PlayerQuestController.canQuestBeAccepted(other, id)) continue;
            Storylines.Line line = line(id);
            int missing = missing(other, id);
            if (missing == 0) give(memory, other, quest);
            else if (line != null && party.spoiled.getOrDefault(other.getUUID(), Set.of()).contains(line.id())) {
                party.help(other.getUUID(), id);
                give(memory, other, quest);
                changed = true;
            } else if (memory.asked.computeIfAbsent(other.getUUID(), k -> new HashMap<>()).putIfAbsent(id, from.getScoreboardName()) == null)
                Network.sendTo(other, new PartyNews.Spoiler(id, from.getScoreboardName(), title(id, quest), line == null ? "" : line.name(), missing));
        }
        return changed;
    }

    private static void give(Memory memory, ServerPlayer player, Quest quest) {
        memory.seen.computeIfAbsent(player.getUUID(), k -> new HashSet<>()).add(quest.id);
        PlayerQuestController.addActiveQuest(quest, player);
    }

    static void act(ServerPlayer player, Party party, String what, int id) {
        Memory memory = memory(party);
        Quest quest = quest(id);
        if (quest == null) return;
        if (what.equals("share")) {
            if (active(player).containsKey(id)) offer(party, memory, player, id, Parties.online(player.server, party));
            Parties.tell(player.server, party);
            return;
        }
        Map<Integer, String> asked = memory.asked.getOrDefault(player.getUUID(), Map.of());
        if (asked.remove(id) == null || what.equals("skip")) return;
        // the others may have finished it while the question was open
        if (holders(Parties.online(player.server, party), id).isEmpty() || !PlayerQuestController.canQuestBeAccepted(player, id)) return;
        party.help(player.getUUID(), id);
        Storylines.Line line = line(id);
        if (line != null) party.spoiled.computeIfAbsent(player.getUUID(), k -> new HashSet<>()).add(line.id());
        give(memory, player, quest);
        Parties.tell(player.server, party);
    }

    // ---- where a quest is in the story

    @Nullable
    private static Storylines.Line line(int id) {
        for (Storylines.Line line : StoryProgress.lines().lines()) for (Storylines.Quest quest : line.quests()) if (has(quest, id)) return line;
        return null;
    }

    private static boolean has(Storylines.Quest quest, int id) {
        return quest.objectives().stream().anyMatch(o -> has(o, id));
    }

    private static boolean has(Storylines.Objective objective, int id) {
        return objective.parts().stream().anyMatch(p -> p.quest() == id);
    }

    private static String title(int id, Quest quest) {
        for (Storylines.Line line : StoryProgress.lines().lines()) for (Storylines.Quest each : line.quests()) if (has(each, id)) return each.title();
        return quest.title;
    }

    /** What the story calls this quest's goals, if it says. */
    private static List<String> tasks(int id) {
        for (Storylines.Line line : StoryProgress.lines().lines()) for (Storylines.Quest quest : line.quests()) for (Storylines.Objective objective : quest.objectives())
            for (Storylines.Part part : objective.parts()) if (part.quest() == id) return part.tasks();
        return List.of();
    }

    private static boolean finished(ServerPlayer player, Storylines.Objective objective) {
        return objective.parts().stream().allMatch(p -> PlayerQuestController.isQuestFinished(player, p.quest()));
    }

    /** How many quests the player hasn't done that come before this one, the one it belongs to included if its beginning is missing. */
    private static int missing(ServerPlayer player, int id) {
        Storylines.Line line = line(id);
        if (line == null) return 0;
        int missing = 0;
        for (Storylines.Quest quest : line.quests()) {
            if (!has(quest, id)) {
                if (!quest.objectives().stream().allMatch(o -> o.optional() || finished(player, o))) missing++;
                continue;
            }
            for (Storylines.Objective objective : quest.objectives()) if (has(objective, id) && !objective.after().isEmpty()
                    && quest.objectives().stream().noneMatch(o -> objective.after().contains(o.id()) && finished(player, o))) missing++;
            break;
        }
        return missing;
    }

    // ---- finishing

    /** Custom NPCs has just written down that the player finished this. */
    public static void finished(ServerPlayer player, Quest quest) {
        Party party = Parties.of(player.server).of(player.getUUID());
        if (party == null) return;
        Memory memory = memory(party);
        memory.by.remove(quest.id);
        if (party.helps(player.getUUID(), quest.id)) memory.next.add(() -> helped(party, player, quest));
        if (given == null) for (ServerPlayer other : Parties.online(player.server, party)) if (other != player && active(other).containsKey(quest.id)) memory.next.add(() -> give(other, quest));
        Parties.of(player.server).setDirty();
    }

    private static void give(ServerPlayer player, Quest quest) {
        if (player.hasDisconnected() || !active(player).containsKey(quest.id)) return;
        SPacketQuestCompletionCheck end = new SPacketQuestCompletionCheck(quest.id);
        end.player = player;
        given = player;
        try {
            ((CompletionAccess) end).vatra$handle();
        } finally {
            given = null;
        }
    }

    /** The player's own story stays where it was, and so the next quest is only another one to help with. */
    private static void helped(Party party, ServerPlayer player, Quest quest) {
        party.helping.get(player.getUUID()).remove(quest.id);
        PlayerData data = PlayerData.get(player);
        if (quest.repeat == EnumQuestRepeat.NONE) data.questData.finishedQuests.remove(quest.id);
        if (quest.hasNewQuest() && active(player).containsKey(quest.nextQuestid)) party.help(player.getUUID(), quest.nextQuestid);
        data.updateClient = true;
    }

    static void left(Party party, UUID member, @Nullable ServerPlayer player) {
        Memory memory = memory(party);
        memory.seen.remove(member);
        memory.asked.remove(member);
        if (player != null && party.helping.containsKey(member)) {
            for (int quest : party.helping.get(member)) active(player).remove(quest);
            PlayerData.get(player).updateClient = true;
        }
        if (party.members.size() < 2) MEMORY.remove(party.id);
    }

    // ---- what the quests of Custom NPCs ask, see the mixins

    /** Whether the player gets the end of a quest right now, whatever is missing. */
    public static boolean given(Player player) {
        return given != null && given == player;
    }

    /** Whose bags count for this quest: the player's first. */
    public static List<ServerPlayer> bags(ServerPlayer player, int quest) {
        return holders(Parties.with(player), quest);
    }

    public static int count(List<ServerPlayer> players, ItemStack wanted, QuestItem quest) {
        int count = 0;
        for (ServerPlayer player : players) for (int k = 0; k < player.getInventory().getContainerSize(); k++) {
            ItemStack item = player.getInventory().getItem(k);
            if (!item.isEmpty() && NoppesUtilPlayer.compareItems(wanted, item, quest.ignoreDamage, quest.ignoreNBT)) count += item.getCount();
        }
        return count;
    }

    public static boolean complete(List<ServerPlayer> players, QuestItem quest) {
        for (Object wanted : NoppesUtilPlayer.countStacks(quest.items, quest.ignoreDamage, quest.ignoreNBT))
            if (count(players, (ItemStack) wanted, quest) < ((ItemStack) wanted).getCount()) return false;
        return true;
    }

    /** From the one who hands it in, and what is missing from the others. */
    public static void take(List<ServerPlayer> players, QuestItem quest) {
        if (quest.leaveItems) return;
        for (Object each : NoppesUtilPlayer.countStacks(quest.items, quest.ignoreDamage, quest.ignoreNBT)) {
            ItemStack wanted = (ItemStack) each;
            int left = wanted.getCount();
            for (ServerPlayer player : players) for (int k = 0; k < player.getInventory().getContainerSize() && left > 0; k++) {
                ItemStack item = player.getInventory().getItem(k);
                if (item.isEmpty() || !NoppesUtilPlayer.compareItems(wanted, item, quest.ignoreDamage, quest.ignoreNBT)) continue;
                left -= player.getInventory().removeItem(k, left).getCount();
            }
        }
    }

    // ---- for the party's page

    static List<PartyNews.Quest> together(ServerPlayer player, Party party) {
        List<ServerPlayer> here = Parties.online(player.server, party);
        return read(player, party, q -> holders(here, q).size() > 1);
    }

    static List<PartyNews.Quest> own(ServerPlayer player, Party party) {
        List<ServerPlayer> here = Parties.online(player.server, party);
        return here.size() < 2 ? List.of() : read(player, party, q -> holders(here, q).size() < 2 && here.stream().anyMatch(p -> p != player && PlayerQuestController.canQuestBeAccepted(p, q)));
    }

    private static List<PartyNews.Quest> read(ServerPlayer player, Party party, java.util.function.IntPredicate which) {
        List<PartyNews.Quest> found = new ArrayList<>();
        Consumer<QuestData> add = data -> {
            List<PartyNews.Goal> goals = new ArrayList<>();
            List<String> tasks = tasks(data.quest.id);
            for (IQuestObjective goal : data.quest.questInterface.getObjectives(player)) {
                String task = goals.size() < tasks.size() ? tasks.get(goals.size()) : "";
                goals.add(new PartyNews.Goal(task.isBlank() ? GoalNames.of(goal) : task, goal.getProgress(), goal.getMaxProgress()));
            }
            found.add(new PartyNews.Quest(data.quest.id, title(data.quest.id, data.quest), memory(party).by.getOrDefault(data.quest.id, ""), goals));
        };
        for (QuestData data : active(player).values()) if (data.quest != null && which.test(data.quest.id)) add.accept(data);
        return found;
    }
}
