package studio.boloto.vatracolonies.mixin.client;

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
import studio.boloto.vatracolonies.citybook.CityStorage;
import studio.boloto.vatracolonies.menus.MenusConfig;

/** The button that saves a recipe lies on the recipe card. */
@Mixin({WindowCrafting.class, WindowFurnaceCrafting.class, WindowBrewingstandCrafting.class})
public abstract class CityTeachingMixin extends AbstractContainerScreen<AbstractContainerMenu> {
    private CityTeachingMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    // init
    @Inject(method = "m_7856_()V", at = @At("TAIL"), remap = false)
    private void vatra$onTheCard(CallbackInfo ci) {
        if (!MenusConfig.cityItems()) return;
        titleLabelY = inventoryLabelY = -10000; // the smelting and brewing ones have no labels of their own to take over
        int[] at = CityStorage.save(this);
        for (GuiEventListener child : children()) {
            if (!(child instanceof Button button) || child instanceof ImageButton) continue;
            button.setX(leftPos + at[0]);
            button.setY(topPos + at[1]);
            button.setWidth(at[2]);
            button.setHeight(at[3]);
            if (button.active) button.setMessage(Component.translatable("gui.vatracolonies.citybook.teach.save"));
        }
    }
}
