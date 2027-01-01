package studio.boloto.vatracolonies;

import com.ldtteam.domumornamentum.entity.block.MateriallyTexturedBlockEntity;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.core.blocks.MinecoloniesCropBlock;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.init.ModFertility;
import sereneseasons.init.ModTags;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** The rules of seasonal planting, shared by the farmer and the field menu. */
public final class SeasonalFarming {
    /** The farm level that unlocks a crop per season. */
    public static final int UNLOCK_LEVEL = 2;

    private static final Map<Season, TagKey<Block>> CROP_BLOCKS = new EnumMap<>(Map.of(
            Season.SPRING, ModTags.Blocks.SPRING_CROPS, Season.SUMMER, ModTags.Blocks.SUMMER_CROPS,
            Season.AUTUMN, ModTags.Blocks.AUTUMN_CROPS, Season.WINTER, ModTags.Blocks.WINTER_CROPS));
    private static final Map<Season, TagKey<Item>> CROP_ITEMS = new EnumMap<>(Map.of(
            Season.SPRING, ModTags.Items.SPRING_CROPS, Season.SUMMER, ModTags.Items.SUMMER_CROPS,
            Season.AUTUMN, ModTags.Items.AUTUMN_CROPS, Season.WINTER, ModTags.Items.WINTER_CROPS));

    private SeasonalFarming() {}

    public static Season currentSeason(Level level) {
        return SeasonHelper.getSeasonState(level).getSeason();
    }

    /** The plan the farm should follow, or null if the field just grows its single crop. */
    @Nullable
    public static SeasonPlan activePlan(FarmField field, int farmLevel) {
        return farmLevel >= UNLOCK_LEVEL ? ((SeasonalField) field).vatra$getPlan() : null;
    }

    /** Points the field at this season's crop. MineColonies then hoes, orders seeds and plants as usual. */
    public static void followSeason(FarmField field, IBuilding farm) {
        IColony colony = farm.getColony();
        SeasonPlan plan = activePlan(field, farm.getBuildingLevel());
        if (plan == null) return;

        ItemStack wanted = plan.seed(currentSeason(colony.getWorld()));
        if (wanted.getItem() != field.getSeed().getItem()) {
            field.setSeed(wanted);
            // Planting comes first, so the farmer fetches the new seeds. The harvest round after it pulls old plants
            // and replants each spot straight away.
            field.setFieldStage(wanted.isEmpty() ? FarmField.Stage.PLANTED : FarmField.Stage.HOED);
            colony.getBuildingManager().markBuildingExtensionsDirty();
        } else if (wanted.isEmpty()) {
            // Resting: keep picking what's still ripening, but never hoe or plant.
            field.setFieldStage(FarmField.Stage.PLANTED);
        }
    }

    /** Whether the farmer should pull this plant to make room for the season's crop. */
    public static boolean shouldRemove(SeasonPlan plan, ItemStack wantedSeed, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!isPlant(state) || isSameCrop(state, wantedSeed, level, pos)) return false;
        return isFullyGrown(state) || (plan.clearOutOfSeason() && !isFertileNow(state, level, pos));
    }

    private static boolean isPlant(BlockState state) {
        Block block = state.getBlock();
        return block instanceof CropBlock || block instanceof MinecoloniesCropBlock || block instanceof StemBlock
                || block instanceof AttachedStemBlock || ModFertility.isCrop(state);
    }

    private static boolean isSameCrop(BlockState state, ItemStack seed, Level level, BlockPos pos) {
        if (seed.isEmpty()) return false;
        // The clone item also matches plants that change block as they grow, such as Farmer's Delight tomatoes.
        return (seed.getItem() instanceof BlockItem item && item.getBlock() == state.getBlock())
                || state.getBlock().getCloneItemStack(level, pos, state).is(seed.getItem());
    }

    private static boolean isFullyGrown(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.getBlock() instanceof MinecoloniesCropBlock crop) return crop.isMaxAge(state);
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                return state.getValue(age).equals(Collections.max(age.getPossibleValues()));
            }
        }
        return false;
    }

    private static boolean isFertileNow(BlockState state, Level level, BlockPos pos) {
        if (!ModFertility.isCrop(state)) return true;
        if (ModFertility.isCropFertile(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), level, pos)) return true;
        // Same greenhouse rule as Serene Seasons.
        for (int i = 1; i <= 16; i++) {
            if (level.getBlockState(pos.above(i)).is(ModTags.Blocks.GREENHOUSE_GLASS)) return true;
        }
        return slopedGlassAbove(level, pos);
    }

    /** Roof pieces from the Architect's Cutter count as greenhouse glass when one of their materials is glass. */
    public static boolean slopedGlassAbove(Level level, BlockPos pos) {
        for (int i = 1; i <= 16; i++) {
            if (level.getBlockEntity(pos.above(i)) instanceof MateriallyTexturedBlockEntity roof
                    && roof.getTextureData().getTexturedComponents().values().stream()
                            .anyMatch(block -> block.defaultBlockState().is(ModTags.Blocks.GREENHOUSE_GLASS))) return true;
        }
        return false;
    }

    /** Whether a seed grows at full speed here in a season, for the menu's warning. Crops without seasons always do. */
    public static boolean growsIn(ItemStack seed, Season season, Level level, BlockPos pos) {
        boolean seasonal = false;
        for (Season any : Season.values()) seasonal |= listedFor(seed, any);
        if (!seasonal) return true;

        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(ModTags.Biomes.BLACKLISTED_BIOMES)) return true;
        if (biome.is(ModTags.Biomes.TROPICAL_BIOMES)) return listedFor(seed, Season.SUMMER);
        // Snowy biomes count as winter all year.
        if (biome.value().getBaseTemperature() < 0.15F) return listedFor(seed, Season.WINTER);
        return listedFor(seed, season);
    }

    private static boolean listedFor(ItemStack seed, Season season) {
        return seed.is(CROP_ITEMS.get(season)) || (seed.getItem() instanceof BlockItem item
                && item.getBlock().defaultBlockState().is(CROP_BLOCKS.get(season)));
    }

    /** What the server accepts in a slot: nothing, or something that can be planted. */
    public static boolean isPlantable(ItemStack seed) {
        return seed.isEmpty() || seed.getItem() instanceof BlockItem;
    }
}
