package studio.boloto.vatracolonies.fighting;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.entity.ai.attribute.EpicFightAttributes;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Sprinting and jumping use Epic Fight's stamina. The server takes it; the player's own game sees the same number and stops the
 * sprint by itself (LocalPlayerMixin), so nothing is corrected afterwards.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Stamina {
    private static final int STEP = 5; // each change is a message to every player nearby

    private static final int JUMP_REST = 20;
    private static final Map<Player, Integer> REST_UNTIL = new WeakHashMap<>(); // server only, in the player's ticks
    private static boolean tired; // the local player

    private Stamina() {}

    private static boolean free(Player player) {
        return player.isCreative() || player.isSpectator() || player.getAbilities().flying || player.isPassenger()
                || player.isFallFlying() || player.isInWater() || player instanceof FakePlayer;
    }

    private static PlayerPatch<?> patch(Player player) {
        return EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
    }

    /** Full stamina without any skills or jewellery. */
    private static double normal(Player player) {
        AttributeInstance most = player.getAttribute(EpicFightAttributes.MAX_STAMINA.get());
        return most == null ? 0 : most.getBaseValue();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        int ticks = FightConfig.sprintTicks();
        if (ticks == 0 || !player.isSprinting() || free(player)) return;
        REST_UNTIL.put(player, player.tickCount + Math.max(1, FightConfig.restTicks()));
        if (player.tickCount % STEP == 0) take(player, normal(player) * STEP / ticks);
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || free(player) || FightConfig.jumpCost() <= 0) return;
        take(player, normal(player) * FightConfig.jumpCost());
        // Epic Fight gives this back within a few ticks, so without a pause hopping along would cost nothing
        REST_UNTIL.merge(player, player.tickCount + JUMP_REST, Math::max);
    }

    private static void take(ServerPlayer player, double amount) {
        PlayerPatch<?> patch = patch(player);
        if (patch != null && amount > 0) patch.setStamina((float) Math.max(0, patch.getStamina() - amount));
    }

    /** No stamina comes back during a sprint and shortly after, or right after a jump. */
    public static boolean recovers(Player player) {
        Integer until = REST_UNTIL.get(player);
        return until == null || player.tickCount > until || until - player.tickCount > 72000; // the count starts over after a death
    }

    /** For the player's own game: too tired to sprint, until some stamina is back. */
    public static boolean tired(Player player) {
        if (FightConfig.sprintTicks() == 0 || free(player)) return false;
        PlayerPatch<?> patch = patch(player);
        if (patch == null || patch.getMaxStamina() <= 0) return false;
        float left = patch.getStamina() / patch.getMaxStamina();
        if (left < .001F) tired = true;
        else if (left >= FightConfig.sprintAgain()) tired = false;
        return tired;
    }
}
