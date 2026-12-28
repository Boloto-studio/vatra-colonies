package studio.boloto.vatracolonies.world;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Emptying a village's chests makes the village angry. A chest counts if the world generated it with loot inside a village; that is noted
 * in the chest when it's first opened, because the loot table is gone afterwards. Anger is the villagers' own opinion of the player:
 * at -100 iron golems and recruits attack by themselves, prices go up, and it wears off in one or two game days.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class VillageChests {
    private static final String VILLAGE = "VatraVillage";
    private static final int ONE_THING = 4, AROUND = 48;
    /** Villagers' opinion right after a theft. A full day takes 50 off, so it lasts for more than one. */
    private static final int OPINION = -175;

    private record Clicked(BlockPos pos, long when) {}

    private record Open(int menu, RandomizableContainerBlockEntity chest, Map<Item, Integer> before) {}

    private static final Map<UUID, Clicked> CLICKED = new HashMap<>();
    private static final Map<UUID, Open> OPEN = new HashMap<>();

    private VillageChests() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onClick(final PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !watched(player)) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof RandomizableContainerBlockEntity chest)) return;
        note(player.serverLevel(), chest);
        CLICKED.put(player.getUUID(), new Clicked(event.getPos().immutable(), event.getLevel().getGameTime()));
    }

    @SubscribeEvent
    public static void onOpen(final PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        final Clicked clicked = CLICKED.remove(player.getUUID());
        if (clicked == null || player.level().getGameTime() - clicked.when > 5) return;
        if (player.level().getBlockEntity(clicked.pos) instanceof RandomizableContainerBlockEntity chest && chest.getPersistentData().contains(VILLAGE)) {
            OPEN.put(player.getUUID(), new Open(event.getContainer().containerId, chest, count(chest)));
        }
    }

    @SubscribeEvent
    public static void onClose(final PlayerContainerEvent.Close event) {
        final Open open = OPEN.get(event.getEntity().getUUID());
        if (open == null || open.menu != event.getContainer().containerId || !(event.getEntity() instanceof ServerPlayer player)) return;
        OPEN.remove(player.getUUID());
        if (open.chest.isRemoved()) return; // broken while it was open, which counted by itself
        final Map<Item, Integer> after = count(open.chest);
        int things = 0;
        for (final Map.Entry<Item, Integer> item : open.before.entrySet()) {
            things += things(item.getValue() - after.getOrDefault(item.getKey(), 0));
        }
        took(player, open.chest, things);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(final BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !watched(player)) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof RandomizableContainerBlockEntity chest)) return;
        note(player.serverLevel(), chest);
        if (!chest.getPersistentData().contains(VILLAGE)) return;
        chest.unpackLootTable(player);
        took(player, chest, count(chest).values().stream().mapToInt(VillageChests::things).sum());
    }

    @SubscribeEvent
    public static void onLogout(final PlayerEvent.PlayerLoggedOutEvent event) {
        CLICKED.remove(event.getEntity().getUUID());
        OPEN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopped(final ServerStoppedEvent event) {
        CLICKED.clear();
        OPEN.clear();
    }

    private static boolean watched(final Player player) {
        return WorldConfig.GUARD_CHESTS.get() && !player.isCreative() && !player.isSpectator();
    }

    private static int things(final int items) {
        return items <= 0 ? 0 : (items + ONE_THING - 1) / ONE_THING;
    }

    private static Map<Item, Integer> count(final Container chest) {
        final Map<Item, Integer> items = new HashMap<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            final ItemStack stack = chest.getItem(slot);
            if (!stack.isEmpty()) items.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return items;
    }

    /** Remembers in an unopened chest which village it belongs to, if any. */
    private static void note(final ServerLevel level, final RandomizableContainerBlockEntity chest) {
        if (chest.getPersistentData().contains(VILLAGE)) return;
        final String loot = chest.saveWithoutMetadata().getString(RandomizableContainerBlockEntity.LOOT_TABLE_TAG);
        if (loot.isEmpty()) return;
        final BlockPos pos = chest.getBlockPos();
        final StructureStart start = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        final long village;
        if (start.isValid()) village = start.getChunkPos().toLong();
        else if (loot.contains("village")) village = BlockPos.asLong(pos.getX() >> 7, 0, pos.getZ() >> 7); // a mod's village without the tag
        else return;
        chest.getPersistentData().putLong(VILLAGE, village);
        chest.setChanged();
    }

    private static void took(final ServerPlayer player, final RandomizableContainerBlockEntity chest, final int things) {
        if (things == 0 || !watched(player)) return;
        final ServerLevel level = player.serverLevel();
        final AABB around = new AABB(chest.getBlockPos()).inflate(AROUND, 24, AROUND);
        final List<Villager> villagers = level.getEntitiesOfClass(Villager.class, around, villager -> villager.isAlive() && !villager.isBaby());
        if (villagers.isEmpty()) return; // nobody left who could mind
        final double sum = VillageMemory.of(level).add(player.getUUID(), chest.getPersistentData().getLong(VILLAGE), things,
                level.getGameTime(), WorldConfig.FORGET_MINUTES.get() * 1200.0);
        if (sum > WorldConfig.ANGRY_AT.get()) {
            for (final Villager villager : villagers) {
                final int missing = villager.getPlayerReputation(player) - OPINION;
                if (missing > 0) villager.getGossips().add(player.getUUID(), GossipType.MAJOR_NEGATIVE, (missing + 4) / 5);
                level.broadcastEntityEvent(villager, (byte) 13); // angry clouds
            }
            callGuards(level, player, villagers, around);
            player.displayClientMessage(Component.translatable("vatracolonies.village.angry"), true);
            player.playNotifySound(SoundEvents.BELL_BLOCK, player.getSoundSource(), 1, 0.8f);
        } else if (sum > WorldConfig.WARN_AT.get()) {
            player.displayClientMessage(Component.translatable("vatracolonies.village.warning"), true);
            player.playNotifySound(SoundEvents.VILLAGER_NO, player.getSoundSource(), 1, 1);
        }
    }

    /**
     * Soldiers nobody hired can't hurt villagers. In Villager Recruits one stray arrow or wide swing is enough: from then on the guard takes
     * that villager for an enemy and hunts them down.
     */
    @SubscribeEvent
    public static void onAttack(final LivingAttackEvent event) {
        if (event.getEntity() instanceof Villager && event.getSource().getEntity() instanceof final Mob mob && Guards.isFree(mob)) event.setCanceled(true);
    }

    /** Fills the village up to the set number of guards. */
    private static void callGuards(final ServerLevel level, final Player player, final List<Villager> villagers, final AABB around) {
        final int wanted = WorldConfig.EXTRA_GUARDS.get();
        if (wanted == 0) return;
        final int here = level.getEntitiesOfClass(Mob.class, around, mob -> mob instanceof IronGolem || Guards.isFree(mob)).size();
        final List<Villager> farthest = villagers.stream().sorted(Comparator.comparingDouble(villager -> -villager.distanceToSqr(player))).toList();
        final String[] kinds = {"recruit", "recruit_shieldman", "bowman"};
        for (int i = here; i < wanted; i++) {
            final EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("recruits", kinds[i % kinds.length]));
            if (type == null || !ForgeRegistries.ENTITY_TYPES.containsKey(new ResourceLocation("recruits", kinds[i % kinds.length]))) return;
            final Entity guard = type.create(level);
            if (guard == null) return;
            final Villager from = farthest.get(i % farthest.size());
            guard.moveTo(from.getX(), from.getY(), from.getZ(), level.random.nextFloat() * 360, 0);
            try {
                guard.getClass().getMethod("initSpawn").invoke(guard); // gives them their equipment
            } catch (final ReflectiveOperationException e) {
                LogUtils.getLogger().warn("Couldn't equip a village guard", e);
                return;
            }
            level.addFreshEntity(guard);
        }
    }
}
