package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.api.handler.data.IQuestObjective;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.PlayerQuestData;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestData;
import noppes.npcs.shared.client.util.NoppesStringUtils;
import studio.boloto.vatracolonies.menus.Journal.Gift;
import studio.boloto.vatracolonies.menus.Journal.Goal;
import studio.boloto.vatracolonies.menus.Journal.Tale;

/** The journal's view of the Custom NPCs quests. Only loaded when that mod is there. */
final class StoryQuests {
    private StoryQuests() {}

    /** Quests being done first, then the finished ones, newest first. */
    static List<Tale> read(Player player) {
        List<Tale> found = new ArrayList<>();
        if (player == null) return found;
        PlayerQuestData data = PlayerData.get(player).questData;
        for (Object each : data.activeQuests.values()) if (((QuestData) each).quest != null) found.add(tale(((QuestData) each).quest, player, false));
        List<Object> finished = new ArrayList<>(data.finishedQuests.keySet());
        finished.sort((a, b) -> Long.compare((long) data.finishedQuests.get(b), (long) data.finishedQuests.get(a)));
        for (Object id : finished) {
            Quest quest = (Quest) QuestController.instance.quests.get(id);
            if (quest != null && !data.activeQuests.containsKey(id)) found.add(tale(quest, player, true));
        }
        return found;
    }

    private static Tale tale(Quest quest, Player player, boolean done) {
        List<Goal> goals = new ArrayList<>();
        if (!done) for (IQuestObjective goal : quest.questInterface.getObjectives(player)) goals.add(new Goal(goal.getMCText().getString(), goal.isCompleted()));
        if (!done && goals.isEmpty()) goals.add(new Goal(Component.translatable(quest.title).getString(), false)); // the page would look empty
        List<Gift> gifts = new ArrayList<>();
        if (!done) for (int k = 0; k < quest.rewardItems.getContainerSize(); k++) {
            ItemStack stack = quest.rewardItems.getItem(k);
            if (!stack.isEmpty()) gifts.add(new Gift(stack, stack.getCount(), stack.getHoverName()));
        }
        String from = quest.getNpcName() == null ? "" : quest.getNpcName();
        String text = done && !quest.completeText.isBlank() ? quest.completeText : quest.getLogText();
        return new Tale(quest.id, Component.translatable(quest.title).getString(), from, Component.literal(NoppesStringUtils.formatText(text, player).replace("\r", "")), goals, gifts, done);
    }
}
