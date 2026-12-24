package studio.boloto.vatracolonies.mixin;

import com.minecolonies.core.colony.buildingextensions.FarmField;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.SeasonPlan;
import studio.boloto.vatracolonies.SeasonalField;

/** Stores the season plan with the field, and sends it to players' menus. */
@Mixin(value = FarmField.class, remap = false)
public abstract class FarmFieldMixin implements SeasonalField {
    @Unique
    private static final String VATRA_PLAN = "vatraSeasonPlan";

    @Unique
    private SeasonPlan vatra$plan;

    @Override
    public SeasonPlan vatra$getPlan() {
        return vatra$plan;
    }

    @Override
    public void vatra$setPlan(SeasonPlan plan) {
        vatra$plan = plan;
    }

    @Inject(method = "serializeNBT()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void vatra$save(CallbackInfoReturnable<CompoundTag> cir) {
        if (vatra$plan != null) cir.getReturnValue().put(VATRA_PLAN, vatra$plan.save());
    }

    @Inject(method = "deserializeNBT(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void vatra$load(CompoundTag compound, CallbackInfo ci) {
        vatra$plan = compound.contains(VATRA_PLAN, Tag.TAG_COMPOUND) ? SeasonPlan.load(compound.getCompound(VATRA_PLAN)) : null;
    }

    @Inject(method = "serialize", at = @At("TAIL"))
    private void vatra$write(FriendlyByteBuf buf, CallbackInfo ci) {
        buf.writeBoolean(vatra$plan != null);
        if (vatra$plan != null) vatra$plan.write(buf);
    }

    @Inject(method = "deserialize", at = @At("TAIL"))
    private void vatra$read(FriendlyByteBuf buf, CallbackInfo ci) {
        vatra$plan = buf.readBoolean() ? SeasonPlan.read(buf) : null;
    }
}
