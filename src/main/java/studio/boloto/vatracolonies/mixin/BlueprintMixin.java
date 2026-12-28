package studio.boloto.vatracolonies.mixin;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.world.PlainShapes;

/** Building plans use the ordinary slab, stairs, wall or fence too, or builders would ask for one nobody can make. */
@Mixin(value = Blueprint.class, remap = false)
public abstract class BlueprintMixin {
    @Shadow private List<BlockState> palette;
    @Shadow private short[][][] structure;
    @Shadow private CompoundTag[][][] tileEntities;

    @Shadow public abstract void addBlockState(BlockPos pos, BlockState state);

    @Inject(method = "<init>(SSSSLjava/util/List;[[[S[Lnet/minecraft/nbt/CompoundTag;Ljava/util/List;)V", at = @At("TAIL"), remap = false)
    private void vatra$ordinaryBlocks(short sizeX, short sizeY, short sizeZ, short count, List<BlockState> palette, short[][][] structure,
                                      CompoundTag[] blockEntities, List<String> mods, CallbackInfo info) {
        for (CompoundTag entity : blockEntities) {
            if (entity == null || !entity.contains("textureData")) continue;
            int x = entity.getShort("x"), y = entity.getShort("y"), z = entity.getShort("z");
            int index = this.structure[y][z][x] & 0xFFFF;
            BlockState plain = index < this.palette.size() ? PlainShapes.state(this.palette.get(index), entity) : null;
            if (plain == null) continue;
            this.tileEntities[y][z][x] = null;
            addBlockState(new BlockPos(x, y, z), plain);
        }
    }
}
