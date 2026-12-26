package studio.boloto.vatracolonies.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/** How many items the player really took out of a furnace. Forge's own event gives the whole stack. */
@Mixin(value = FurnaceResultSlot.class, remap = false)
public class FurnaceResultSlotMixin {
    @Shadow @Final private Player f_39539_;
    @Shadow private int f_39540_;

    @Inject(method = "m_5845_", at = @At("HEAD"), remap = false)
    private void vatra$smelted(ItemStack stack, CallbackInfo info) {
        if (f_39539_ instanceof ServerPlayer player) MaisterEvents.smelted(player, stack, f_39540_);
    }
}
