package studio.boloto.vatracolonies.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.skills.Skills;

/** Tools for Life: axes, pickaxes, shovels and hoes wear out half as fast. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
    // hurt(amount, random, player), by its name in the finished game
    @ModifyVariable(method = "m_220157_", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private int vatra$toolsForLife(int amount, int sameAmount, RandomSource random, ServerPlayer player) {
        if (amount <= 0 || player == null || !Skills.has(player, Skills.TOOLS_FOR_LIFE)) return amount;
        ItemStack tool = (ItemStack) (Object) this;
        if (!tool.is(ItemTags.AXES) && !tool.is(ItemTags.PICKAXES) && !tool.is(ItemTags.SHOVELS) && !tool.is(ItemTags.HOES)) return amount;
        return amount / 2 + (amount % 2 == 1 && random.nextBoolean() ? 1 : 0);
    }
}
