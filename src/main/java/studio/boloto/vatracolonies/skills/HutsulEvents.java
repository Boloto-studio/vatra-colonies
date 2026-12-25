package studio.boloto.vatracolonies.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.BonemealEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class HutsulEvents {
    // 3600 experience is about one minute of steady work, see drafts/skill-trees/build.py in the workspace
    private static final int XP_ORE = 450, XP_CROP = 60, XP_FISH = 1500;
    private static final int FULL_ORES = 40; // ores at full experience per ten minutes, a quarter after that
    private static final long TEN_MINUTES = 12000;
    private static final UUID WEATHER = UUID.fromString("0d3e5c0e-6a55-4d0b-9d0e-5f5b8f6f7a11");
    private static final Map<Player, Deque<Long>> ORES = new WeakHashMap<>();

    private HutsulEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        BlockState state = event.getState();
        if (state.is(Tags.Blocks.ORES)) {
            // with Silk Touch the same ore could be placed and mined again
            if (!player.hasCorrectToolForDrops(state)
                    || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, player.getMainHandItem()) > 0) return;
            long now = player.level().getGameTime();
            Deque<Long> recent = ORES.computeIfAbsent(player, p -> new ArrayDeque<>());
            while (!recent.isEmpty() && now - recent.peekFirst() > TEN_MINUTES) recent.removeFirst();
            boolean full = recent.size() < FULL_ORES;
            if (full) recent.addLast(now);
            Skills.addExperience(player, Skills.HUTSUL, full ? XP_ORE : XP_ORE / 4);
        } else if (HarvestModifier.isRipeCrop(state)) {
            Skills.addExperience(player, Skills.HUTSUL, XP_CROP);
        }
    }

    @SubscribeEvent
    public static void onFished(ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Skills.addExperience(player, Skills.HUTSUL, XP_FISH);
    }

    /** Green Thumb: 1 in 4 bone meal isn't used up. The game takes one right after this, so give one first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBonemeal(BonemealEvent event) {
        BlockState state = event.getBlock();
        if (Skills.has(event.getEntity(), Skills.GREEN_THUMB) && state.getBlock() instanceof BonemealableBlock plant
                && plant.isValidBonemealTarget(event.getLevel(), event.getPos(), state, false)
                && event.getEntity().getRandom().nextInt(4) == 0) {
            event.getStack().grow(1);
        }
    }

    /** Patient Angler: like one more level of Lure. */
    @SubscribeEvent
    public static void onCast(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof FishingHook hook && Skills.has(hook.getPlayerOwner(), Skills.PATIENT_ANGLER)) {
            int lure = ObfuscationReflectionHelper.getPrivateValue(FishingHook.class, hook, "f_37097_");
            ObfuscationReflectionHelper.setPrivateValue(FishingHook.class, hook, Math.min(lure + 1, 5), "f_37097_");
        }
    }

    /** Child of the Carpathians: weather can't hurt, but lava close by and the Nether still can. */
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        boolean safe = Skills.has(player, Skills.CHILD_OF_THE_CARPATHIANS)
                && !player.level().dimensionType().ultraWarm() && !lavaNear(player);
        shield(player, "cold_dampening", safe);
        shield(player, "heat_dampening", safe);
    }

    private static boolean lavaNear(ServerPlayer player) {
        for (BlockPos pos : BlockPos.withinManhattan(player.blockPosition(), 3, 2, 3)) {
            if (player.level().getFluidState(pos).is(FluidTags.LAVA)) return true;
        }
        return false;
    }

    private static void shield(ServerPlayer player, String name, boolean on) {
        Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("cold_sweat", name));
        AttributeInstance value = attribute == null ? null : player.getAttribute(attribute);
        if (value == null || (value.getModifier(WEATHER) != null) == on) return;
        if (on) value.addTransientModifier(new AttributeModifier(WEATHER, "Vatra weather", 1, AttributeModifier.Operation.ADDITION));
        else value.removeModifier(WEATHER);
    }

    /** The game drops a player's tags on death, so carry the skills over. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        event.getOriginal().getTags().stream().filter(t -> t.startsWith("vatra.skill.")).forEach(event.getEntity()::addTag);
    }
}
