package studio.boloto.vatracolonies.story;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import noppes.npcs.api.handler.data.IQuestObjective;

/** Custom NPCs calls its goals "minecraft:zombie: 1/5" and "millFound"; this is how people would. */
public final class GoalNames {
    private GoalNames() {}

    /** The goal's name without how far it is. */
    public static String of(IQuestObjective goal) {
        String name = goal.getMCText().getString(), numbers = ": " + goal.getProgress() + "/" + goal.getMaxProgress();
        if (name.endsWith(numbers)) name = name.substring(0, name.length() - numbers.length());
        else for (String end : new String[] {"quest.found", "quest.notfound"}) {
            String word = Component.translatable(end).getString();
            if (goal.getMaxProgress() == 1 && name.length() > word.length() && name.endsWith(word)) {
                name = name.substring(0, name.length() - word.length());
                break;
            }
        }
        ResourceLocation id = name.indexOf(':') > 0 ? ResourceLocation.tryParse(name) : null;
        return id != null && ForgeRegistries.ENTITY_TYPES.containsKey(id) ? ForgeRegistries.ENTITY_TYPES.getValue(id).getDescription().getString() : name.strip();
    }
}
