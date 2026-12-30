package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.constants.EnumQuestCompletion;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.PlayerQuestData;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestData;
import noppes.npcs.shared.client.util.NoppesStringUtils;
import studio.boloto.vatracolonies.party.ClientParty;
import studio.boloto.vatracolonies.party.PartyNews;
import studio.boloto.vatracolonies.story.GoalNames;
import studio.boloto.vatracolonies.menus.Journal.Gift;
import studio.boloto.vatracolonies.menus.Journal.Goal;
import studio.boloto.vatracolonies.menus.Journal.Objective;
import studio.boloto.vatracolonies.menus.Journal.Tale;
import studio.boloto.vatracolonies.story.Storylines;

/** The journal's view of the Custom NPCs quests, put in order by {@link Storylines}. Only loaded when that mod is there. */
final class StoryQuests {
    private final Player player;
    private final PlayerQuestData data;

    private StoryQuests(Player player) {
        this.player = player;
        this.data = PlayerData.get(player).questData;
    }

    /** By line, in each the quests being done before the finished ones. */
    static List<Tale> read(Player player) {
        return player == null ? List.of() : new StoryQuests(player).tales();
    }

    private List<Tale> tales() {
        List<Tale> found = new ArrayList<>();
        Set<Integer> placed = new HashSet<>();
        for (Storylines.Line line : Storylines.known().lines()) {
            List<Tale> here = new ArrayList<>();
            for (Storylines.Quest quest : line.quests()) {
                List<Objective> objectives = new ArrayList<>();
                boolean done = true;
                for (Storylines.Objective each : quest.objectives()) {
                    for (Storylines.Part part : each.parts()) placed.add(part.quest());
                    Objective objective = objective(each);
                    if (objective != null) objectives.add(objective);
                    if (objective == null ? !each.optional() : !objective.done() && !each.optional()) done = false;
                }
                if (!objectives.isEmpty()) here.add(new Tale(quest.id(), line.name(), quest.title(), quest.text(), objectives, done));
            }
            here.sort(Comparator.comparing(Tale::done));
            found.addAll(here);
        }
        found.addAll(loose(placed));
        return found;
    }

    /** Quests nobody put in a line: each folder is a quest. */
    private List<Tale> loose(Set<Integer> placed) {
        Map<String, List<Quest>> folders = new LinkedHashMap<>();
        for (Object id : new java.util.TreeSet<Object>(QuestController.instance.quests.keySet())) {
            Quest quest = (Quest) QuestController.instance.quests.get(id);
            if (!placed.contains(quest.id) && (active(quest.id) || finished(quest.id))) folders.computeIfAbsent(quest.category == null ? quest.title : quest.category.title, k -> new ArrayList<>()).add(quest);
        }
        String line = PauseMenu.text(placed.isEmpty() ? "journal.story" : "journal.others").getString();
        List<Tale> found = new ArrayList<>();
        folders.forEach((name, quests) -> {
            quests.sort(Comparator.comparing((Quest q) -> !finished(q.id)).thenComparing(q -> data.finishedQuests.getOrDefault(q.id, 0L)));
            List<Objective> objectives = new ArrayList<>();
            for (Quest quest : quests) objectives.add(objective(new Storylines.Objective("", quest.title, "", false, false, List.of(), List.of(new Storylines.Part(quest.id, List.of())))));
            found.add(new Tale("folder:" + name, line, name, "", objectives, objectives.stream().allMatch(Objective::done)));
        });
        found.sort(Comparator.comparing(Tale::done));
        return found;
    }

    private boolean active(int id) {
        return data.activeQuests.containsKey(id);
    }

    private boolean finished(int id) {
        return data.finishedQuests.containsKey(id) && !active(id);
    }

    /** @return null if the player hasn't come to it */
    private Objective objective(Storylines.Objective each) {
        boolean begun = false, done = !each.parts().isEmpty();
        List<Goal> tasks = new ArrayList<>();
        List<Gift> gifts = new ArrayList<>();
        String giver = "", text = each.text();
        for (Storylines.Part part : each.parts()) {
            Quest quest = (Quest) QuestController.instance.quests.get(part.quest());
            boolean over = finished(part.quest());
            begun |= over || active(part.quest());
            done &= over;
            if (quest == null) continue;
            if (text.isBlank()) text = quest.getLogText();
            QuestData progress = (QuestData) data.activeQuests.get(part.quest());
            boolean ready = over || progress != null && progress.isCompleted;
            IQuestObjective[] goals = progress == null ? new IQuestObjective[0] : quest.questInterface.getObjectives(player);
            for (int k = 0; k < Math.max(goals.length, part.tasks().size()); k++) {
                IQuestObjective goal = k < goals.length ? goals[k] : null;
                String name = k < part.tasks().size() ? part.tasks().get(k) : "";
                if (name.isBlank()) {
                    if (goal == null) continue;
                    name = GoalNames.of(goal);
                }
                PartyNews.Goal together = goal == null ? null : ClientParty.goal(part.quest(), k); // all bags of a party count
                int have = together == null ? goal == null ? 0 : goal.getProgress() : together.have();
                if (goal != null && goal.getMaxProgress() > 1) name += " (" + have + "/" + goal.getMaxProgress() + ")";
                // without goals the mod calls it done from the start
                tasks.add(new Goal(name, over || ready && goals.length > 0 || goal != null && (goal.isCompleted() || together != null && together.have() >= together.need())));
            }
            if (over) continue;
            if (quest.completion == EnumQuestCompletion.Npc && giver.isEmpty() && quest.getNpcName() != null) giver = quest.getNpcName();
            for (int k = 0; k < quest.rewardItems.getContainerSize(); k++) {
                ItemStack stack = quest.rewardItems.getItem(k);
                if (!stack.isEmpty()) gifts.add(new Gift(stack, stack.getCount(), stack.getHoverName()));
            }
        }
        if (!begun) return null;
        return new Objective(Component.translatable(each.title()).getString(), Component.literal(NoppesStringUtils.formatText(text, player).replace("\r", "")), each.optional(), done, tasks, gifts, giver);
    }
}
