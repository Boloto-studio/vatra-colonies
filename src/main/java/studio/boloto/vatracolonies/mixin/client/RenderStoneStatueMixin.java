package studio.boloto.vatracolonies.mixin.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ice and Fire built a new pig model for every stone statue on every frame. That wasted time, and after 100 of them the animation mod gave up on pigs. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.client.render.entity.RenderStoneStatue", remap = false)
public class RenderStoneStatueMixin {
    @Unique
    private final Map<ModelLayerLocation, ModelPart> vatra$parts = new HashMap<>();

    // Context.bakeLayer(ModelLayerLocation)
    @Redirect(method = "render(Lcom/github/alexthe666/iceandfire/entity/EntityStoneStatue;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;m_174023_(Lnet/minecraft/client/model/geom/ModelLayerLocation;)Lnet/minecraft/client/model/geom/ModelPart;"), remap = false, require = 0)
    private ModelPart vatra$once(EntityRendererProvider.Context context, ModelLayerLocation layer) {
        return vatra$parts.computeIfAbsent(layer, context::bakeLayer);
    }
}
