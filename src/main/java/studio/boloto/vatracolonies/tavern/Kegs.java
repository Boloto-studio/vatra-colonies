package studio.boloto.vatracolonies.tavern;

import lekavar.lma.drinkbeer.blockentities.BeerBarrelBlockEntity;
import lekavar.lma.drinkbeer.recipes.BrewingRecipe;
import lekavar.lma.drinkbeer.registries.RecipeRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Everything that touches the beer mod's kegs. Slots 0 to 3 hold ingredients, 4 the empty mugs, 5 the beer. */
final class Kegs {
    static final int MUGS = 4;
    static final int BEER = 5;
    private static final int TIME = 0;
    private static final int STATUS = 1;
    private static final int EMPTY = 0;
    private static final int BREWING = 1;
    private static final int DONE = 2;

    private Kegs() {}

    @SuppressWarnings("unchecked")
    static List<BrewingRecipe> recipes(Level level) {
        List<BrewingRecipe> all = new ArrayList<>(level.getRecipeManager().getAllRecipesFor((RecipeType<BrewingRecipe>) RecipeRegistry.RECIPE_TYPE_BREWING.get()));
        all.sort(Comparator.comparing(recipe -> recipe.getId().toString()));
        return all;
    }

    static ItemStack beer(BrewingRecipe recipe) {
        return recipe.getResultItemNoRegistryAccess();
    }

    /** The shynkar fetches water without needing a bucket. */
    static boolean isWater(Ingredient ingredient) {
        return ingredient.test(new ItemStack(Items.WATER_BUCKET));
    }

    /** Nobody, player or citizen, has put anything in. */
    static boolean isFree(BeerBarrelBlockEntity keg) {
        return keg.syncData.get(STATUS) == EMPTY && keg.getBrewingInventory().isEmpty();
    }

    static boolean isDone(BeerBarrelBlockEntity keg) {
        return keg.syncData.get(STATUS) == DONE && !keg.getBrewingInventory().getItem(BEER).isEmpty();
    }

    /** The beer that's in there, brewing or ready. */
    static ItemStack content(BeerBarrelBlockEntity keg) {
        return keg.syncData.get(STATUS) == EMPTY ? ItemStack.EMPTY : keg.getBrewingInventory().getItem(BEER);
    }

    /** Fills a free keg and starts it. {@code ingredients} has one item per ingredient of the recipe, in its order. */
    static boolean start(BeerBarrelBlockEntity keg, BrewingRecipe recipe, List<ItemStack> ingredients, ItemStack mugs, double timeFactor) {
        var inside = keg.getBrewingInventory();
        for (int i = 0; i < ingredients.size(); i++) inside.setItem(i, ingredients.get(i));
        inside.setItem(MUGS, mugs);
        keg.tickServer();
        if (keg.syncData.get(STATUS) != BREWING) {
            inside.clearContent();
            keg.markDirty();
            return false;
        }
        // The empty water bucket was never real. Milk buckets are, and stay in until the beer is collected.
        for (int i = 0; i < ingredients.size(); i++) if (isWater(recipe.getIngredients().get(i))) inside.setItem(i, ItemStack.EMPTY);
        keg.syncData.set(TIME, (int) (recipe.getBrewingTime() * timeFactor));
        keg.markDirty();
        return true;
    }

    /** Takes the beer and whatever was left in the other slots, such as a bucket. */
    static List<ItemStack> empty(BeerBarrelBlockEntity keg) {
        List<ItemStack> out = new ArrayList<>();
        var inside = keg.getBrewingInventory();
        for (int i = 0; i <= BEER; i++) {
            if (!inside.getItem(i).isEmpty()) out.add(inside.getItem(i).copy());
            inside.setItem(i, ItemStack.EMPTY);
        }
        keg.syncData.set(STATUS, EMPTY);
        keg.syncData.set(TIME, 0);
        keg.markDirty();
        return out;
    }
}
