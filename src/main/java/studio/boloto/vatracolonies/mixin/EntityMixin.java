package studio.boloto.vatracolonies.mixin;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.skills.MolfarEvents;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Forest Path: bushes don't slow you down. Webs and powder snow still do. */
@Mixin(value = Entity.class, remap = false)
public class EntityMixin {
    @Inject(method = "m_7601_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$forestPath(BlockState state, Vec3 slow, CallbackInfo info) {
        if ((Object) this instanceof Player player && (state.getBlock() instanceof BushBlock || state.getBlock() instanceof LeavesBlock || state.is(BlockTags.LEAVES))
                && SkillAttributes.extra(player, SkillAttributes.FOREST_WALK) > 0) info.cancel();
        if ((Object) this instanceof Player player && (state.getBlock() instanceof WebBlock || state.getBlock() instanceof SweetBerryBushBlock)
                && SkillAttributes.extra(player, SkillAttributes.BAREFOOT) > 0) info.cancel();
    }

    /** Long Burn: enemies burn longer. */
    @ModifyConstant(method = "m_20254_", constant = @Constant(intValue = 20), remap = false)
    private int vatra$longBurn(int ticksPerSecond) {
        return MolfarEvents.burn((Entity) (Object) this, ticksPerSecond);
    }
}
