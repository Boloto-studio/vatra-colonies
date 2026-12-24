package studio.boloto.vatracolonies.warehouse;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds what can be packed by reading the crafting recipes: 9 (or 4) of an item that make one block, where that block turns back
 * into the same 9 (or 4). Anything that can't be undone is left out.
 */
public final class PackingRecipes {
    /** {@code count} loose items make one packed item, and back. */
    public record Pack(Item loose, int count, Item packed) {}

    private static volatile PackingRecipes server;
    private static volatile PackingRecipes client;

    /** How each item gets packed. */
    public final Map<Item, Pack> pack = new LinkedHashMap<>();
    /** Every packed form an item can be taken out of. */
    public final Map<Item, List<Pack>> unpack = new HashMap<>();

    public static PackingRecipes of(Level level) {
        PackingRecipes known = level.isClientSide ? client : server;
        if (known == null) {
            known = new PackingRecipes(level);
            if (level.isClientSide) client = known;
            else server = known;
        }
        return known;
    }

    /** Recipes or tags were reloaded. */
    public static void forget() {
        server = null;
        client = null;
    }

    private PackingRecipes(Level level) {
        List<Pack> undo = new ArrayList<>();
        List<CraftingRecipe> squares = new ArrayList<>();
        for (CraftingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (recipe.isSpecial()) continue;
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (result.isEmpty() || result.hasTag()) continue;
            List<Ingredient> ingredients = recipe.getIngredients().stream().filter(i -> !i.isEmpty()).toList();
            if (ingredients.size() == 1 && isSquare(result.getCount())) {
                for (ItemStack from : ingredients.get(0).getItems()) {
                    if (!from.hasTag() && isPlain(from.getItem()) && isPlain(result.getItem())) {
                        undo.add(new Pack(result.getItem(), result.getCount(), from.getItem()));
                    }
                }
            } else if (isSquare(ingredients.size()) && result.getCount() == 1) {
                squares.add(recipe);
            }
        }

        for (Pack pack : undo) {
            ItemStack loose = new ItemStack(pack.loose());
            boolean reversible = pack.loose() != pack.packed() && squares.stream().anyMatch(recipe -> {
                List<Ingredient> ingredients = recipe.getIngredients().stream().filter(i -> !i.isEmpty()).toList();
                return ingredients.size() == pack.count() && recipe.getResultItem(level.registryAccess()).is(pack.packed())
                        && ingredients.stream().allMatch(i -> i.test(loose));
            });
            List<Pack> known = unpack.computeIfAbsent(pack.loose(), i -> new ArrayList<>());
            if (reversible && !known.contains(pack)) known.add(pack);
        }
        unpack.values().removeIf(List::isEmpty);
        unpack.values().forEach(options -> options.sort(Comparator.<Pack>comparingInt(PackingRecipes::rank)
                .thenComparing(p -> BuiltInRegistries.ITEM.getKey(p.packed()).toString())));
        unpack.entrySet().stream().sorted(Comparator.comparing(e -> BuiltInRegistries.ITEM.getKey(e.getKey()).toString()))
                .forEach(e -> pack.put(e.getKey(), e.getValue().get(0)));
    }

    private static boolean isSquare(int count) {
        return count == 9 || count == 4;
    }

    private static boolean isPlain(Item item) {
        return !item.hasCraftingRemainingItem() && !item.canBeDepleted();
    }

    /** Several mods may pack the same item: prefer vanilla, then the item's own mod, then Farmer's Delight. */
    private static int rank(Pack pack) {
        String packed = BuiltInRegistries.ITEM.getKey(pack.packed()).getNamespace();
        if (packed.equals("minecraft")) return 0;
        if (packed.equals(BuiltInRegistries.ITEM.getKey(pack.loose()).getNamespace())) return 1;
        return packed.equals("farmersdelight") ? 2 : 3;
    }
}
