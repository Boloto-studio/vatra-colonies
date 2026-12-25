package studio.boloto.vatracolonies.mixin;

import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.entity.FallingTreeEntity;
import com.ferreusveritas.dynamictrees.util.BranchDestructionData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.skills.Skills;

import java.util.ArrayList;
import java.util.List;

/** Double Wood, Seed Pouch and experience for felling a tree. Only runs when someone chops it, not for machines. */
@Mixin(value = BranchBlock.class, remap = false)
public class BranchBlockMixin {
    private static final int XP_LOG = 180;

    @Redirect(method = "futureBreak", at = @At(value = "INVOKE", target = "Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity;dropTree(Lnet/minecraft/world/level/Level;Lcom/ferreusveritas/dynamictrees/util/BranchDestructionData;Ljava/util/List;Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity$DestroyType;)Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity;"))
    private FallingTreeEntity vatra$skills(Level level, BranchDestructionData tree, List<ItemStack> wood, FallingTreeEntity.DestroyType type,
                                           BlockState state, Level sameLevel, BlockPos pos, LivingEntity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) return FallingTreeEntity.dropTree(level, tree, wood, type);
        Skills.addExperience(player, Skills.HUTSUL, Math.round(tree.woodVolume.getVolume() * XP_LOG));
        List<ItemStack> drops = new ArrayList<>(wood);
        if (Skills.has(player, Skills.DOUBLE_WOOD)) wood.forEach(stack -> drops.add(stack.copy()));
        // a whole tree, not a twig
        if (Skills.has(player, Skills.SEED_POUCH) && tree.destroyedLeaves.length >= 20) {
            ItemStack seeds = tree.species.getSeedStack(1 + level.random.nextInt(2));
            if (!seeds.isEmpty()) drops.add(seeds);
        }
        return FallingTreeEntity.dropTree(level, tree, drops, type);
    }
}
