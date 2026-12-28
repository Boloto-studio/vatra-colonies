package studio.boloto.vatracolonies.skills;

import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.GrindstoneEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Maister (engineer) skills. Recipes locked behind a skill are items in the tag vatra:maister/(skill), which the pack
 * fills in kubejs/server_scripts/maister.js. Machines that need Mechanical Crafters use an engineer's plan as an
 * ingredient, and the plan is what's locked, because crafters work without a player.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class MaisterEvents {
    // 3600 experience is about one minute of steady work
    private static final int XP_PART = 250, XP_GEAR = 600, XP_INGOT = 300, XP_OTHER_SMELT = 20, XP_REPAIR = 6000;
    private static final int FULL_CRAFTS = 8, FULL_SMELTS = 256; // per item and 20 minutes, a quarter after that
    private static final long TWENTY_MINUTES = 24000;
    private static final Set<String> MACHINE_MODS = Set.of("create", "createbigcannons", "railways", "create_power_loader");
    private static final String MADE = "vatra_made", GOLDEN = "vatra.golden_hands", CHARCOAL = "vatra_charcoal";
    private static final Map<String, TagKey<Item>> LOCKS = new LinkedHashMap<>();
    private static final Map<Player, Map<Item, Deque<Long>>> RECENT = new WeakHashMap<>();
    private static final Map<Player, Integer> CHARCOAL_BEFORE = new WeakHashMap<>();
    private static final ResourceLocation POWDER = new ResourceLocation("createbigcannons", "powder_charge"), SHOT = new ResourceLocation("createbigcannons", "solid_shot");

    static {
        for (String s : List.of("field_machines", "heavy_machinery", "night_shift", "railway", "moulds", "gun_mounts", "ship_cannon")) {
            LOCKS.put(s, ItemTags.create(new ResourceLocation("vatra", "maister/" + s)));
        }
    }

    private MaisterEvents() {}

    private static boolean has(Player player, String skill) {
        return Skills.has(player, Skills.maister(skill));
    }

    // ---- locked recipes

    /** The skill needed to make this, or null. Works on the client too, because the game sends item tags. */
    public static String lock(ItemStack made) {
        if (made.isEmpty()) return null;
        for (Map.Entry<String, TagKey<Item>> lock : LOCKS.entrySet()) if (made.is(lock.getValue())) return lock.getKey();
        return null;
    }

    /** Mechanical Crafters, mixers and presses have no player, so they can't make locked things. */
    public static boolean lockedForMachines(Recipe<?> recipe) {
        if (!(recipe instanceof ShapedRecipe) && !(recipe instanceof ShapelessRecipe)) return false;
        var server = ServerLifecycleHooks.getCurrentServer();
        return lock(recipe.getResultItem(server == null ? RegistryAccess.EMPTY : server.registryAccess())) != null;
    }

    /** The locks this player can already open, for the crafting guide. */
    public static List<String> open(ServerPlayer player) {
        return LOCKS.keySet().stream().filter(lock -> player.isCreative() || has(player, lock)).toList();
    }

    public static boolean refuses(ServerPlayer player, ItemStack made) {
        String lock = lock(made);
        if (lock == null || player.isCreative() || has(player, lock)) return false;
        player.displayClientMessage(needs(lock).withStyle(ChatFormatting.RED), true);
        return true;
    }

    public static net.minecraft.network.chat.MutableComponent needs(String lock) {
        return Component.translatable("vatra.maister.needs", Component.translatable(Skills.maister(lock)));
    }

    // ---- better gear

    private static boolean armour(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem;
    }

    private static boolean weapon(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem || Enchantments.SHARPNESS.canEnchant(stack) || Enchantments.IMPALING.canEnchant(stack);
    }

    /** Changes the crafted item while it's still in the result slot, so the player sees what they get. */
    public static void improve(ServerPlayer player, ItemStack made) {
        if (!made.isDamageableItem() || made.isEnchanted()) return;
        if (armour(made)) {
            if (has(player, "masterwork")) add(made, Enchantments.ALL_DAMAGE_PROTECTION, 1);
        } else if (has(player, "fine_steel")) add(made, Enchantments.UNBREAKING, 1);
        if (has(player, "golden_hands") && (armour(made) || weapon(made))) golden(player, made);
    }

    private static void add(ItemStack stack, Enchantment enchantment, int level) {
        if (!enchantment.canEnchant(stack)) return;
        stack.enchant(enchantment, level);
        stack.getOrCreateTag().putBoolean(MADE, true);
    }

    /** The same enchantment until one of this item is really crafted, so taking the ingredients out and back in can't change it. */
    private static void golden(ServerPlayer player, ItemStack made) {
        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(made.getItem()));
        RandomSource random = RandomSource.create(player.getUUID().getLeastSignificantBits() * 31 + goldenData(player).getInt(id) * 7919L + id.hashCode());
        Set<Enchantment> has = EnchantmentHelper.getEnchantments(made).keySet();
        List<Enchantment> possible = new ArrayList<>();
        for (Enchantment e : ForgeRegistries.ENCHANTMENTS) {
            if (!e.isCurse() && !e.isTreasureOnly() && e.isDiscoverable() && e.canApplyAtEnchantingTable(made) && !has.contains(e)
                    && EnchantmentHelper.isEnchantmentCompatible(has, e)) possible.add(e);
        }
        if (possible.isEmpty()) return;
        possible.sort(java.util.Comparator.comparing(e -> String.valueOf(ForgeRegistries.ENCHANTMENTS.getKey(e))));
        Enchantment chosen = possible.get(random.nextInt(possible.size()));
        add(made, chosen, 1 + random.nextInt(Math.min(3, chosen.getMaxLevel())));
    }

    private static CompoundTag goldenData(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag kept = all.getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains(GOLDEN)) kept.put(GOLDEN, new CompoundTag());
        return kept.getCompound(GOLDEN);
    }

    /** No free experience from grinding off what the skills put on. */
    @SubscribeEvent
    public static void onGrind(GrindstoneEvent.OnTakeItem event) {
        if (made(event.getTopItem()) || made(event.getBottomItem())) event.setXp(0);
    }

    private static boolean made(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(MADE);
    }

    // ---- crafting

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getCrafting().isEmpty()) return;
        ItemStack made = event.getCrafting();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(made.getItem());
        Container grid = event.getInventory();
        List<ItemStack> used = new ArrayList<>();
        Set<Item> kinds = new HashSet<>();
        boolean metal = false, technical = false;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack in = grid.getItem(i);
            if (in.isEmpty()) continue;
            used.add(in);
            kinds.add(in.getItem());
            boolean m = in.is(Tags.Items.INGOTS) || in.is(Tags.Items.GEMS) || in.is(Tags.Items.STORAGE_BLOCKS);
            metal |= m;
            technical |= m || in.is(Tags.Items.NUGGETS) || !ForgeRegistries.ITEMS.getKey(in.getItem()).getNamespace().equals("minecraft");
        }
        RandomSource random = player.getRandom();
        boolean gear = made.isDamageableItem() && metal;
        // two kinds of ingredients: packing nine ingots into a block and back is not engineering
        boolean part = !gear && kinds.size() > 1 && technical && MACHINE_MODS.contains(id.getNamespace());
        if (gear || part) Skills.addExperience(player, Skills.MAISTER, less(player, made.getItem(), used.size() * (gear ? XP_GEAR : XP_PART), 1, FULL_CRAFTS));

        if (made.isDamageableItem() && has(player, "golden_hands") && (armour(made) || weapon(made))) {
            CompoundTag data = goldenData(player);
            data.putInt(id.toString(), data.getInt(id.toString()) + 1);
        }
        if (id.equals(POWDER) && has(player, "dry_powder") || id.equals(SHOT) && has(player, "shot_maker")
                || id.getNamespace().equals("vatra") && id.getPath().startsWith("plan_") && has(player, "master_plans")) {
            ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(made.getItem()));
        }
        if (made.getItem() instanceof BlockItem item && shaped(item.getBlock()) && has(player, "mason")) {
            extra(player, made, made.getCount() / 4f);
        }
        if (armour(made) && has(player, "saved_scrap") && random.nextInt(10) == 0) {
            back(player, used.stream().filter(s -> s.is(Tags.Items.INGOTS)).toList());
        }
        if (part && has(player, "nothing_wasted") && random.nextInt(8) == 0) {
            back(player, used.stream().filter(s -> !s.hasCraftingRemainingItem()).toList());
        }
    }

    private static boolean shaped(Block block) {
        return block instanceof StairBlock || block instanceof SlabBlock || block instanceof WallBlock;
    }

    private static void back(ServerPlayer player, List<ItemStack> choice) {
        if (!choice.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, choice.get(player.getRandom().nextInt(choice.size())).copyWithCount(1));
    }

    private static void extra(ServerPlayer player, ItemStack of, float amount) {
        int whole = (int) amount;
        if (player.getRandom().nextFloat() < amount - whole) whole++;
        if (whole > 0) ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(of.getItem(), whole));
    }

    /** Full experience for the first few of an item in 20 minutes, a quarter for the rest. */
    private static int less(ServerPlayer player, Item item, int each, int count, int full) {
        long now = player.level().getGameTime();
        Deque<Long> recent = RECENT.computeIfAbsent(player, p -> new HashMap<>()).computeIfAbsent(item, i -> new ArrayDeque<>());
        while (!recent.isEmpty() && now - recent.peekFirst() > TWENTY_MINUTES) recent.removeFirst();
        int good = Math.min(count, Math.max(0, full - recent.size()));
        for (int i = 0; i < good; i++) recent.addLast(now);
        return good * each + (count - good) * each / 4;
    }

    // ---- furnaces and anvils

    /** The player took this many out of a furnace, smoker or blast furnace. */
    public static void smelted(ServerPlayer player, ItemStack stack, int count) {
        if (stack.isEmpty() || count <= 0) return;
        boolean ingot = stack.is(Tags.Items.INGOTS);
        Skills.addExperience(player, Skills.MAISTER, less(player, stack.getItem(), ingot ? XP_INGOT : XP_OTHER_SMELT, count, FULL_SMELTS));
        if (ingot && has(player, "stoker")) extra(player, stack, count / 10f);
    }

    /** Charcoal Burner: the furnace remembers whether a player with the skill looks after it. */
    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open event) {
        if (!(event.getContainer() instanceof AbstractFurnaceMenu menu) || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (has(player, "charcoal_burner")) mark(menu, true);
        CHARCOAL_BEFORE.put(player, charcoal(menu));
    }

    @SubscribeEvent
    public static void onClose(PlayerContainerEvent.Close event) {
        if (!(event.getContainer() instanceof AbstractFurnaceMenu menu) || !(event.getEntity() instanceof ServerPlayer player)) return;
        Integer before = CHARCOAL_BEFORE.remove(player);
        if (before != null && charcoal(menu) > before) mark(menu, has(player, "charcoal_burner"));
    }

    private static int charcoal(AbstractFurnaceMenu menu) {
        ItemStack fuel = menu.getSlot(1).getItem();
        return fuel.is(Items.CHARCOAL) ? fuel.getCount() : 0;
    }

    private static void mark(AbstractFurnaceMenu menu, boolean on) {
        Container furnace = ObfuscationReflectionHelper.getPrivateValue(AbstractFurnaceMenu.class, menu, "f_38955_");
        if (furnace instanceof BlockEntity block && block.getPersistentData().getBoolean(CHARCOAL) != on) {
            block.getPersistentData().putBoolean(CHARCOAL, on);
            block.setChanged();
        }
    }

    public static int burnTime(BlockEntity furnace, ItemStack fuel, int ticks) {
        return fuel.is(Items.CHARCOAL) && furnace.getPersistentData().getBoolean(CHARCOAL) ? ticks * 5 / 4 : ticks;
    }

    @SubscribeEvent
    public static void onAnvil(AnvilRepairEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (has(player, "old_anvil")) event.setBreakChance(event.getBreakChance() / 2);
        ItemStack left = event.getLeft(), out = event.getOutput();
        if (left.isDamageableItem() && out.is(left.getItem()) && out.getDamageValue() < left.getDamageValue()) {
            Skills.addExperience(player, Skills.MAISTER, XP_REPAIR * (left.getDamageValue() - out.getDamageValue()) / left.getMaxDamage());
        }
    }

    /** Ear Plugs. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_EXPLOSION) && event.getEntity() instanceof ServerPlayer player && has(player, "ear_plugs")) {
            event.setAmount(event.getAmount() * .85f);
        }
    }
}
