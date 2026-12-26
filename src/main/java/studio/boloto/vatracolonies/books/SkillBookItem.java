package studio.boloto.vatracolonies.books;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import studio.boloto.vatracolonies.client.SkillBookScreen;

import java.util.List;

public class SkillBookItem extends Item {
    public final String id;
    public final ResourceLocation tree;

    SkillBookItem(String id, ResourceLocation tree) {
        super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
        this.id = id;
        this.tree = tree;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) SkillBookScreen.open(id);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("vatracolonies.book." + id + ".author").withStyle(ChatFormatting.GRAY));
        if (level == null || !level.isClientSide) return;
        boolean read = SkillBookScreen.READ.contains(id);
        lines.add(Component.translatable(read ? "vatracolonies.book.read" : "vatracolonies.book.unread",
                Component.translatable("vatracolonies.tree." + tree.getPath())).withStyle(read ? ChatFormatting.DARK_GRAY : ChatFormatting.GOLD));
    }
}
