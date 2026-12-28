package studio.boloto.vatracolonies.guide;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/**
 * Every item in the pack, sorted into the book's ten groups. Made from what JEI knows, so recipes changed by KubeJS count. It takes a second or
 * two, which is spread over many frames.
 */
final class GuideIndex {
    private static final Logger LOG = LogUtils.getLogger();

    /** One item. */
    static final class Thing {
        final ItemStack stack;
        final String name, lower;
        final Group group;
        /** Whether there is a recipe for it. */
        final boolean made;
        /** Whether the player has everything for it on them. */
        boolean can;
        @Nullable
        Entry entry;

        Thing(ItemStack stack, Group group, boolean made) {
            this.stack = stack;
            this.name = stack.getHoverName().getString();
            this.lower = name.toLowerCase(Locale.ROOT);
            this.group = group;
            this.made = made;
        }
    }

    /** One place in the book: the same thing from any material, wood or colour. */
    static final class Entry {
        final Group group;
        String name;
        final List<Thing> things = new ArrayList<>();
        boolean can;

        Entry(Group group, String name) {
            this.group = group;
            this.name = name;
        }

        /** The one to show: one the player can make, or else the iron one. */
        Thing shown() {
            for (Thing thing : things) if (thing.can) return thing;
            for (Thing thing : things) if (thing.name.startsWith("Iron ")) return thing;
            return things.get(0);
        }
    }

    /** A recipe for the crafting table. */
    record Craft(CraftingRecipe recipe, Thing makes) {}

    private static final Pattern MATERIAL = Pattern.compile("^(Wooden|Stone|Copper|Tin|Bronze|Silver|Iron|Golden|Steel|Diamond|Netherite|Flint|Black Steel|Dragon Bone|(Fire|Ice|Lightning) Dragonsteel"
            + "|(Flamed|Iced|Lightning) Dragon Bone|(Desert|Jungle) Myrmex (Chitin|Stinger)|(Forest|Frost|Mountain) Troll Leather|(Red|Tan|White) Death Worm Chitin|Leather|Chainmail|Cursium|Ignitium|Cardboard"
            + "|(Light )?(Blue|Gray)|White|Orange|Magenta|Yellow|Lime|Pink|Cyan|Purple|Brown|Green|Red|Black|(Dark )?Oak|Spruce|Birch|Jungle|Acacia|Mangrove|Cherry|Bamboo|Crimson|Warped"
            + "|Fir|Redwood|Mahogany|Jacaranda|Palm|Willow|Dead|Magic|Umbran|Hellbark|Lapidified Jungle|Azalea|Glow Shroom|Ether|Pewen|Thornwood|Pine|Maple|Empyreal"
            + "|Polished Cut \\w+|Cut \\w+|Small \\w+ Brick|\\w+ Brick|Andesite|Granite|Diorite|Calcite|Tuff|Deepslate|Limestone|Dripstone|Scoria|Scorchia|Veridium|Asurine|Crimsite|Ochrum) (?=\\w)");
    private static final List<String> RANK = List.of("Wooden", "Stone", "Flint", "Copper", "Tin", "Bronze", "Silver", "Iron", "Golden", "Steel", "Black", "Diamond", "Netherite");
    /** Pages of JEI that don't tell how something is made. */
    private static final Set<String> NOT_MAKING = Set.of("jei:information", "minecraft:fuel", "jei:fuel", "minecraft:compostable", "minecraft:anvil", "minecraft:grindstone", "jei:tag_recipes/item", "jei:tag_recipes/block");
    private static final Pattern NOT_LISTED = Pattern.compile("spawn_egg|^minecraft:(barrier|light|bedrock|command_block|chain_command_block|repeating_command_block|structure_block|structure_void|jigsaw|debug_stick|knowledge_book)$|creative_");

    @Nullable
    private static GuideIndex current;

    @Nullable
    static GuideIndex current() {
        return current;
    }

    static void start(IJeiRuntime runtime) {
        current = new GuideIndex(runtime);
    }

    static void stop() {
        current = null;
    }

    final IJeiRuntime runtime;
    private final List<ItemStack> all;
    private final Map<Item, List<Thing>> byItem = new HashMap<>();
    private final Map<String, Entry> entries = new HashMap<>();
    private final Map<Item, Entry> byKind = new HashMap<>();
    private final List<Entry> sorted = new ArrayList<>();
    private final boolean english = Minecraft.getInstance().getLanguageManager().getSelected().startsWith("en_");
    /** Recipes by one of the things they need, the one with the fewest choices. */
    private final Map<Item, List<Craft>> crafts = new HashMap<>();
    private Iterator<CraftingRecipe> recipes;
    private int next, problems;
    private long spent;
    private boolean ready;

    private int seenStock, seenLocks = -1;
    private boolean checked;

    private GuideIndex(IJeiRuntime runtime) {
        this.runtime = runtime;
        all = new ArrayList<>(runtime.getIngredientManager().getAllItemStacks());
    }

    boolean ready() {
        return ready;
    }

    /** From 0 to 1. */
    float progress() {
        return ready ? 1 : all.isEmpty() ? 0 : .95f * next / all.size();
    }

    List<Entry> entries() {
        return sorted;
    }

    IFocus<ItemStack> focus(RecipeIngredientRole role, ItemStack stack) {
        return runtime.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack);
    }

    static boolean making(IRecipeCategory<?> category) {
        return !NOT_MAKING.contains(category.getRecipeType().getUid().toString());
    }

    /** Works on the list for a moment. */
    void work(long nanos) {
        if (ready) return;
        long from = System.nanoTime();
        while (!ready && System.nanoTime() - from < nanos) step();
        spent += System.nanoTime() - from;
        if (ready) LOG.info("The crafting guide has {} entries for {} items, {} of them with problems; took {} ms, spread out", sorted.size(), all.size(), problems, spent / 1_000_000);
    }

    private void step() {
        if (next < all.size()) {
            ItemStack stack = all.get(next++);
            try {
                add(stack);
            } catch (RuntimeException | LinkageError e) {
                if (problems++ == 0) LOG.warn("The crafting guide leaves out {}", ForgeRegistries.ITEMS.getKey(stack.getItem()), e);
            }
            return;
        }
        if (recipes == null) recipes = runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).get().toList().iterator();
        if (recipes.hasNext()) {
            CraftingRecipe recipe = recipes.next();
            try {
                add(recipe);
            } catch (RuntimeException | LinkageError e) {
                if (problems++ == 0) LOG.warn("The crafting guide leaves out {}", recipe.getId(), e);
            }
            return;
        }
        sorted.addAll(entries.values());
        for (Entry entry : sorted) {
            entry.things.sort(Comparator.comparingInt((Thing thing) -> rank(thing.name)));
            if (entry.things.size() == 1) entry.name = entry.things.get(0).name;
        }
        sorted.sort(Comparator.comparing((Entry entry) -> entry.name, String.CASE_INSENSITIVE_ORDER));
        ready = true;
    }

    private static int rank(String name) {
        int at = RANK.indexOf(name.split(" ")[0]);
        return at < 0 ? RANK.size() : at;
    }

    private void add(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || NOT_LISTED.matcher(id.toString()).find()) return;
        if (!runtime.getIngredientVisibility().isIngredientVisible(VanillaTypes.ITEM_STACK, stack)) return;
        boolean made = runtime.getRecipeManager().createRecipeCategoryLookup().limitFocus(List.of(focus(RecipeIngredientRole.OUTPUT, stack))).get().anyMatch(GuideIndex::making);
        Thing thing = new Thing(stack.copyWithCount(1), Group.of(stack, id), made);
        List<Thing> same = byItem.computeIfAbsent(stack.getItem(), item -> new ArrayList<>());
        same.add(thing);
        // found things clutter the rest of the book, but a player wants to know every weapon there is
        if (!made && !thing.group.showsFound) return;
        Entry entry = byKind.get(stack.getItem());
        if (entry == null) {
            String path = id.getPath(), base = english ? MATERIAL.matcher(thing.name).replaceFirst("") : path.replaceFirst("^(wooden|stone|copper|tin|bronze|silver|iron|golden|steel|diamond|netherite|flint|leather|chainmail"
                    + "|white|orange|magenta|(light_)?(blue|gray)|yellow|lime|pink|cyan|purple|brown|green|red|black|(dark_)?oak|spruce|birch|jungle|acacia|mangrove|cherry|bamboo|crimson|warped)_", "");
            entry = entries.computeIfAbsent(thing.group + "|" + base, key -> new Entry(thing.group, english ? base : thing.name));
            byKind.put(stack.getItem(), entry);
        }
        thing.entry = entry;
        entry.things.add(thing);
    }

    private void add(CraftingRecipe recipe) {
        ItemStack out = recipe.getResultItem(registries());
        if (out.isEmpty() || recipe.getIngredients().isEmpty()) return;
        Thing makes = find(out);
        Ingredient rarest = null;
        for (Ingredient each : recipe.getIngredients()) {
            if (each.isEmpty()) continue;
            if (each.getItems().length == 0) return;
            if (rarest == null || each.getItems().length < rarest.getItems().length) rarest = each;
        }
        if (rarest == null) return;
        Craft craft = new Craft(recipe, makes);
        Set<Item> once = new HashSet<>();
        for (ItemStack stack : rarest.getItems()) if (once.add(stack.getItem())) crafts.computeIfAbsent(stack.getItem(), item -> new ArrayList<>()).add(craft);
    }

    static RegistryAccess registries() {
        var level = Minecraft.getInstance().level;
        return level == null ? RegistryAccess.EMPTY : level.registryAccess();
    }

    /** The page for any stack, also for things the book doesn't list. */
    Thing find(ItemStack stack) {
        List<Thing> same = byItem.get(stack.getItem());
        if (same != null) {
            for (Thing thing : same) if (ItemStack.isSameItemSameTags(thing.stack, stack)) return thing;
            if (!stack.hasTag() || same.size() == 1) return same.get(0);
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return new Thing(stack.copyWithCount(1), Group.of(stack, id), true);
    }

    /**
     * Finds out again what the player can make, if anything changed since the last time.
     *
     * @return whether anything did
     */
    boolean check(Collection<ItemStack> stock, int width, int height) {
        int now = width * 31 + height;
        for (ItemStack stack : stock) if (!stack.isEmpty()) now = now * 31 + stack.getItem().hashCode() * 7 + stack.getCount() + (stack.getTag() == null ? 0 : stack.getTag().hashCode());
        if (!ready || checked && now == seenStock && Locks.changes() == seenLocks) return false;
        checked = true;
        seenStock = now;
        seenLocks = Locks.changes();
        for (Entry entry : sorted) {
            entry.can = false;
            for (Thing thing : entry.things) thing.can = false;
        }
        Set<Item> kinds = new HashSet<>();
        for (ItemStack stack : stock) {
            if (stack.isEmpty() || !kinds.add(stack.getItem())) continue;
            for (Craft craft : crafts.getOrDefault(stack.getItem(), List.of())) {
                Thing makes = craft.makes;
                if (makes.can || makes.entry == null || locked(makes.stack) != null || !GridFill.fits(craft.recipe, width, height)) continue;
                if (GridFill.plan(craft.recipe.getIngredients(), stock, 1).works()) makes.can = makes.entry.can = true;
            }
        }
        return true;
    }

    /** The skill the player still needs for this, or null. */
    @Nullable
    static String locked(ItemStack made) {
        String lock = MaisterEvents.lock(made);
        return lock == null || Locks.isOpen(lock) ? null : lock;
    }
}
