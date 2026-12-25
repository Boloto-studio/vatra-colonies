package studio.boloto.vatracolonies.skills;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

/** Good Harvest and Coal Sack: changes what a block drops when a player with the skill breaks it. */
public class HarvestModifier extends LootModifier {
    public static final Codec<HarvestModifier> CODEC =
            RecordCodecBuilder.create(i -> codecStart(i).apply(i, HarvestModifier::new));

    public HarvestModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    public static boolean isRipeCrop(BlockState state) {
        if (!(state.getBlock() instanceof CropBlock) && !state.is(BlockTags.CROPS)) return false;
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && property.getName().equals("age")) {
                return state.getValue(age) == age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(-1);
            }
        }
        return false;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (state == null || entity == null) return loot;
        if (Skills.has(entity, Skills.GOOD_HARVEST) && isRipeCrop(state) && context.getRandom().nextBoolean()) {
            for (ItemStack stack : loot.toArray(new ItemStack[0])) loot.add(stack.copy());
        }
        if (Skills.has(entity, Skills.COAL_SACK) && state.is(Tags.Blocks.ORES_COAL)
                && loot.stream().anyMatch(s -> s.is(Items.COAL))) { // not with Silk Touch
            loot.add(new ItemStack(Items.COAL));
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
