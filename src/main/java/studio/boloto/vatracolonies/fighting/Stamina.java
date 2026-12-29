package studio.boloto.vatracolonies.fighting;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.entity.ai.attribute.EpicFightAttributes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sprinting and jumping use Epic Fight's stamina. The server takes it; the player's own game sees the same number and stops the
 * sprint by itself (LocalPlayerMixin), so nothing is corrected afterwards.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class Stamina {
    private static final int STEP = 5; // each change is a message to every player nearby

    private static final int SAME_RUN = 10; // a sprint that breaks off for a moment (a wall, a turn) isn't started anew
    /** Server only: the last tick of each player's sprint. */
    private static final Map<UUID, Integer> RAN = new HashMap<>();
    /** Server only, in the server's ticks: a player's own count starts over after a death, and nothing would come back for as long as that life had lasted. */
    private static final Map<UUID, Integer> REST_UNTIL = new HashMap<>();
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
        int now = player.server.getTickCount();
        Integer ran = RAN.put(player.getUUID(), now);
        if (ran == null || now - ran > SAME_RUN) take(player, normal(player) * FightConfig.startCost());
        rest(player);
        if (player.tickCount % STEP == 0) take(player, normal(player) * (1 - FightConfig.startCost()) * STEP / ticks);
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || free(player) || FightConfig.jumpCost() <= 0) return;
        take(player, normal(player) * FightConfig.jumpCost());
        rest(player); // Epic Fight gives it back within a few ticks, so without a pause hopping along would cost nothing
    }

    private static void rest(ServerPlayer player) {
        REST_UNTIL.put(player.getUUID(), player.server.getTickCount() + Math.max(1, FightConfig.restTicks()));
    }

    private static void take(ServerPlayer player, double amount) {
        PlayerPatch<?> patch = patch(player);
        if (patch != null && amount > 0) patch.setStamina((float) Math.max(0, patch.getStamina() - amount));
    }

    /** No stamina comes back during a sprint or jump and for a while after. */
    public static boolean recovers(Player player) {
        if (!(player instanceof ServerPlayer known)) return true;
        Integer until = REST_UNTIL.get(player.getUUID());
        return until == null || known.server.getTickCount() > until;
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        REST_UNTIL.remove(event.getEntity().getUUID());
        RAN.remove(event.getEntity().getUUID());
    }

    /** Epic Fight starts a new life with none. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        PlayerPatch<?> patch = patch(event.getEntity());
        if (patch != null) patch.setStamina(patch.getMaxStamina());
    }

    /** The next world counts from 0 again. */
    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        REST_UNTIL.clear();
        RAN.clear();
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
