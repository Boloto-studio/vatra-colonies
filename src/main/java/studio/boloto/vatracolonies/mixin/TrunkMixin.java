package studio.boloto.vatracolonies.mixin;

import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.block.branch.TrunkShellBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Thick trunks get a little thinner with every block, which is a staircase to anything that can step up a whole block: a horse that
 * touched one shot up along it. To them each piece is as tall as a fence.
 */
@Mixin(value = {BranchBlock.class, TrunkShellBlock.class}, remap = false)
public abstract class TrunkMixin extends Block {
    private TrunkMixin(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = super.getCollisionShape(state, level, pos, context);
        if (shape.isEmpty() || !(context instanceof EntityCollisionContext known)) return shape;
        Entity entity = known.getEntity();
        if (entity == null || entity instanceof Player || entity.maxUpStep() < 1) return shape;
        AABB box = shape.bounds();
        return box.getXsize() <= 1 ? shape : Shapes.create(box.setMaxY(box.maxY + .5));
    }
}
