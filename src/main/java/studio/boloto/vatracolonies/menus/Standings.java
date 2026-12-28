package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.controllers.FactionController;
import noppes.npcs.controllers.data.Faction;
import noppes.npcs.controllers.data.PlayerData;
import noppes.npcs.controllers.data.PlayerFactionData;
import studio.boloto.vatracolonies.menus.AllianceBook.Mood;
import studio.boloto.vatracolonies.menus.AllianceBook.Standing;

/** What Custom NPCs' factions think of the player. Only loaded when that mod is there. */
final class Standings {
    private Standings() {}

    /** The ones the player has met, as in that mod's own window. */
    static List<Standing> read(Player player) {
        List<Standing> all = new ArrayList<>();
        PlayerFactionData data = PlayerData.get(player).factionData;
        for (Object key : data.factionData.keySet()) {
            Faction faction = FactionController.instance.getFaction((Integer) key);
            if (faction == null || faction.hideFaction) continue;
            int points = (Integer) data.factionData.get(key), neutral = faction.neutralPoints, friendly = Math.max(neutral + 1, faction.friendlyPoints);
            Mood mood = points < faction.neutralPoints ? Mood.ENEMIES : points < faction.friendlyPoints ? Mood.NEUTRAL : Mood.FRIENDS;
            // each mood is a third of the bar; the last one is as long as the middle one
            float at = switch (mood) {
                case ENEMIES -> (float) points / Math.max(1, neutral) / 3;
                case NEUTRAL -> (1 + (float) (points - neutral) / (friendly - neutral)) / 3;
                case FRIENDS -> (2 + (float) (points - friendly) / (friendly - neutral)) / 3;
            };
            all.add(new Standing(faction.id, Component.translatable(faction.name).getString(), faction.color & 0xFFFFFF, mood, Math.max(0, Math.min(1, at))));
        }
        all.sort(Comparator.comparing(Standing::name));
        return all;
    }
}
