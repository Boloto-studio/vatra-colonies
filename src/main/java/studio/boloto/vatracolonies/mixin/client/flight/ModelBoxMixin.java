package studio.boloto.vatracolonies.mixin.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.Cloth;

/** Citadel's model parts: the few that are wings in the wind draw themselves as cloth. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.citadel.client.model.AdvancedModelBox", remap = false)
public abstract class ModelBoxMixin implements Cloth.Part {
    @Unique
    private Cloth vatra$cloth;

    @Override
    public Cloth vatra$cloth() {
        return vatra$cloth;
    }

    @Override
    public void vatra$cloth(Cloth cloth) {
        vatra$cloth = cloth;
    }

    @Inject(method = "doRender(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$flutter(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha, CallbackInfo info) {
        if (vatra$cloth != null && vatra$cloth.draw(pose, out, light, overlay, red, green, blue, alpha)) info.cancel();
    }
}
