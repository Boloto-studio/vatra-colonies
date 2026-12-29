package studio.boloto.vatracolonies.citizens;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** Tells CitizenMoves when a citizen is drawn in a window and not in the world. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class CitizenWindows {
    private static final boolean CITIZENS = ModList.get().isLoaded("minecolonies");

    private CitizenWindows() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDraw(ScreenEvent.Render.Pre event) {
        if (CITIZENS) CitizenMoves.window = true;
    }

    /** At the start of a picture too: a window that failed or was cancelled never says it is done. */
    @SubscribeEvent
    public static void onPicture(TickEvent.RenderTickEvent event) {
        if (CITIZENS) CitizenMoves.window = false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrawn(ScreenEvent.Render.Post event) {
        if (CITIZENS) CitizenMoves.window = false;
    }
}
