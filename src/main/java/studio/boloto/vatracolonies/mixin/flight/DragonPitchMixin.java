package studio.boloto.vatracolonies.mixin.flight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.flight.Flights;

/** Only dragons also take their rider's look up and down. positionRider(Entity, MoveFunction): passenger.getXRot() */
@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.entity.EntityDragonBase", remap = false)
public abstract class DragonPitchMixin {
    @Redirect(method = "m_19956_(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;m_146909_()F", remap = false), remap = false)
    private float vatra$pitch(Entity rider) {
        return Flights.pitch((LivingEntity) (Object) this, rider.getXRot());
    }
}
