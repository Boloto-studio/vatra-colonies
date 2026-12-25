package studio.boloto.vatracolonies.mixin;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.util.PlacementSettings;
import com.minecolonies.core.placementhandlers.main.SuppliesHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.supply.SupplyCrate;

/** MineColonies runs this advancement trigger only for a player's first supply camp or ship in a world. */
@Mixin(value = SuppliesHandler.class, remap = false)
public abstract class SuppliesHandlerMixin {
    @Inject(method = "handle", at = @At(value = "INVOKE",
            target = "Lcom/minecolonies/api/advancements/place_supply/PlaceSupplyTrigger;trigger(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private void vatra$giveCrate(Blueprint blueprint, String packName, String path, boolean clientPack, Level level,
                                 Player player, BlockPos pos, PlacementSettings settings, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) SupplyCrate.give(serverPlayer, packName);
    }
}
