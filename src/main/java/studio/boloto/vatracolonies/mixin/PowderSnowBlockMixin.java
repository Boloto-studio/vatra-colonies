package studio.boloto.vatracolonies.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Snow Walker: you walk on powder snow. */
@Mixin(value = PowderSnowBlock.class, remap = false)
public class PowderSnowBlockMixin {
    @Inject(method = "m_154255_", at = @At("HEAD"), cancellable = true, remap = false)
    private static void vatra$snowWalker(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof Player player && SkillAttributes.extra(player, SkillAttributes.SNOW_WALK) > 0) result.setReturnValue(true);
    }
}
