package studio.boloto.vatracolonies.menus;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.body.BodyMenu;
import studio.boloto.vatracolonies.citybook.CityStorage;

/** A dead body's things: what was worn on a cloth, the bags beside it and the player's satchel below. */
public final class BodyScreen extends AbstractContainerScreen<BodyMenu> {
    private static final int MIDDLE = BodyMenu.BAGS_X + 88;

    private BodyScreen(BodyMenu menu, Inventory bag, Component title) {
        super(menu, bag, title);
        imageWidth = BodyMenu.BAGS_X + 176;
        imageHeight = 221;
    }

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void setUp(FMLClientSetupEvent event) {
            event.enqueueWork(() -> MenuScreens.register(BodyMenu.TYPE.get(), BodyScreen::new));
        }
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos + BodyMenu.BAGS_X - 4 - ItemButton.WIDTH, y = topPos + 146;
        if (menu.editable) addRenderableWidget(new ItemButton(x, y, Component.translatable("gui.vatracolonies.body.take_all"),
                Component.translatable("gui.vatracolonies.body.take_all.tip"), () -> press(BodyMenu.TAKE_ALL), button -> button.active = menu.hasItems()));
        addRenderableWidget(new ItemButton(x, menu.editable ? y + 24 : y, Component.empty(), null, () -> press(BodyMenu.NEXT_PAGE), button -> {
            button.visible = menu.pages() > 1;
            button.setMessage(Component.translatable("gui.vatracolonies.body.page", menu.page() + 1, menu.pages()));
        }));
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        CityStorage.body(g, leftPos, topPos);
    }

    /** The name on its small sign. Drawn with the screen's corner as the origin. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        String name = Art.shorten(menu.name.isBlank() ? title.getString() : menu.name, 130);
        int wide = Math.max(44, font.width(name) + 20);
        TextButton.board(g, MIDDLE - wide / 2, -1, wide);
        Art.centered(g, name, MIDDLE, 5, Art.CREAM, Art.SHADOW);
    }
}
