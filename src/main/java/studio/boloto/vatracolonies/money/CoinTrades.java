package studio.boloto.vatracolonies.money;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Traders use Vatra's coins instead of emeralds. The offers are rewritten when a player opens a trader, just before the
 * game sends them to the screen. That covers every trader that uses the normal trading screen: villagers and wandering
 * traders with trades from any mod, wizards and myrmex, and villagers that already had emerald offers in an old world.
 * The rewritten offers are saved with the trader.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class CoinTrades {
    private static boolean warned;

    private CoinTrades() {}

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open event) {
        if (!(event.getContainer() instanceof MerchantMenu menu)) return;
        if (!coinsExist()) return;
        MerchantOffers offers = menu.getOffers();
        for (int i = 0; i < offers.size(); i++) {
            // Some mods share one offer between traders, so an offer is replaced, never changed
            MerchantOffer inCoins = convert(offers.get(i));
            if (inCoins != null) offers.set(i, inCoins);
            MerchantOffer offer = offers.get(i);
            // One emerald could never get cheaper, so its price in copper can't either. Otherwise a liked player could
            // buy for 1 copper what another villager buys back for 8.
            if (offer.getSpecialPriceDiff() < 0 && offer.getBaseCostA().is(item(Price.COPPER))) offer.resetSpecialPriceDiff();
        }
    }

    /** The same offer in coins, or null if it has no emeralds. */
    static MerchantOffer convert(MerchantOffer offer) {
        int first = emeralds(offer.getBaseCostA()), second = emeralds(offer.getCostB()), paid = emeralds(offer.getResult());
        if (first + second + paid == 0) return null;
        CompoundTag tag = offer.createTag(); // keeps uses, demand, experience and everything else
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

    private static Item item(String coin) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(coin));
    }

    /** The coins come from KubeJS. Without them trades stay as they are, instead of asking for nothing. */
    private static boolean coinsExist() {
        for (String coin : new String[]{Price.COPPER, Price.SILVER, Price.GOLD}) {
            if (ForgeRegistries.ITEMS.containsKey(new ResourceLocation(coin))) continue;
            if (!warned) LogUtils.getLogger().error("{} doesn't exist, so traders keep using emeralds", coin);
            warned = true;
            return false;
        }
        return true;
    }
}
