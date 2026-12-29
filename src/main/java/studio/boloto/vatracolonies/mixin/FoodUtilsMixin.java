package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.citizenhandlers.ICitizenFoodHandler;
import com.minecolonies.api.inventory.InventoryCitizen;
import com.minecolonies.api.util.FoodUtils;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.citizens.Meals;

/** Which food a citizen takes out of its own pockets, see Meals. */
@Mixin(value = FoodUtils.class, remap = false)
public abstract class FoodUtilsMixin {
    /** Before house level 3 the same food again is fine. */
    @Redirect(method = "getBestFoodForCitizen", at = @At(value = "INVOKE", target = "Lcom/minecolonies/api/entity/citizen/citizenhandlers/ICitizenFoodHandler;getLastEaten()Lnet/minecraft/world/item/Item;"))
    private static Item vatra$again(ICitizenFoodHandler handler, InventoryCitizen pockets, ICitizenData citizen, Set<?> menu) {
        return vatra$home(citizen) < Meals.PICKY_FROM ? null : handler.getLastEaten();
    }

    /** After a run of plain food a proper dish of another mod is as welcome as one of MineColonies. */
    @Inject(method = "getBestFoodForCitizen", at = @At("RETURN"), cancellable = true)
    private static void vatra$proper(InventoryCitizen pockets, ICitizenData citizen, Set<?> menu, CallbackInfoReturnable<Integer> slot) {
        if (slot.getReturnValueI() >= 0 || menu != null) return;
        for (int i = 0; i < pockets.getSlots(); i++) {
            ItemStack food = pockets.getStackInSlot(i);
            if (FoodUtils.canEat(food, citizen.getHomeBuilding(), citizen.getWorkBuilding()) && Meals.proper(food.getItem()) && citizen.getCitizenFoodHandler().checkLastEaten(food.getItem()) < 0) {
                slot.setReturnValue(i);
                return;
            }
        }
    }

    private static int vatra$home(ICitizenData citizen) {
        return citizen.getHomeBuilding() == null ? 0 : citizen.getHomeBuilding().getBuildingLevel();
    }
}
