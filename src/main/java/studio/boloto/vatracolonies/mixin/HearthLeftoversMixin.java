package studio.boloto.vatracolonies.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When a building is placed over another one, a hearth can stand for a moment with the data of the block that was there before. Cold Sweat takes any
 * data for its own and the game crashed. Without the leftovers the game makes the right data by itself.
 */
@Pseudo
@Mixin(targets = {"com.momosoftworks.coldsweat.common.block.HearthBottomBlock", "com.momosoftworks.coldsweat.common.block.BoilerBlock", "com.momosoftworks.coldsweat.common.block.IceboxBlock"}, remap = false)
public abstract class HearthLeftoversMixin {
    @Inject(method = "m_6861_", at = @At("HEAD"), require = 0)
    private void vatra$leftovers(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving, CallbackInfo info) {
        BlockEntity data = level.getBlockEntity(pos);
        if (data != null && !data.getType().isValid(state)) level.removeBlockEntity(pos);
    }
}
