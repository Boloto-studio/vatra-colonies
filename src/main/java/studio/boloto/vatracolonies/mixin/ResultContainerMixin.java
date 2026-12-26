package studio.boloto.vatracolonies.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.RecipeHolder;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/**
 * Every crafting grid asks its result slot whether the player may use a recipe (the game does it for the
 * doLimitedCrafting rule). A recipe that needs a Maister skill is refused here.
 */
@Mixin(value = ResultContainer.class, remap = false)
public abstract class ResultContainerMixin implements RecipeHolder {
    @Unique
    private ServerPlayer vatra$crafter;

    @Override
    public boolean setRecipeUsed(Level level, ServerPlayer player, Recipe<?> recipe) {
        vatra$crafter = null;
        if (MaisterEvents.refuses(player, recipe.getResultItem(level.registryAccess()))) return false;
        if (!RecipeHolder.super.setRecipeUsed(level, player, recipe)) return false;
        if (!recipe.isSpecial()) vatra$crafter = player;
        return true;
    }

    @Inject(method = "m_6836_", at = @At("HEAD"), remap = false)
    private void vatra$improve(int slot, ItemStack made, CallbackInfo info) {
        ServerPlayer player = vatra$crafter;
        vatra$crafter = null;
        if (player != null && !made.isEmpty()) MaisterEvents.improve(player, made);
    }
}
