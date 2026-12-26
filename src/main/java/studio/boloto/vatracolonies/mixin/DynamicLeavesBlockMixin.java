package studio.boloto.vatracolonies.mixin;

import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Forest Path: the leaves of growing trees don't slow you down either. They still break your fall. */
@Mixin(value = DynamicLeavesBlock.class, remap = false)
public class DynamicLeavesBlockMixin {
    @Unique
    private static final ThreadLocal<Vec3> vatra$before = new ThreadLocal<>();

    @Inject(method = "m_7892_", at = @At("HEAD"), remap = false)
    private void vatra$remember(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo info) {
        vatra$before.set(entity instanceof Player player && SkillAttributes.extra(player, SkillAttributes.FOREST_WALK) > 0 ? entity.getDeltaMovement() : null);
    }

    @Inject(method = "m_7892_", at = @At("RETURN"), remap = false)
    private void vatra$forestPath(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo info) {
        Vec3 before = vatra$before.get();
        if (before != null) entity.setDeltaMovement(before.x, entity.getDeltaMovement().y, before.z);
    }
}
