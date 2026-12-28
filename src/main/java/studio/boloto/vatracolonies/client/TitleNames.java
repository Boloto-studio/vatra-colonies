package studio.boloto.vatracolonies.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.skills.Titles;

/** The server only sends titles with the player list, so copy them from there to the names above heads. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class TitleNames {
    private static Network.TitleList own = new Network.TitleList(List.of(), Titles.NONE, "");

    private TitleNames() {}

    /** What this player has earned and shows, as the server last said. */
    public static Network.TitleList own() {
        return own;
    }

    public static void received(Network.TitleList list) {
        own = list;
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        own = new Network.TitleList(List.of(), Titles.NONE, "");
    }

    @SubscribeEvent
    public static void onName(PlayerEvent.NameFormat event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player) || Minecraft.getInstance().getConnection() == null) return;
        PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(player.getUUID());
        if (info == null || info.getTabListDisplayName() == null) return;
        for (Component part : info.getTabListDisplayName().getSiblings()) {
            if (Titles.MARK.equals(part.getStyle().getInsertion())) event.setDisplayname(event.getDisplayname().copy().append(part));
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft game = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && game.level != null && game.level.getGameTime() % 40 == 0) {
            game.level.players().forEach(AbstractClientPlayer::refreshDisplayName);
        }
    }
}
