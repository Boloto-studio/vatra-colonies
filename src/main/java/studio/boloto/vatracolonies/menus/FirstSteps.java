package studio.boloto.vatracolonies.menus;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.net.ClaimRewardMessage;
import dev.ftb.mods.ftbquests.net.SubmitTaskMessage;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObject;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.task.CheckmarkTask;
import dev.ftb.mods.ftbquests.quest.task.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import studio.boloto.vatracolonies.menus.Journal.Gift;
import studio.boloto.vatracolonies.menus.Journal.Goal;
import studio.boloto.vatracolonies.menus.Journal.State;
import studio.boloto.vatracolonies.menus.Journal.Step;

/** The journal's view of FTB Quests. Only loaded when that mod is there. */
final class FirstSteps {
    private FirstSteps() {}

    /** The quest window, unless the player is editing quests. */
    static boolean is(Screen screen) {
        return screen instanceof ScreenWrapper wrapper && wrapper.getGui() instanceof QuestScreen && ClientQuestFile.exists() && !ClientQuestFile.INSTANCE.canEdit();
    }

    static List<Journal.Chapter> read() {
        List<Journal.Chapter> found = new ArrayList<>();
        if (!ClientQuestFile.exists() || ClientQuestFile.INSTANCE.selfTeamData == null) return found;
        TeamData team = ClientQuestFile.INSTANCE.selfTeamData;
        UUID player = Minecraft.getInstance().player.getUUID();
        for (Chapter chapter : ClientQuestFile.INSTANCE.getVisibleChapters(team)) {
            List<Quest> quests = new ArrayList<>();
            for (Quest quest : chapter.getQuests()) if (quest.isVisible(team)) quests.add(quest);
            List<Step> steps = new ArrayList<>();
            for (Quest quest : quests) steps.add(step(quest, quests, team, player));
            if (!steps.isEmpty()) found.add(new Journal.Chapter(chapter.getTitle().getString(), steps));
        }
        return found;
    }

    private static Step step(Quest quest, List<Quest> all, TeamData team, UUID player) {
        List<Goal> goals = new ArrayList<>();
        Task tick = null;
        for (Task task : quest.getTasks()) {
            boolean done = team.isCompleted(task);
            String text = task.getTitle().getString();
            if (!done && task.getMaxProgress() > 1 && !task.hideProgressNumbers()) text += " (" + task.formatProgress(team, team.getProgress(task)) + " / " + task.formatMaxProgress() + ")";
            goals.add(new Goal(text, done));
            if (!done && task instanceof CheckmarkTask) tick = task;
        }
        List<Gift> gifts = new ArrayList<>();
        List<Reward> waiting = new ArrayList<>();
        for (Reward reward : quest.getRewards()) {
            ItemStack stack = reward instanceof ItemReward item ? item.getItem() : ItemStack.EMPTY;
            gifts.add(new Gift(stack, reward instanceof ItemReward item ? item.getCount() : 1, reward.getTitle()));
            if (!team.isRewardClaimed(player, reward)) waiting.add(reward);
        }
        boolean open = team.areDependenciesComplete(quest), done = team.isCompleted(quest);
        State state = done ? waiting.isEmpty() ? State.DONE : State.REWARD : open ? State.OPEN : State.LOCKED;
        String after = "";
        List<Integer> before = new ArrayList<>();
        for (QuestObject needed : quest.streamDependencies().toList()) {
            if (needed instanceof Quest other && all.contains(other)) before.add(all.indexOf(other));
            if (after.isEmpty() && !team.isCompleted(needed)) after = needed.getTitle().getString();
        }
        Runnable act = null;
        Task ticked = tick;
        if (state == State.REWARD) act = () -> waiting.forEach(reward -> new ClaimRewardMessage(reward.id, true).sendToServer());
        else if (state == State.OPEN && ticked != null) act = () -> new SubmitTaskMessage(ticked.id).sendToServer();
        Icon icon = quest.getIcon();
        return new Step(quest.id, quest.getTitle().getString(), (g, x, y) -> icon.draw(g, x, y, 16, 16), state, goals, quest.getDescription().stream().filter(line -> !line.getString().isBlank()).toList(),
                gifts, after, (float) quest.getX(), (float) quest.getY(), quest.getSize() > 1.2, act, before);
    }
}
