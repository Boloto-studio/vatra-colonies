package studio.boloto.vatracolonies.mixin.flight;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.Flights;

/** tickRidden(Player, Vec3) turns these two to where the rider looks and lifts them by a fixed amount. In the air the flight model does both. */
@Pseudo
@Mixin(targets = {"com.github.alexthe666.iceandfire.entity.EntityHippogryph", "com.github.alexthe666.iceandfire.entity.EntityAmphithere"}, remap = false)
public abstract class SmallMountMixin {
    @Inject(method = "m_274498_(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$steer(Player rider, Vec3 way, CallbackInfo info) {
        if (Flights.ours((LivingEntity) (Object) this)) info.cancel();
    }
}
