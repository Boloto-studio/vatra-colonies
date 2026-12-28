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
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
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
            this.name = ChatFormatting.stripFormatting(stack.getHoverName().getString());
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

        /** The one to show for a search, so that "stone pick" opens the stone one. */
        Thing shown(String words) {
            if (words.isEmpty() || shown().lower.contains(words)) return shown();
            Thing found = null;
            for (Thing thing : things) if (thing.lower.contains(words) && (found == null || thing.can && !found.can)) found = thing;
            return found == null ? shown() : found;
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
    /** The same in the middle of a name, as in "Big Blue Glazed Jar" or "Bundled Oak Posts". */
    private static final Pattern INSIDE = Pattern.compile("(?<=\\w) ((Light )?(Blue|Gray)|White|Orange|Magenta|Yellow|Lime|Pink|Cyan|Purple|Brown|Green|Red|Black|(Dark )?Oak|Spruce|Birch|(Lapidified )?Jungle|Acacia|Mangrove|Cherry|Bamboo"
            + "|Crimson|Warped)(?= \\w)");
    private static final Pattern WEATHERED = Pattern.compile("^(Waxed |Exposed |Weathered |Oxidized )+(?=\\w+ )"), LAYERED = Pattern.compile("^Layered \\w+$"), CRATE = Pattern.compile("^[\\w ]+ (Crate|Bale)$"),
            BALUSTRADE = Pattern.compile("^Balustrade .+ Bridge$");
    private static final List<String> RANK = List.of("Wooden", "Stone", "Flint", "Copper", "Tin", "Bronze", "Silver", "Iron", "Golden", "Steel", "Black", "Diamond", "Netherite");
    /** Pages of JEI that don't tell how something is made. */
    private static final Set<String> NOT_MAKING = Set.of("jei:information", "minecraft:fuel", "jei:fuel", "minecraft:compostable", "minecraft:anvil", "minecraft:grindstone", "jei:tag_recipes/item", "jei:tag_recipes/block",
            "minecolonies:tools", "minecolonies_compatibility:research",
            // the same recipes again, made by machines
            "create:automatic_shaped", "create:automatic_shapeless", "create:automatic_packing", "create:automatic_brewing");
    private static final Pattern NOT_LISTED = Pattern.compile("spawn_egg|^minecraft:(barrier|light|bedrock|command_block|chain_command_block|repeating_command_block|structure_block|structure_void|jigsaw|debug_stick|knowledge_book|infested_.*)$|creative_|_inventory$|:(liquid_)?null_|_null(_|$)");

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

    /** What citizens do is worth showing on a page, but a field of flowers doesn't make them something to craft. */
    static boolean byCitizens(IRecipeCategory<?> category) {
        return category.getRecipeType().getUid().getNamespace().startsWith("minecolonies");
    }

    private static String plain(String name) {
        String base = MATERIAL.matcher(WEATHERED.matcher(name).replaceFirst("")).replaceFirst("");
        base = INSIDE.matcher(base).replaceAll("");
        if (LAYERED.matcher(base).matches()) return "Layered Stone";
        if (CRATE.matcher(base).matches()) return "Crop Crate";
        return BALUSTRADE.matcher(base).matches() ? "Balustrade Bridge" : base;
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
            Item item = entry.things.get(0).stack.getItem();
            if (entry.things.size() == 1) entry.name = entry.things.get(0).name;
            else if (entry.things.stream().allMatch(thing -> thing.stack.is(item))) entry.name = Component.translatable(item.getDescriptionId()).getString();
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
        boolean made = runtime.getRecipeManager().createRecipeCategoryLookup().limitFocus(List.of(focus(RecipeIngredientRole.OUTPUT, stack))).get().anyMatch(category -> making(category) && !byCitizens(category));
        Thing thing = new Thing(stack.copyWithCount(1), Group.of(stack, id), made);
        if (thing.name.matches("(block|item)\\..*")) return; // its mod forgot to name it
        List<Thing> same = byItem.computeIfAbsent(stack.getItem(), item -> new ArrayList<>());
        same.add(thing);
        // found things clutter the rest of the book, but a player wants to know every weapon there is
        if (!made && !thing.group.showsFound || stack.is(Items.MILK_BUCKET) || stack.getItem() instanceof BucketItem bucket && bucket.getFluid() != Fluids.EMPTY) return;
        Entry entry = byKind.get(stack.getItem());
        if (entry == null) {
            String path = id.getPath(), base = english ? plain(thing.name) : path.replaceFirst("^(wooden|stone|copper|tin|bronze|silver|iron|golden|steel|diamond|netherite|flint|leather|chainmail"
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
