package studio.boloto.vatracolonies.menus;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** FTB Library's buttons in the corner of the inventory (quests, teams, weather, time) only show in creative mode, for testing. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class FtbCorner {
    private FtbCorner() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void opened(ScreenEvent.Init.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isCreative()) return;
        for (GuiEventListener each : List.copyOf(event.getListenersList())) {
            if (each.getClass().getName().equals("dev.ftb.mods.ftblibrary.sidebar.SidebarGroupGuiButton")) event.removeListener(each);
        }
    }
}
