package studio.boloto.vatracolonies.mixin;

import com.ldtteam.structurize.util.BlockUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** A door somebody has just opened still counts as the door in the plan. Otherwise a builder who walks through a door before its upper half was
 *  checked takes that half out, the whole door breaks, and nothing puts it back. */
@Mixin(value = BlockUtils.class, remap = false)
public class BuilderDoorMixin {
    @ModifyVariable(method = "areBlockStatesEqual(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Ljava/util/function/Predicate;ZLjava/util/function/BiPredicate;Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/block/entity/BlockEntity;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
    private static BlockState vatra$openDoor(BlockState world, BlockState plan, BlockState same, Predicate<?> replace, boolean fancy, BiPredicate<?, ?> rule, CompoundTag data, BlockEntity entity) {
        if (world == null || plan == null || world.getBlock() != plan.getBlock() || !(world.getBlock() instanceof DoorBlock)) return world;
        return world.setValue(DoorBlock.OPEN, plan.getValue(DoorBlock.OPEN)).setValue(DoorBlock.POWERED, plan.getValue(DoorBlock.POWERED));
    }
}
