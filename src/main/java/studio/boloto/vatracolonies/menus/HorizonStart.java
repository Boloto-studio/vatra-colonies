package studio.boloto.vatracolonies.menus;

import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Two faults of Distant Horizons when the game starts. Shaders are told whether there is a horizon when they are read, and on some computers that is just before
 * Distant Horizons is ready: in a world they then fail and turn themselves off. They are read again here once it is. And on Macs it stops drawing altogether over
 * clouds and light beams it can't draw there, unless those are off.
 */
@Mod.EventBusSubscriber(modid = "vatracolonies", value = Dist.CLIENT)
public final class HorizonStart {
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile boolean tooEarly;
    private static boolean done;

    private HorizonStart() {}

    /** The shaders asked for the horizon and were told there is none. */
    public static void asked(boolean there) {
        if (!there && !done && !OtherMods.horizonReady()) tooEarly = true;
    }

    @SubscribeEvent
    static void tick(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        if (!OtherMods.has("distanthorizons")) {
            done = true;
            return;
        }
        if (!OtherMods.horizonReady()) return;
        if (tooEarly && OtherMods.has("oculus") && OtherMods.horizonOn()) {
            if (!OtherMods.shadersSeeHorizon()) return; // it is about to tell them
            LOG.info("The shaders were read before Distant Horizons was ready, reading them again");
            OtherMods.readShadersAgain();
        }
        done = true;
        if (Util.getPlatform() == Util.OS.OSX) OtherMods.horizonTry("GenericRendering/enableGenericRendering/false");
    }
}
