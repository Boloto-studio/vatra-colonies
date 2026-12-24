package studio.boloto.vatracolonies.warehouse;

import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.api.colony.requestsystem.resolver.IRequestResolver;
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
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.List;

/** Adds the warehouse manager's job, settings and packing list to MineColonies' warehouse. */
public final class WarehouseManager {
    /** Warehouse level that unlocks the job. */
    public static final int UNLOCK_LEVEL = 3;
    public static final int DEFAULT_LOOSE_STACKS = 2;
    public static final String LIST_ID = "packing_off";

    private static final ResourceLocation BUILDINGS = new ResourceLocation("minecolonies", "buildings");
    private static final ResourceLocation JOB_ID = new ResourceLocation(VatraColonies.MOD_ID, "warehousemanager");
    private static final SettingKey<IntSetting> LOOSE_STACKS =
            new SettingKey<>(IntSetting.class, new ResourceLocation(VatraColonies.MOD_ID, "loose_stacks"));

    public static JobEntry job;
    private static BuildingEntry.ModuleProducer<SettingsModule, WarehouseViews.Settings> settings;
    private static BuildingEntry.ModuleProducer<ItemListModule, WarehouseViews.PackingList> packingOff;

    private WarehouseManager() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(WarehouseManager::onRegister);
        MinecraftForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> PackingRecipes.forget());
    }

    private static void onRegister(RegisterEvent event) {
        event.register(ResourceKey.createRegistryKey(new ResourceLocation("minecolonies", "jobs")), JOB_ID, () ->
                job = new JobEntry.Builder().setJobProducer(WarehouseManagerJob::new)
                        .setJobViewProducer(() -> DefaultJobView::new).setRegistryName(JOB_ID).createJobEntry());
        if (event.getRegistryKey().location().equals(BUILDINGS)) addToWarehouse(event.getForgeRegistry());
    }

    /**
     * MineColonies numbers modules in the order they're created, and the numbers must match on client and server. Registry events run
     * one mod at a time in a fixed order, right after MineColonies registered its buildings. Setup events don't: their order is luck.
     */
    @SuppressWarnings("rawtypes")
    private static void addToWarehouse(IForgeRegistry<?> buildings) {
        BuildingEntry warehouse = (BuildingEntry) buildings.getValue(new ResourceLocation("minecolonies", "warehouse"));
        if (warehouse == null) throw new IllegalStateException("MineColonies' warehouse isn't registered yet");
        List<BuildingEntry.ModuleProducer> modules = warehouse.getModuleProducers();
        modules.add(new BuildingEntry.ModuleProducer<WorkerBuildingModule, WarehouseViews.Worker>("vatracolonies_warehousemanager_work",
                Worker::new, () -> WarehouseViews.Worker::new));
        settings = new BuildingEntry.ModuleProducer<>("vatracolonies_warehousemanager_settings",
                () -> (SettingsModule) new SettingsModule().with(LOOSE_STACKS, new IntSetting(DEFAULT_LOOSE_STACKS)),
                () -> WarehouseViews.Settings::new);
        modules.add(settings);
        packingOff = new BuildingEntry.ModuleProducer<>("vatracolonies_warehousemanager_list",
                () -> new ItemListModule(LIST_ID), () -> WarehouseViews.PackingList::new);
        modules.add(packingOff);

        // Every job needs its own set of voice sounds, or MineColonies throws an error whenever the citizen speaks. Use the courier's.
        ModSoundEvents.CITIZEN_SOUND_EVENTS.put(JOB_ID.getPath(), ModSoundEvents.CITIZEN_SOUND_EVENTS.get("deliveryman"));
    }

    public static int looseStacksToKeep(AbstractBuilding warehouse) {
        IntSetting setting = warehouse.getModule(settings).getSetting(LOOSE_STACKS);
        return setting == null ? DEFAULT_LOOSE_STACKS : Math.min(Math.max(0, setting.getValue()), 100_000);
    }

    public static boolean isPackingOff(AbstractBuilding warehouse, ItemStack loose) {
        return warehouse.getModule(packingOff).isItemInList(new ItemStorage(loose));
    }

    private static class Worker extends WorkerBuildingModule {
        Worker() {
            super(job, Skill.Strength, Skill.Knowledge, true, warehouse -> warehouse.getBuildingLevel() >= UNLOCK_LEVEL ? 1 : 0);
        }

        /** The manager never asks for anything, and the warehouse already answers requests its own way. */
        @Override
        public List<IRequestResolver<?>> createResolvers() {
            return List.of();
        }
    }
}
