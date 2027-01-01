package studio.boloto.vatracolonies.menus;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * A safety net for Macs. Without a graphics card, a Mac gets stuck for good in the first picture of a world with shaders on, while it prepares the one for the
 * player's hand. Other Macs should not, but that is not proven. So a note is left on disk until a world has drawn a few pictures; a start that finds the note
 * knows the last one never got that far, and turns the shaders off. The player can turn them on again in the settings.
 */
@Mod.EventBusSubscriber(modid = "vatracolonies", value = Dist.CLIENT)
public final class MacShaders {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int ENOUGH = 20;
    private static final Path NOTE = FMLPaths.GAMEDIR.get().resolve("vatra-shaders-starting.txt");
    private static boolean looked, tell, safe;
    private static int pictures;

    private MacShaders() {}

    private static boolean here() {
        return Util.getPlatform() == Util.OS.OSX && OtherMods.has("oculus");
    }

    @SubscribeEvent
    static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !here()) return;
        Minecraft game = Minecraft.getInstance();
        if (!looked && game.getOverlay() == null) {
            looked = true;
            if (Files.exists(NOTE)) {
                forget();
                if (OtherMods.shaders()) {
                    LOG.warn("The last start got stuck entering a world with shaders on, so they are off now");
                    OtherMods.shaders(false);
                    tell = true;
                }
            }
        }
        if (tell && game.player != null && game.screen == null) {
            tell = false;
            game.player.displayClientMessage(Component.translatable("vatracolonies.mac_shaders"), false);
        }
    }

    /** Before each picture. */
    @SubscribeEvent
    static void picture(TickEvent.RenderTickEvent event) {
        if (safe || event.phase != TickEvent.Phase.START || !looked || !here() || Minecraft.getInstance().level == null || !OtherMods.shaders()) return;
        if (pictures == 0) {
            try {
                Files.writeString(NOTE, "Vatra deletes this once a world has appeared with shaders on. If it is still here at the next start, shaders get turned off.\n");
            } catch (IOException e) {
                LOG.warn("Could not leave a note about the shaders", e);
            }
        }
        if (++pictures > ENOUGH) {
            safe = true;
            forget();
        }
    }

    private static void forget() {
        try {
            Files.deleteIfExists(NOTE);
        } catch (IOException e) {
            LOG.warn("Could not delete {}", NOTE, e);
        }
    }
}
