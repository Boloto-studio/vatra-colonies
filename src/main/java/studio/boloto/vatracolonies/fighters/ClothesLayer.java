package studio.boloto.vatracolonies.fighters;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.util.ArrayList;
import java.util.List;

/**
 * Clothes that a creature's own renderer paints over the whole body, moved onto Epic Fight's body. The original layer is asked
 * to draw into nothing, only to learn which pictures it uses, so its own rules (biome, faction, companion) keep working.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
final class ClothesLayer extends PatchedLayer {
    private final BufferBuilder nothing = new BufferBuilder(256 * 1024);

    @Override
    protected void renderLayer(LivingEntityPatch patch, LivingEntity entity, RenderLayer original, PoseStack stack, MultiBufferSource buffers, int light,
                               OpenMatrix4f[] poses, float bob, float yaw, float pitch, float part) {
        List<RenderType> pictures = new ArrayList<>();
        original.render(stack, type -> {
            if (!nothing.building()) nothing.begin(type.mode(), type.format());
            pictures.add(type);
            return nothing;
        }, light, entity, 0, 0, part, bob, yaw, pitch);
        if (nothing.building()) nothing.discard();
        for (RenderType picture : pictures) {
            Meshes.BIPED.draw(stack, buffers, picture, light, 1, 1, 1, 1, LivingEntityRenderer.getOverlayCoords(entity, 0), patch.getArmature(), poses);
        }
    }
}
