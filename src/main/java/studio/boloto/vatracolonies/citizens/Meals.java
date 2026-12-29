package studio.boloto.vatracolonies.citizens;

import com.minecolonies.api.items.IMinecoloniesFoodItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * What citizens think of their food. MineColonies only counts its own dishes as good food and turned down everything else once ten meals had none,
 * even for people without a home. Here nobody is picky before house level 3, and from then on a cooked meal of any mod is a proper dish.
 */
public final class Meals {
    /** From this house level on citizens want variety and proper dishes, which is also where MineColonies' own demands begin. */
    public static final int PICKY_FROM = 3;
    /** A proper dish fills at least this much of the 20 points of the hunger bar. */
    private static final int FILLS = 8;
    /** Filling, but nobody cooked a meal: plain roasts and the like. */
    private static final TagKey<Item> PLAIN = TagKey.create(Registries.ITEM, new ResourceLocation(VatraColonies.MOD_ID, "plain_food"));

    private Meals() {}

    @SuppressWarnings("deprecation")
    public static boolean proper(Item item) {
        if (item instanceof IMinecoloniesFoodItem) return true;
        FoodProperties food = item.getFoodProperties(new ItemStack(item), null);
        return food != null && food.getNutrition() >= FILLS && !item.builtInRegistryHolder().is(PLAIN);
    }
}
