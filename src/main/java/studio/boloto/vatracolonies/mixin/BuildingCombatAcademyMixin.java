package studio.boloto.vatracolonies.mixin;

import com.minecolonies.core.colony.buildings.workerbuildings.BuildingCombatAcademy;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.plans.DummyStand;

/** Guards also train at real training dummies, not only at a pumpkin on a hay bale. */
@Mixin(value = BuildingCombatAcademy.class, remap = false)
public abstract class BuildingCombatAcademyMixin {
    @Shadow
    @Final
    private List<BlockPos> fightingPos;

    @Inject(method = "registerBlockPosition", at = @At("HEAD"))
    private void vatra$dummy(Block block, BlockPos pos, Level level, CallbackInfo ci) {
        if (block instanceof DummyStand && !fightingPos.contains(pos)) fightingPos.add(pos.immutable());
    }
}
