package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.api.inventory.container.ContainerCrafting;
import com.minecolonies.core.client.gui.containers.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menus.ItemButton;
import studio.boloto.vatracolonies.menus.MenusConfig;

import java.util.List;

/** Wooden buttons beside the satchel in place of MineColonies' grey ones. They press the grey ones, which are no longer on the screen. */
@Mixin({WindowCrafting.class, WindowFurnaceCrafting.class, WindowBrewingstandCrafting.class})
public abstract class CityTeachingMixin extends AbstractContainerScreen<AbstractContainerMenu> {
    private CityTeachingMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    // init
    @Inject(method = "m_7856_()V", at = @At("TAIL"), remap = false)
    private void vatra$wooden(CallbackInfo ci) {
        if (!MenusConfig.cityItems()) return;
        titleLabelY = inventoryLabelY = -10000; // the smelting and brewing ones have no labels of their own to take over
        int x = leftPos - 4 - ItemButton.WIDTH, y = topPos + 91;
        for (GuiEventListener child : List.copyOf(children())) {
            if (!(child instanceof Button button)) continue;
            removeWidget(button);
            if (button instanceof ImageButton) { // shows the next thing that can be made of the same ingredients
                addRenderableWidget(new ItemButton(x, y + 24, Component.translatable("gui.vatracolonies.citybook.teach.other"), Component.translatable("gui.vatracolonies.citybook.teach.other.tip"),
                        button::onPress, mine -> mine.visible = menu instanceof ContainerCrafting crafting && crafting.canSwitchRecipes()));
            } else {
                boolean able = button.active;
                addRenderableWidget(new ItemButton(x, y, Component.translatable("gui.vatracolonies.citybook.teach." + (able ? "save" : "full")), able ? null : button.getMessage(),
                        button::onPress, mine -> mine.active = able));
            }
        }
    }
}
