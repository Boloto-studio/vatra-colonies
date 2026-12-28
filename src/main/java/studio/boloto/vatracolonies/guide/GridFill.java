package studio.boloto.vatracolonies.guide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.crafting.IShapedRecipe;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/** Works out which of the player's things go where in a crafting grid. The guide shows the result, the server does it again and moves them. */
public final class GridFill {
    /** The same thing from any number of slots. */
    private static final class Pile {
        final ItemStack sample;
        int count;

        Pile(ItemStack sample) {
            this.sample = sample;
        }
    }

    /**
     * What each ingredient gets.
     *
     * @param given   for each ingredient what goes there; empty where nothing belongs or nothing was found
     * @param missing the ingredients nothing was found for
     */
    record Plan(List<ItemStack> given, List<Integer> missing) {
        boolean works() {
            return missing.isEmpty();
        }
    }

    private GridFill() {}

    /** @param times how often the recipe is made; every place in the grid holds that many of one thing */
    static Plan plan(List<Ingredient> needs, Iterable<ItemStack> stock, int times) {
        List<Pile> piles = new ArrayList<>();
        for (ItemStack stack : stock) {
            if (stack.isEmpty()) continue;
            Pile pile = null;
            for (Pile each : piles) if (ItemStack.isSameItemSameTags(each.sample, stack)) pile = each;
            if (pile == null) piles.add(pile = new Pile(stack));
            pile.count += stack.getCount();
        }
        piles.sort((a, b) -> b.count - a.count);
        int[] of = new int[needs.size()], room = new int[piles.size()];
        Arrays.fill(of, -1);
        for (int p = 0; p < room.length; p++) room[p] = piles.get(p).sample.getMaxStackSize() < times ? 0 : piles.get(p).count / times;
        boolean[][] fits = new boolean[needs.size()][room.length];
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < of.length; i++) {
            if (needs.get(i).isEmpty()) continue;
            for (int p = 0; p < room.length; p++) fits[i][p] = room[p] > 0 && needs.get(i).test(piles.get(p).sample);
            if (!place(i, fits, of, room, new boolean[room.length])) missing.add(i);
        }
        List<ItemStack> given = new ArrayList<>();
        for (int p : of) given.add(p < 0 ? ItemStack.EMPTY : piles.get(p).sample.copyWithCount(times));
        return new Plan(given, missing);
    }

    /** Finds a pile for one ingredient, moving others to another pile where that helps. */
    private static boolean place(int i, boolean[][] fits, int[] of, int[] room, boolean[] seen) {
        for (int p = 0; p < room.length; p++) {
            if (!fits[i][p] || seen[p]) continue;
            seen[p] = true;
            int here = 0;
            for (int other : of) if (other == p) here++;
            boolean free = here < room[p];
            for (int j = 0; j < of.length && !free; j++) free = j != i && of[j] == p && place(j, fits, of, room, seen);
            if (!free) continue;
            of[i] = p;
            return true;
        }
        return false;
    }

    /** How often a recipe can be made at once, up to a full grid. */
    static int most(List<Ingredient> needs, Iterable<ItemStack> stock) {
        int low = 0, high = 64;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (plan(needs, stock, middle).works()) low = middle;
            else high = middle - 1;
        }
        return low;
    }

    static boolean fits(Recipe<?> recipe, int width, int height) {
        return recipe.canCraftInDimensions(width, height) && !recipe.getIngredients().isEmpty() && recipe.getIngredients().stream().anyMatch(i -> !i.isEmpty());
    }

    static int width(Recipe<?> recipe, int grid) {
        return recipe instanceof IShapedRecipe<?> shaped ? shaped.getRecipeWidth() : grid;
    }

    /** The grid's slots if this menu is for crafting, or an empty list. The first slot of these menus is the result. */
    static List<Slot> grid(net.minecraft.world.inventory.AbstractContainerMenu menu) {
        if (!(menu instanceof RecipeBookMenu<?> book) || book.getRecipeBookType() != RecipeBookType.CRAFTING || book.getResultSlotIndex() != 0) return List.of();
        int size = book.getGridWidth() * book.getGridHeight();
        return menu.slots.size() <= size ? List.of() : menu.slots.subList(1, size + 1);
    }

    /** On the server: the player asked for a recipe to be put into the open grid. */
    public static void fill(ServerPlayer player, ResourceLocation id, int times) {
        List<Slot> grid = grid(player.containerMenu);
        if (grid.isEmpty() || player.isSpectator() || !player.containerMenu.stillValid(player)) return;
        RecipeBookMenu<?> menu = (RecipeBookMenu<?>) player.containerMenu;
        if (!(player.level().getRecipeManager().byKey(id).orElse(null) instanceof CraftingRecipe recipe)) return;
        if (!fits(recipe, menu.getGridWidth(), menu.getGridHeight())) return;
        if (MaisterEvents.refuses(player, recipe.getResultItem(player.level().registryAccess()))) return;

        Inventory inventory = player.getInventory();
        List<ItemStack> stock = new ArrayList<>();
        for (Slot slot : grid) stock.add(slot.getItem());
        stock.addAll(inventory.items);
        List<Ingredient> needs = recipe.getIngredients();
        times = Math.min(Math.max(1, Math.min(64, times)), most(needs, stock));
        if (times < 1) return;
        Plan plan = plan(needs, stock, times);

        // the grid's own things are used first, then the inventory's
        List<ItemStack> left = new ArrayList<>();
        for (Slot slot : grid) left.add(slot.getItem().copy());
        int width = width(recipe, menu.getGridWidth());
        ItemStack[] placed = new ItemStack[grid.size()];
        Arrays.fill(placed, ItemStack.EMPTY);
        for (int i = 0; i < plan.given().size(); i++) {
            ItemStack wanted = plan.given().get(i);
            int place = i / width * menu.getGridWidth() + i % width;
            if (wanted.isEmpty() || place >= placed.length) continue;
            int still = take(left, wanted, wanted.getCount());
            still = take(inventory.items, wanted, still);
            placed[place] = wanted.copyWithCount(wanted.getCount() - still);
        }
        for (int k = 0; k < placed.length; k++) grid.get(k).set(ItemStack.EMPTY);
        for (ItemStack rest : left) if (!rest.isEmpty()) inventory.placeItemBackInInventory(rest);
        for (int k = 0; k < placed.length; k++) if (!placed[k].isEmpty()) grid.get(k).set(placed[k]);
        inventory.setChanged();
        menu.broadcastChanges();
    }

    private static int take(List<ItemStack> from, ItemStack wanted, int count) {
        for (ItemStack stack : from) {
            if (count <= 0) break;
            if (!ItemStack.isSameItemSameTags(stack, wanted)) continue;
            int now = Math.min(count, stack.getCount());
            stack.shrink(now);
            count -= now;
        }
        return count;
    }
}
