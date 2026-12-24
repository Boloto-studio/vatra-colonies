package studio.boloto.vatracolonies.warehouse;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IAltersRequiredItems;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.requestable.IDeliverable;
import com.minecolonies.api.colony.requestsystem.requestable.deliveryman.Delivery;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingWareHouse;
import com.minecolonies.core.colony.requestsystem.management.IStandardRequestManager;
import com.minecolonies.api.tileentities.AbstractTileEntityRack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** A look at one warehouse: what's in the racks, what couriers are coming for, and what should be packed or unpacked next. */
public final class Packing {
    /** Turn {@code from} into {@code to}, {@code times} times. The manager walks to {@code rack} for it. */
    public record Task(PackingRecipes.Pack pack, boolean unpack, int times, BlockPos rack) {
        Item from() {
            return unpack ? pack.packed() : pack.loose();
        }

        int fromCount() {
            return unpack ? 1 : pack.count();
        }

        ItemStack to() {
            return unpack ? new ItemStack(pack.loose(), pack.count()) : new ItemStack(pack.packed());
        }

        boolean sameAs(Task other) {
            return other != null && other.unpack == unpack && other.pack.equals(pack);
        }
    }

    private final BuildingWareHouse warehouse;
    private final IColony colony;
    private final PackingRecipes recipes;
    private final Map<BlockPos, IItemHandlerModifiable> racks = new LinkedHashMap<>();
    /** Items per rack that nobody is coming to collect. */
    private final Map<Item, Map<BlockPos, Integer>> free = new HashMap<>();
    /** Requests nobody could fill yet. */
    private final List<IDeliverable> unmet = new ArrayList<>();

    public Packing(BuildingWareHouse warehouse) {
        this.warehouse = warehouse;
        this.colony = warehouse.getColony();
        Level level = colony.getWorld();
        this.recipes = PackingRecipes.of(level);

        for (BlockPos pos : warehouse.getContainers()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof AbstractTileEntityRack rack) {
                racks.put(pos.immutable(), rack.getInventory());
                for (int slot = 0; slot < rack.getInventory().getSlots(); slot++) {
                    ItemStack stack = rack.getInventory().getStackInSlot(slot);
                    if (isPlain(stack)) add(stack.getItem(), pos.immutable(), stack.getCount());
                }
            }
        }

        IStandardRequestManager manager = (IStandardRequestManager) colony.getRequestManager();
        for (IRequest<?> request : manager.getRequestIdentitiesDataStore().getIdentities().values()) {
            if (request.getRequest() instanceof Delivery delivery) {
                BlockPos start = delivery.getStart().getInDimensionLocation();
                if (racks.containsKey(start)) add(delivery.getStack().getItem(), start, -delivery.getStack().getCount());
            }
        }
        Stream.concat(manager.getPlayerResolver().getAllAssignedRequests().stream(),
                manager.getRetryingRequestResolver().getAllAssignedRequests().stream()).distinct().forEach(token -> {
            IRequest<?> request = manager.getRequestForToken((IToken<?>) token);
            if (request != null && request.getRequest() instanceof IDeliverable wanted && !isFromWarehouse(request)) unmet.add(wanted);
        });
    }

    private static boolean isPlain(ItemStack stack) {
        return !stack.isEmpty() && !stack.hasTag();
    }

    private void add(Item item, BlockPos rack, int count) {
        free.computeIfAbsent(item, i -> new LinkedHashMap<>()).merge(rack, count, Integer::sum);
    }

    /** A warehouse asking for its own minimum stock isn't someone waiting for a delivery. */
    private boolean isFromWarehouse(IRequest<?> request) {
        IBuilding building = colony.getBuildingManager().getBuilding(request.getRequester().getLocation().getInDimensionLocation());
        return building instanceof BuildingWareHouse;
    }

    private int freeCount(Item item) {
        return free.getOrDefault(item, Map.of()).values().stream().mapToInt(count -> Math.max(0, count)).sum();
    }

    /** What to do now, or null. Someone waiting for loose items comes before tidying up. */
    @Nullable
    public Task next() {
        for (IDeliverable wanted : unmet) {
            Task task = unpackFor(wanted);
            if (task != null) return task;
        }
        Task best = null;
        for (PackingRecipes.Pack pack : recipes.pack.values()) {
            int times = timesToPack(pack);
            if (times > 0 && (best == null || times * pack.count() > best.times() * best.pack().count())) {
                BlockPos rack = fullestRack(pack.loose());
                if (rack != null) best = new Task(pack, false, times, rack);
            }
        }
        return best;
    }

    private int timesToPack(PackingRecipes.Pack pack) {
        int loose = freeCount(pack.loose());
        if (loose < pack.count()) return 0;
        ItemStack stack = new ItemStack(pack.loose());
        if (WarehouseManager.isPackingOff(warehouse, stack)) return 0;

        int keep = WarehouseManager.looseStacksToKeep(warehouse) * stack.getMaxStackSize();
        int[] minimumStock = {0};
        for (IAltersRequiredItems module : warehouse.getModulesByType(IAltersRequiredItems.class)) {
            module.alterItemsToBeKept((matches, count, inventory) -> {
                if (matches.test(stack)) minimumStock[0] = Math.max(minimumStock[0], count);
            });
        }
        long waitedFor = unmet.stream().filter(wanted -> wanted.matches(stack)).mapToLong(IDeliverable::getCount).sum();
        return (int) Math.max(0, (loose - Math.max(keep, minimumStock[0]) - waitedFor) / pack.count());
    }

    @Nullable
    private Task unpackFor(IDeliverable wanted) {
        for (Map.Entry<Item, List<PackingRecipes.Pack>> entry : recipes.unpack.entrySet()) {
            ItemStack loose = new ItemStack(entry.getKey());
            if (!wanted.matches(loose)) continue;
            int have = freeCount(loose.getItem()) + inOtherWarehouses(wanted);
            int minimum = Math.max(1, wanted.getMinimumCount());
            if (have >= minimum) continue;
            for (PackingRecipes.Pack pack : entry.getValue()) {
                Task task = unpack(pack, wanted.getCount() - have, minimum - have, 0);
                if (task != null) return task;
            }
        }
        return null;
    }

    /** Unpacks enough for {@code count} items, if that gives at least {@code minimum}. Blocks may first have to become ingots. */
    @Nullable
    private Task unpack(PackingRecipes.Pack pack, int count, int minimum, int depth) {
        int needed = divideUp(count, pack.count());
        int minimumNeeded = divideUp(minimum, pack.count());
        int packed = freeCount(pack.packed());
        if (packed >= minimumNeeded) {
            BlockPos rack = fullestRack(pack.packed());
            return rack == null ? null : new Task(pack, true, Math.min(needed, packed), rack);
        }
        if (depth < 2) {
            for (PackingRecipes.Pack bigger : recipes.unpack.getOrDefault(pack.packed(), List.of())) {
                Task task = unpack(bigger, needed - packed, minimumNeeded - packed, depth + 1);
                if (task != null) return task;
            }
        }
        return null;
    }

    private static int divideUp(int a, int b) {
        return (a + b - 1) / b;
    }

    private int inOtherWarehouses(IDeliverable wanted) {
        int count = 0;
        for (IBuilding building : colony.getBuildingManager().getBuildings().values()) {
            if (building == warehouse || !(building instanceof BuildingWareHouse)) continue;
            for (BlockPos pos : building.getContainers()) {
                if (colony.getWorld().isLoaded(pos) && colony.getWorld().getBlockEntity(pos) instanceof AbstractTileEntityRack rack) {
                    count += rack.getItemCount(wanted::matches);
                }
            }
        }
        return count;
    }

    @Nullable
    private BlockPos fullestRack(Item item) {
        return free.getOrDefault(item, Map.of()).entrySet().stream().filter(e -> e.getValue() > 0)
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    /** Does up to {@code task.times()} conversions straight in the racks, so nothing can get lost on the way. Returns how many worked. */
    public int run(Task task) {
        int done = 0;
        while (done < task.times() && convert(task, 1)) done++;
        // In a full warehouse, 9 items out of a stack don't free a slot, but a whole batch can.
        if (done == 0 && !task.unpack() && task.times() > 1 && convert(task, task.times())) done = task.times();
        return done;
    }

    private boolean convert(Task task, int times) {
        record Slot(BlockPos rack, IItemHandlerModifiable inventory, int slot, int count) {}
        List<Slot> slots = new ArrayList<>();
        Map<BlockPos, Integer> available = free.getOrDefault(task.from(), Map.of());
        for (BlockPos pos : available.keySet()) {
            IItemHandlerModifiable inventory = racks.get(pos);
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                ItemStack stack = inventory.getStackInSlot(slot);
                if (isPlain(stack) && stack.is(task.from())) slots.add(new Slot(pos, inventory, slot, stack.getCount()));
            }
        }
        slots.sort(Comparator.comparingInt(Slot::count)); // Small stacks first, that frees slots sooner

        List<Slot> taken = new ArrayList<>();
        Map<BlockPos, Integer> left = new HashMap<>(available);
        int missing = task.fromCount() * times;
        for (Slot slot : slots) {
            int count = Math.min(missing, Math.min(slot.count(), left.get(slot.rack())));
            if (count <= 0) continue;
            taken.add(new Slot(slot.rack(), slot.inventory(), slot.slot(), count));
            left.merge(slot.rack(), -count, Integer::sum);
            missing -= count;
        }
        if (missing > 0) return false;

        ItemStack to = task.to();
        to.setCount(to.getCount() * times);
        if (to.getCount() > to.getMaxStackSize()) return false;
        for (Slot t : taken) t.inventory().extractItem(t.slot(), t.count(), false);
        if (!hasRoom(to)) {
            for (Slot t : taken) t.inventory().insertItem(t.slot(), new ItemStack(task.from(), t.count()), false);
            return false;
        }
        available.putAll(left);
        // Putting it down can hand it to a waiting courier, so it isn't counted as free again until the next look around.
        insert(to, task.rack(), false);
        return true;
    }

    private boolean hasRoom(ItemStack stack) {
        return insert(stack, null, true).isEmpty();
    }

    /** Fills up existing stacks first, then the nearest free slot. */
    private ItemStack insert(ItemStack stack, @Nullable BlockPos first, boolean simulate) {
        List<IItemHandlerModifiable> order = new ArrayList<>(racks.values());
        IItemHandlerModifiable preferred = first == null ? null : racks.get(first);
        if (preferred != null && order.remove(preferred)) order.add(0, preferred);
        ItemStack left = stack;
        for (boolean onlyStacks : new boolean[]{true, false}) {
            for (IItemHandlerModifiable inventory : order) {
                for (int slot = 0; slot < inventory.getSlots(); slot++) {
                    if (left.isEmpty()) return left;
                    ItemStack there = inventory.getStackInSlot(slot);
                    if (onlyStacks ? !there.isEmpty() && ItemHandlerHelper.canItemStacksStack(there, left) : there.isEmpty()) {
                        left = inventory.insertItem(slot, left, simulate);
                    }
                }
            }
        }
        return left;
    }
}
