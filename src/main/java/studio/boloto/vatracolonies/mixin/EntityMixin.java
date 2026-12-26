package studio.boloto.vatracolonies.mixin;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Forest Path: bushes don't slow you down. Webs and powder snow still do. */
@Mixin(value = Entity.class, remap = false)
public class EntityMixin {
    @Inject(method = "m_7601_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$forestPath(BlockState state, Vec3 slow, CallbackInfo info) {
        if ((Object) this instanceof Player player && (state.getBlock() instanceof BushBlock || state.getBlock() instanceof LeavesBlock || state.is(BlockTags.LEAVES))
                && SkillAttributes.extra(player, SkillAttributes.FOREST_WALK) > 0) info.cancel();
    }
}
