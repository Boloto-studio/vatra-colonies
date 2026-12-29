package studio.boloto.vatracolonies.tavern;

import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IAltersRequiredItems;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.colony.interactionhandling.InteractionValidatorRegistry;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.sounds.ModSoundEvents;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import com.minecolonies.core.colony.buildings.modules.ItemListModule;
import com.minecolonies.core.colony.buildings.modules.SettingsModule;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.colony.buildings.modules.settings.IntSetting;
import com.minecolonies.core.colony.buildings.modules.settings.SettingKey;
import com.minecolonies.core.colony.jobs.views.DefaultJobView;
import lekavar.lma.drinkbeer.blockentities.BeerBarrelBlockEntity;
import lekavar.lma.drinkbeer.registries.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;
import org.apache.logging.log4j.util.TriConsumer;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Adds the shynkar, who brews beer in the kegs standing in the tavern, to MineColonies' tavern. Needs the DrinkBeer mod. */
public final class Shynkar {
    public static final int DEFAULT_BEER = 8;
    public static final String LIST_ID = "beer_off";
    public static final String NO_KEG = "vatracolonies.shynkar.no_keg";
    /** Beers that need rarer things (Nether, ice, bones, milk) start switched off, or he'd ask for them on day one. */
    private static final Set<String> OFF_AT_FIRST = Set.of("beer_mug_blaze_stout", "beer_mug_blaze_milk_stout", "beer_mug_haars_icey_pale_lager",
            "beer_mug_night_howl_kvass", "beer_mug_frothy_pink_eggnog");

    private static final ResourceLocation BUILDINGS = new ResourceLocation("minecolonies", "buildings");
    private static final ResourceLocation JOB_ID = new ResourceLocation(VatraColonies.MOD_ID, "shynkar");
    private static final SettingKey<IntSetting> BEER_TO_KEEP = new SettingKey<>(IntSetting.class, new ResourceLocation(VatraColonies.MOD_ID, "beer_to_keep"));

    public static JobEntry job;
    private static BuildingEntry.ModuleProducer<SettingsModule, ShynkarViews.Settings> settings;
    private static BuildingEntry.ModuleProducer<ItemListModule, ShynkarViews.BeerList> beerOff;

    private Shynkar() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(Shynkar::onRegister);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                InteractionValidatorRegistry.registerStandardPredicate(Component.translatable(NO_KEG), citizen ->
                        citizen.getWorkBuilding() instanceof AbstractBuilding tavern && citizen.getJob() instanceof ShynkarJob && kegs(tavern).isEmpty())));
    }

    private static void onRegister(RegisterEvent event) {
        event.register(ResourceKey.createRegistryKey(new ResourceLocation("minecolonies", "jobs")), JOB_ID, () ->
                job = new JobEntry.Builder().setJobProducer(ShynkarJob::new)
                        .setJobViewProducer(() -> DefaultJobView::new).setRegistryName(JOB_ID).createJobEntry());
        if (event.getRegistryKey().location().equals(BUILDINGS)) addToTavern(event.getForgeRegistry());
    }

    /** In the registry event, so modules get the same number on client and server. See WarehouseManager. */
    @SuppressWarnings("rawtypes")
    private static void addToTavern(IForgeRegistry<?> buildings) {
        BuildingEntry tavern = (BuildingEntry) buildings.getValue(new ResourceLocation("minecolonies", "tavern"));
        if (tavern == null) throw new IllegalStateException("MineColonies' tavern isn't registered yet");
        List<BuildingEntry.ModuleProducer> modules = tavern.getModuleProducers();
        modules.add(new BuildingEntry.ModuleProducer<WorkerBuildingModule, ShynkarViews.Worker>("vatracolonies_shynkar_work", Worker::new, () -> ShynkarViews.Worker::new));
        settings = new BuildingEntry.ModuleProducer<>("vatracolonies_shynkar_settings",
                () -> (SettingsModule) new SettingsModule().with(BEER_TO_KEEP, new IntSetting(DEFAULT_BEER)), () -> ShynkarViews.Settings::new);
        modules.add(settings);
        beerOff = new BuildingEntry.ModuleProducer<>("vatracolonies_shynkar_list", BeersOff::new, () -> ShynkarViews.BeerList::new);
        modules.add(beerOff);
        ModSoundEvents.CITIZEN_SOUND_EVENTS.put(JOB_ID.getPath(), ModSoundEvents.CITIZEN_SOUND_EVENTS.get("cook"));
    }

    private static ItemStorage[] offAtFirst() {
        return OFF_AT_FIRST.stream().map(name -> ForgeRegistries.ITEMS.getValue(new ResourceLocation("drinkbeer", name)))
                .map(item -> new ItemStorage(new ItemStack(item))).toArray(ItemStorage[]::new);
    }

    static int beerToKeep(AbstractBuilding tavern) {
        IntSetting setting = tavern.getModule(settings).getSetting(BEER_TO_KEEP);
        return setting == null ? DEFAULT_BEER : Math.min(Math.max(0, setting.getValue()), 1000);
    }

    static boolean isOff(AbstractBuilding tavern, ItemStack beer) {
        return tavern.getModule(beerOff).isItemInList(new ItemStorage(beer.copyWithCount(1)));
    }

    /** Every keg inside the tavern's walls, also ones a player added. */
    static List<BeerBarrelBlockEntity> kegs(IBuilding tavern) {
        List<BeerBarrelBlockEntity> found = new ArrayList<>();
        var corners = tavern.getCorners();
        if (corners.getA().equals(corners.getB())) { // MineColonies sometimes only knows the hut block; the hut still has the real borders
            tavern.calculateCorners();
            corners = tavern.getCorners();
        }
        for (BlockPos pos : BlockPos.betweenClosed(corners.getA(), corners.getB())) {
            var level = tavern.getColony().getWorld();
            if (level.isLoaded(pos) && level.getBlockState(pos).hasBlockEntity() && level.getBlockEntity(pos) instanceof BeerBarrelBlockEntity keg) found.add(keg);
        }
        return found;
    }

    /** MineColonies only applies a list's starting values when the player presses reset, so do it here. */
    private static class BeersOff extends ItemListModule {
        BeersOff() {
            super(LIST_ID, offAtFirst());
            resetToDefaults();
        }

        /** A tavern saved before the shynkar existed has no list yet and keeps the starting values. */
        @Override
        public void deserializeNBT(CompoundTag tag) {
            if (tag.contains("itemList") || tag.contains(LIST_ID)) super.deserializeNBT(tag);
        }
    }

    private static class Worker extends WorkerBuildingModule implements IAltersRequiredItems {
        Worker() {
            super(job, Skill.Creativity, Skill.Focus, true, tavern -> tavern.getBuildingLevel() > 0 ? 1 : 0);
        }

        /** Couriers leave the beer, the mugs and the ingredients in the tavern. */
        @Override
        public void alterItemsToBeKept(TriConsumer<Predicate<ItemStack>, Integer, Boolean> keep) {
            if (getAssignedCitizen().isEmpty()) return;
            Item mug = ItemRegistry.EMPTY_BEER_MUG.get();
            keep.accept(stack -> stack.is(mug), Integer.MAX_VALUE, false);
            for (var recipe : Kegs.recipes(building.getColony().getWorld())) {
                Item beer = Kegs.beer(recipe).getItem();
                keep.accept(stack -> stack.is(beer), Integer.MAX_VALUE, false);
                if (isOff((AbstractBuilding) building, Kegs.beer(recipe))) continue;
                for (var ingredient : recipe.getIngredients()) if (!Kegs.isWater(ingredient)) keep.accept(ingredient, 64, false);
            }
        }
    }
}
