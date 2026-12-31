package studio.boloto.vatracolonies.mixin.flight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.Flights;
import studio.boloto.vatracolonies.flight.FlyingBody;

/** Ice and Fire's three flying mounts, see flight/Flights. */
@Pseudo
@Mixin(targets = {"com.github.alexthe666.iceandfire.entity.EntityDragonBase", "com.github.alexthe666.iceandfire.entity.EntityHippogryph",
        "com.github.alexthe666.iceandfire.entity.EntityAmphithere"}, remap = false)
public abstract class FlyingMountMixin implements FlyingBody {
    @Unique
    private Flight vatra$flight;

    @Override
    public Flight vatra$flight() {
        if (vatra$flight == null) vatra$flight = new Flight();
        return vatra$flight;
    }

    // travel(Vec3)
    @Inject(method = "m_7023_(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$fly(Vec3 way, CallbackInfo info) {
        if (Flights.travel((LivingEntity) (Object) this)) info.cancel();
    }

    // tick()
    @Inject(method = "m_8119_()V", at = @At("HEAD"), remap = false)
    private void vatra$before(CallbackInfo info) {
        Flights.before((LivingEntity) (Object) this);
    }

    @Inject(method = "m_8119_()V", at = @At("RETURN"), remap = false)
    private void vatra$after(CallbackInfo info) {
        Flights.after((LivingEntity) (Object) this);
    }

    // positionRider(Entity, MoveFunction): passenger.getYRot()
    @Redirect(method = "m_19956_(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;m_146908_()F", remap = false), remap = false)
    private float vatra$yaw(Entity rider) {
        return Flights.yaw((LivingEntity) (Object) this, rider.getYRot());
    }

    @Inject(method = "m_19956_(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V", at = @At("RETURN"), remap = false)
    private void vatra$neck(Entity rider, Entity.MoveFunction move, CallbackInfo info) {
        Flights.neck((LivingEntity) (Object) this);
        Flights.seat((LivingEntity) (Object) this, rider);
    }
}
