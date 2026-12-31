package studio.boloto.vatracolonies.money;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.Map;

/**
 * Traders use Vatra's coins instead of emeralds. The offers are rewritten when a player opens a trader, just before the
 * game sends them to the screen. That covers every trader that uses the normal trading screen: villagers and wandering
 * traders with trades from any mod, wizards and myrmex, and villagers that already had emerald offers in an old world.
 * The rewritten offers are saved with the trader.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class CoinTrades {
    private static boolean warned;

    /** Things some traders bought for more than another trader or a simple recipe sells them for: endless money. */
    private record Limit(int items, int emeralds) {}
    private static final Map<String, Limit> LIMITS = Map.of(
            "minecraft:honey_bottle", new Limit(4, 1),
            "minecraft:apple", new Limit(12, 2),
            "minecraft:white_dye", new Limit(32, 1),
            "minecraft:glass_pane", new Limit(32, 1),
            "irons_spellbooks:common_ink", new Limit(1, 1));

    private CoinTrades() {}

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open event) {
        if (!(event.getContainer() instanceof MerchantMenu menu)) return;
        if (!coinsExist()) return;
        MerchantOffers offers = menu.getOffers();
        if (ObfuscationReflectionHelper.getPrivateValue(MerchantMenu.class, menu, "f_40027_") instanceof Villager villager) {
            addWax(villager, offers);
            addSwaps(villager, offers);
        }
        for (int i = 0; i < offers.size(); i++) {
            // Some mods share one offer between traders, so an offer is replaced, never changed
            MerchantOffer inCoins = convert(offers.get(i));
            if (inCoins != null) offers.set(i, inCoins);
            MerchantOffer offer = offers.get(i);
            // One emerald could never get cheaper, so its price in copper can't either. Otherwise a liked player could
            // buy for 1 copper what another villager buys back for 10. Swapping coins has no discounts either.
            if (offer.getSpecialPriceDiff() < 0 && (offer.getBaseCostA().is(item(Price.COPPER)) || isCoin(offer.getResult()) && isCoin(offer.getBaseCostA())))
                offer.resetSpecialPriceDiff();
        }
    }

    /**
     * Every villager with a job also swaps copper and silver, but takes a cut both ways. A money changer has the fair
     * rate and is the only one who swaps gold. Added when the trader is opened, so old villagers get it too.
     */
    private static void addSwaps(Villager villager, MerchantOffers offers) {
        if (MoneyChanger.isOne(villager) || offers.isEmpty() || offers.stream().anyMatch(o -> isCoin(o.getBaseCostA()) && isCoin(o.getResult()))) return;
        offers.add(swap(Price.COPPER, Price.VILLAGER_ASKS, Price.SILVER, 1, 8, 0));
        offers.add(swap(Price.SILVER, 1, Price.COPPER, Price.VILLAGER_GIVES, 8, 0));
    }

    /** Every farmer sells honeycomb for candles, long before a player has bees of their own. */
    private static void addWax(Villager villager, MerchantOffers offers) {
        if (villager.getVillagerData().getProfession() != VillagerProfession.FARMER || offers.isEmpty() || offers.stream().anyMatch(o -> o.getResult().is(Items.HONEYCOMB))) return;
        offers.add(new MerchantOffer(new ItemStack(item(Price.COPPER), Price.STEP), new ItemStack(Items.HONEYCOMB, 8), 16, 1, 0.05F));
    }

    /** Swapping gives the player no experience, or they could swap back and forth for it. */
    static MerchantOffer swap(String from, int give, String to, int get, int stock, int villagerXp) {
        CompoundTag tag = new MerchantOffer(new ItemStack(item(from), give), new ItemStack(item(to), get), stock, villagerXp, 0).createTag();
        tag.putBoolean("rewardExp", false);
        return new MerchantOffer(tag);
    }

    /** Human-like enemies drop silver instead of emeralds. Chests, animals and monsters keep their gems. */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead instanceof Enemy) || !(dead instanceof AbstractIllager || dead.getMobType() == MobType.ILLAGER || dead.getType().is(EntityTypeTags.RAIDERS)) || !coinsExist()) return;
        for (ItemEntity drop : event.getDrops()) {
            int paid = emeralds(drop.getItem());
            if (paid > 0) drop.setItem(new ItemStack(item(Price.SILVER), paid));
        }
    }

    /**
     * Patrol and guard leaders carry emeralds as pay, and drop their whole pack after dying. Soldiers that belong to
     * someone are left alone: those emeralds are a player's gems.
     */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity soldier = event.getEntity();
        if (soldier.level().isClientSide || !ForgeRegistries.ENTITY_TYPES.getKey(soldier.getType()).getNamespace().equals("recruits") || !coinsExist()) return;
        if (soldier.saveWithoutId(new CompoundTag()).getBoolean("isOwned")) return;
        if (!(pack(soldier) instanceof Container pack)) return;
        for (int i = 0; i < pack.getContainerSize(); i++) {
            int paid = emeralds(pack.getItem(i));
            if (paid > 0) pack.setItem(i, new ItemStack(item(Price.SILVER), paid));
        }
    }

    /** Recruits isn't needed to build this mod, so its getInventory() is looked up by name. */
    private static Object pack(LivingEntity soldier) {
        try {
            return soldier.getClass().getMethod("getInventory").invoke(soldier);
        } catch (ReflectiveOperationException e) {
            return null; // not a soldier with a pack
        }
    }

    /** The same offer in coins, or null if it has no emeralds. */
    static MerchantOffer convert(MerchantOffer offer) {
        int first = emeralds(offer.getBaseCostA()), second = emeralds(offer.getCostB()), paid = emeralds(offer.getResult());
        if (first + second + paid == 0) return null;
        CompoundTag tag = offer.createTag(); // keeps uses, demand, experience and everything else
        Limit limit = paid > 0 ? LIMITS.get(ForgeRegistries.ITEMS.getKey(offer.getBaseCostA().getItem()).toString()) : null;
        if (limit != null) {
            paid = Math.min(paid, limit.emeralds());
            tag.put("buy", offer.getBaseCostA().copyWithCount(Math.max(offer.getBaseCostA().getCount(), limit.items())).save(new CompoundTag()));
        }
        if (first > 0) {
            Price price = Price.asked(first + second);
            tag.put("buy", save(price));
            if (second > 0) tag.put("buyB", ItemStack.EMPTY.save(new CompoundTag()));
            if (price.coin().equals(Price.GOLD)) {
                // Discounts for a good reputation are a number of coins, so they must shrink with the price
                tag.putFloat("priceMultiplier", offer.getPriceMultiplier() / Price.STEP);
                tag.putInt("specialPrice", offer.getSpecialPriceDiff() / Price.STEP);
            }
        } else if (second > 0) {
            tag.put("buyB", save(Price.asked(second)));
        }
        if (paid > 0) tag.put("sell", save(Price.paid(paid, offer.getXp())));
        return new MerchantOffer(tag);
    }

    private static int emeralds(ItemStack stack) {
        return stack.is(Items.EMERALD) ? stack.getCount() : 0;
    }

    private static CompoundTag save(Price price) {
        return new ItemStack(item(price.coin()), price.count()).save(new CompoundTag());
    }

    private static boolean isCoin(ItemStack stack) {
        return stack.is(item(Price.COPPER)) || stack.is(item(Price.SILVER)) || stack.is(item(Price.GOLD));
    }

    static Item item(String coin) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(coin));
    }

    /** The coins come from KubeJS. Without them trades stay as they are, instead of asking for nothing. */
    static boolean coinsExist() {
        for (String coin : new String[]{Price.COPPER, Price.SILVER, Price.GOLD}) {
            if (ForgeRegistries.ITEMS.containsKey(new ResourceLocation(coin))) continue;
            if (!warned) LogUtils.getLogger().error("{} doesn't exist, so traders keep using emeralds", coin);
            warned = true;
            return false;
        }
        return true;
    }
}
