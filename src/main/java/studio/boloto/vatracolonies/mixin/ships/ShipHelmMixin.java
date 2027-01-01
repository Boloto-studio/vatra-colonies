package studio.boloto.vatracolonies.mixin.ships;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.ships.Launch;

/** Eureka's helm: the water closes behind a ship that's launched. */
@Pseudo
@Mixin(targets = "org.valkyrienskies.eureka.blockentity.ShipHelmBlockEntity", remap = false)
public abstract class ShipHelmMixin {
    @Unique
    private Launch vatra$launch;

    @Inject(method = "assemble", at = @At("HEAD"), remap = false)
    private void vatra$before(Player player, CallbackInfo info) {
        BlockEntity helm = (BlockEntity) (Object) this;
        vatra$launch = helm.getLevel() instanceof ServerLevel level ? new Launch(level, helm.getBlockPos()) : null;
    }

    @Inject(method = "assemble", at = @At("RETURN"), remap = false)
    private void vatra$after(Player player, CallbackInfo info) {
        if (vatra$launch != null) vatra$launch.fill();
        vatra$launch = null;
    }
}
