package studio.boloto.vatracolonies.mixin;

import com.minecolonies.core.colony.buildings.workerbuildings.BuildingSchool;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pupils learn on wool carpets only. Our schools have Create's seats, so those count as places too. */
@Mixin(value = BuildingSchool.class, remap = false)
public abstract class BuildingSchoolMixin {
    @Shadow @Final private List<BlockPos> carpet;

    private static boolean vatra$seat(Object block) {
        if (!(block instanceof Block b)) return false;
        var id = ForgeRegistries.BLOCKS.getKey(b);
        return id != null && id.getNamespace().equals("create") && id.getPath().endsWith("_seat");
    }

    @Inject(method = "registerBlockPosition", at = @At("TAIL"))
    private void vatra$seats(Block block, BlockPos pos, Level world, CallbackInfo info) {
        if (vatra$seat(block) && !carpet.contains(pos)) carpet.add(pos.immutable());
    }

    @ModifyConstant(method = "getRandomPlaceToSit", constant = @Constant(classValue = WoolCarpetBlock.class))
    private boolean vatra$seatCounts(Object block, Class<?> wool) {
        return wool.isInstance(block) || vatra$seat(block);
    }
}
