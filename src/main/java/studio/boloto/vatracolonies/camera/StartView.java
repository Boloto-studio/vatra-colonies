package studio.boloto.vatracolonies.camera;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** The view a world starts in; the game itself forgets it when it closes. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class StartView {
    private StartView() {}

    @SubscribeEvent
    public static void joined(ClientPlayerNetworkEvent.LoggingIn event) {
        if (CameraConfig.on(CameraConfig.startBehind)) Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    /** The view in the settings: from now on, and for the next worlds. */
    public static void set(boolean behind) {
        CameraConfig.startBehind.set(behind);
        CameraConfig.startBehind.save();
        Minecraft.getInstance().options.setCameraType(behind ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }
}
