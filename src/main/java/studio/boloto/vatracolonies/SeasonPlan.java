package studio.boloto.vatracolonies;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import sereneseasons.api.season.Season;

/** The crop a field grows in each season. An empty slot means the field rests that season. */
public final class SeasonPlan {
    private static final int SEASONS = Season.values().length;

    private final ItemStack[] seeds = new ItemStack[SEASONS];
    private boolean clearOutOfSeason;

    /** Every season starts with the crop the field already had, so nothing changes until the player picks something. */
    public SeasonPlan(ItemStack currentSeed) {
        for (int i = 0; i < SEASONS; i++) seeds[i] = currentSeed.copy();
    }

    public ItemStack seed(Season season) {
        return seeds[season.ordinal()];
    }

    public void setSeed(Season season, ItemStack seed) {
        seeds[season.ordinal()] = seed.isEmpty() ? ItemStack.EMPTY : seed.copyWithCount(1);
    }

    public boolean clearOutOfSeason() {
        return clearOutOfSeason;
    }

    public void setClearOutOfSeason(boolean clear) {
        clearOutOfSeason = clear;
    }

    public boolean hasAnySeed() {
        for (ItemStack seed : seeds) if (!seed.isEmpty()) return true;
        return false;
    }

    public CompoundTag save() {
        ListTag list = new ListTag();
        for (ItemStack seed : seeds) list.add(seed.save(new CompoundTag()));
        CompoundTag tag = new CompoundTag();
        tag.put("seeds", list);
        tag.putBoolean("clear", clearOutOfSeason);
        return tag;
    }

    public static SeasonPlan load(CompoundTag tag) {
        SeasonPlan plan = new SeasonPlan(ItemStack.EMPTY);
        ListTag list = tag.getList("seeds", Tag.TAG_COMPOUND);
        for (Season season : Season.values()) {
            if (season.ordinal() < list.size()) plan.setSeed(season, ItemStack.of(list.getCompound(season.ordinal())));
        }
        plan.clearOutOfSeason = tag.getBoolean("clear");
        return plan;
    }

    public void write(FriendlyByteBuf buf) {
        for (ItemStack seed : seeds) buf.writeItem(seed);
        buf.writeBoolean(clearOutOfSeason);
    }

    public static SeasonPlan read(FriendlyByteBuf buf) {
        SeasonPlan plan = new SeasonPlan(ItemStack.EMPTY);
        for (Season season : Season.values()) plan.setSeed(season, buf.readItem());
        plan.clearOutOfSeason = buf.readBoolean();
        return plan;
    }
}
