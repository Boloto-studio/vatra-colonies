package studio.boloto.vatracolonies.menu;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.VatraColonies;

/** Builds the menu scene anew after a resource reload, frees it when a world is joined, and has the test keys. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class MenuEvents {
    private MenuEvents() {}

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void reloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> MenuScene.resourcesReloaded());
        }
    }

    @SubscribeEvent
    public static void joined(ClientPlayerNetworkEvent.LoggingIn event) {
        MenuScene.close();
    }

    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof TitleScreen) || !MenuConfig.on(MenuConfig.testKeys) || event.getModifiers() != 0) return;
        String test = switch (event.getKeyCode()) {
            case GLFW.GLFW_KEY_W -> "walk";
            case GLFW.GLFW_KEY_L -> "look";
            case GLFW.GLFW_KEY_J -> "join";
            default -> null;
        };
        if (test == null) return;
        MenuScene.test(test);
        event.setCanceled(true);
    }
}
