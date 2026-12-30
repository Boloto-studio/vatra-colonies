package studio.boloto.vatracolonies.tavern;

import com.ldtteam.structurize.blockentities.interfaces.IBlueprintDataProviderBE;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IVisitorData;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.entity.ai.statemachine.states.IState;
import com.minecolonies.api.research.util.ResearchConstants;
import com.minecolonies.core.colony.buildings.modules.TavernBuildingModule;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.other.SittingEntity;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.world.WorldConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * In the evening some citizens go to the tavern instead of straight to bed, sit there with a mug and go home a few hours later.
 * Who goes is decided once per evening and city. Each guest has a seat of their own, so there are never more guests than seats.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Evenings {
    /** The citizen is on the way to the tavern or sitting in it. */
    public enum Out implements IState { OUT }

    /** From this many seated guests on, they sing. */
    private static final int SINGERS = 3;
    private static final int FROM = 12000, EARLIEST_HOME = 14500, LATEST_HOME = 17000;
    /** Ticks after the start of the server until who goes out is decided. */
    private static final int SETTLED = 400;
    private static final String MUG = "VatraEvening";
    private static final double FARTHEST = 120, HEARD = 64;

    private record City(ResourceKey<Level> world, int id) {}

    private static final class Guest {
        final IBuilding tavern;
        /** Where to sit, or null for the shynkar, who stays at the bar. */
        final BlockPos seat;
        final int home;
        boolean here;

        Guest(IBuilding tavern, BlockPos seat, int home) {
            this.tavern = tavern;
            this.seat = seat;
            this.home = home;
        }
    }

    private static final class Evening {
        final long day;
        final Map<Integer, Guest> guests = new HashMap<>();
        final Map<BlockPos, Long> sung = new HashMap<>();

        Evening(long day) {
            this.day = day;
        }
    }

    private static final Map<City, Evening> EVENINGS = new HashMap<>();

    private Evenings() {}

    /** What this citizen does now if it's an evening at the tavern, or null for an ordinary evening. */
    public static IState decide(EntityCitizen citizen) {
        IState out = evening(citizen);
        // The world was closed, or this part of it, while they sat there: guests forget the evening but not the mug
        if (out == null && citizen.getMainHandItem().getTagElement(MUG) != null) citizen.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        return out;
    }

    private static IState evening(EntityCitizen citizen) {
        ICitizenData data = citizen.getCitizenData();
        if (data == null || citizen.level().isClientSide) return null;
        IColony colony = data.getColony();
        City city = new City(colony.getDimension(), colony.getID());
        int time = (int) (citizen.level().getDayTime() % 24000), later = later(colony);
        Evening evening = EVENINGS.get(city);
        if (time < FROM + later || time >= LATEST_HOME + later) {
            if (evening != null && evening.guests.containsKey(data.getId())) leave(citizen, evening);
            return null;
        }
        long day = citizen.level().getDayTime() / 24000;
        if (evening == null || evening.day != day) {
            if (citizen.level().getServer().getTickCount() < SETTLED) return null; // most people aren't loaded yet
            if (evening != null) for (int id : List.copyOf(evening.guests.keySet())) {
                ICitizenData old = colony.getCitizenManager().getCivilian(id);
                if (old != null && old.getEntity().orElse(null) instanceof EntityCitizen guest) leave(guest, evening);
            }
            EVENINGS.put(city, evening = plan(colony, day, later));
        }
        Guest guest = evening.guests.get(data.getId());
        if (guest == null) return null;
        if (time >= guest.home || !feelsLikeIt(citizen, data) || colony.getRaiderManager().isRaided()) {
            leave(citizen, evening);
            return null;
        }
        return Out.OUT;
    }

    /** Runs once a second while the citizen is out. */
    public static IState tick(EntityCitizen citizen) {
        ICitizenData data = citizen.getCitizenData();
        Evening evening = data == null ? null : EVENINGS.get(new City(data.getColony().getDimension(), data.getColony().getID()));
        Guest guest = evening == null ? null : evening.guests.get(data.getId());
        if (guest == null) return Out.OUT;
        if (guest.seat == null) {
            EntityNavigationUtils.walkToPos(citizen, guest.tavern.getPosition(), 3, true);
        } else if (citizen.isPassenger()) {
            guest.here = true;
            sit(citizen, guest, evening);
        } else if (EntityNavigationUtils.walkToPos(citizen, guest.seat, 2, true)) {
            if (!citizen.level().getEntitiesOfClass(SittingEntity.class, new AABB(guest.seat).inflate(0.2, 1, 0.2)).isEmpty()) {
                leave(citizen, evening); // a traveller was quicker
                return Out.OUT;
            }
            SittingEntity.sitDown(guest.seat, citizen, 24000);
            citizen.setItemSlot(EquipmentSlot.MAINHAND, mug(citizen));
        }
        return Out.OUT;
    }

    private static void sit(EntityCitizen citizen, Guest guest, Evening evening) {
        if (citizen.getRandom().nextInt(20) == 0) {
            citizen.swing(InteractionHand.MAIN_HAND);
            citizen.playSound(SoundEvents.GENERIC_DRINK, 0.4F, 0.8F + citizen.getRandom().nextFloat() * 0.3F);
        }
        BlockPos tavern = guest.tavern.getPosition();
        long now = citizen.level().getGameTime();
        if (now - evening.sung.getOrDefault(tavern, 0L) < 60) return;
        evening.sung.put(tavern, now);
        if (evening.guests.values().stream().filter(g -> g.here && g.tavern == guest.tavern).count() < SINGERS) return;
        var song = new Song(guest.seat, evening.day * 31 + tavern.hashCode());
        for (ServerPlayer player : (List<ServerPlayer>) (List<?>) citizen.level().players())
            if (player.blockPosition().closerThan(tavern, HEARD)) Network.sendTo(player, song);
    }

    /** To the client every three seconds while people sing: where, and which order the songs come in. */
    public record Song(BlockPos from, long order) {}

    private static void leave(EntityCitizen citizen, Evening evening) {
        Guest guest = evening.guests.remove(citizen.getCitizenData().getId());
        if (guest == null || guest.seat == null) return;
        if (citizen.getVehicle() instanceof SittingEntity) citizen.stopRiding();
        if (guest.here || !citizen.getMainHandItem().isEmpty()) citizen.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    private static Evening plan(IColony colony, long day, int later) {
        Evening evening = new Evening(day);
        double share = WorldConfig.TAVERN_SHARE.get();
        if (share <= 0 || colony.getRaiderManager().isRaided()) return evening;
        var random = colony.getWorld().random;
        List<BlockPos> seats = new ArrayList<>();
        Map<BlockPos, IBuilding> taverns = new HashMap<>();
        for (IBuilding building : colony.getBuildingManager().getBuildings().values()) {
            if (building.getBuildingLevel() < 1 || !building.hasModule(TavernBuildingModule.class) || !colony.getWorld().isLoaded(building.getPosition())) continue;
            for (BlockPos seat : seats(colony, building)) if (taverns.put(seat, building) == null) seats.add(seat);
        }
        if (seats.isEmpty()) return evening;
        List<ICitizenData> all = new ArrayList<>();
        int adults = 0;
        for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
            if (data.isChild()) continue;
            adults++;
            if (data.getHomeBuilding() == null || data.getJob() instanceof AbstractJobGuard || data.getJob() instanceof ShynkarJob) continue;
            if (data.getEntity().orElse(null) instanceof EntityCitizen citizen && feelsLikeIt(citizen, data)) all.add(data);
        }
        Collections.shuffle(all, new java.util.Random(random.nextLong()));
        Collections.shuffle(seats, new java.util.Random(random.nextLong()));
        int places = Math.min(seats.size(), (int) Math.ceil(adults * share));
        for (ICitizenData data : all) {
            if (evening.guests.size() >= places) break;
            for (int i = 0; i < seats.size(); i++) {
                BlockPos seat = seats.get(i);
                if (!data.getHomeBuilding().getPosition().closerThan(seat, FARTHEST)) continue;
                evening.guests.put(data.getId(), new Guest(taverns.get(seat), seat, later + EARLIEST_HOME + random.nextInt(LATEST_HOME - EARLIEST_HOME)));
                seats.remove(i);
                break;
            }
        }
        // Whoever serves stays until the last guest is gone
        for (ICitizenData data : colony.getCitizenManager().getCitizens()) {
            if (!(data.getJob() instanceof ShynkarJob) || data.getWorkBuilding() == null) continue;
            evening.guests.values().stream().filter(g -> g.tavern == data.getWorkBuilding()).mapToInt(g -> g.home).max()
                    .ifPresent(last -> evening.guests.put(data.getId(), new Guest(data.getWorkBuilding(), null, last)));
        }
        return evening;
    }

    /** The seats marked in the tavern's plan that no traveller has taken. */
    private static List<BlockPos> seats(IColony colony, IBuilding tavern) {
        if (!(colony.getWorld().getBlockEntity(tavern.getPosition()) instanceof IBlueprintDataProviderBE plan)) return List.of();
        Set<BlockPos> marked = plan.getWorldTagNamePosMap().getOrDefault("sit", Set.of());
        List<BlockPos> free = new ArrayList<>(marked);
        for (int id : tavern.getFirstModuleOccurance(TavernBuildingModule.class).getExternalCitizens()) {
            IVisitorData traveller = (IVisitorData) colony.getVisitorManager().getVisitor(id);
            if (traveller != null) free.remove(traveller.getSittingPosition());
        }
        return free;
    }

    private static boolean feelsLikeIt(EntityCitizen citizen, ICitizenData data) {
        return !citizen.isBaby() && !citizen.getCitizenSleepHandler().isAsleep() && data.getSaturation() > 6 && !data.getCitizenDiseaseHandler().isSick()
                && !data.getCitizenDiseaseHandler().isHurt() && !data.getCitizenMournHandler().isMourning();
    }

    /** Cities that know how to work longer also go out later. */
    private static int later(IColony colony) {
        return (int) (colony.getResearchManager().getResearchEffects().getEffectStrength(ResearchConstants.WORK_LONGER) * 1000);
    }

    private static ItemStack mug(EntityCitizen citizen) {
        String[] beers = {"beer_mug", "beer_mug_apple_lambic", "beer_mug_sweet_berry_kriek", "beer_mug_pumpkin_kvass"};
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("drinkbeer", beers[citizen.getRandom().nextInt(beers.length)]));
        if (item == null) return ItemStack.EMPTY;
        ItemStack mug = new ItemStack(item);
        mug.getOrCreateTagElement(MUG);
        return mug;
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        EVENINGS.clear();
    }
}
