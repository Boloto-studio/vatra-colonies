package studio.boloto.vatracolonies.mounts;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.flight.FlightConfig;

/**
 * Every animal that a player steers has stamina for short bursts: a gallop on the ground, a few huge wing beats in the air. It never slows anyone down when it
 * runs out. The server keeps count and decides; a flying mount is moved by its rider's own game, so that one only gets told that a burst began.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class MountBoost {
    private static final UUID GALLOP = UUID.fromString("6f0a3a52-1d2e-4f0c-9d3b-5d9a5f2f7c11");
    private static final Map<LivingEntity, Breath> BREATHS = new HashMap<>();

    private MountBoost() {}

    private static final class Breath {
        float left;
        int burst, rest, quiet;
        float sent = -1;
    }

    /** No two are alike: how much stamina this one has, and how strong its bursts are. It never changes for the same animal. */
    public static float endurance(LivingEntity mount) {
        return 100 + 25 * spread(mount.getUUID().getLeastSignificantBits());
    }

    public static float power(LivingEntity mount) {
        return 1 + .12F * spread(mount.getUUID().getMostSignificantBits());
    }

    private static float spread(long bits) {
        long mixed = (bits ^ bits >>> 33) * 0xff51afd7ed558ccdL;
        return ((mixed >>> 40) % 2001) / 1000F - 1;
    }

    /** Animals the player really steers, also pigs and striders. Not boats, carts or a seat behind somebody. */
    public static LivingEntity steered(Player player) {
        return player != null && player.getVehicle() instanceof LivingEntity mount && mount.isAlive() && mount.getControllingPassenger() == player ? mount : null;
    }

    public static void asked(ServerPlayer rider) {
        LivingEntity mount = steered(rider);
        if (mount == null || !FlightConfig.boosts()) return;
        Breath breath = BREATHS.computeIfAbsent(mount, MountBoost::fresh);
        float cost = FlightConfig.boostCost();
        if (breath.burst > 4 || breath.left < cost) return; // the next one may follow right after
        breath.left -= cost;
        breath.burst = (int) (20 * FlightConfig.boostSeconds(FlightConfig.flyer(mount)));
        breath.rest = (int) (20 * FlightConfig.boostRest());
        AttributeInstance speed = mount.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(GALLOP);
            speed.addTransientModifier(new AttributeModifier(GALLOP, "vatra burst", FlightConfig.gallop() * power(mount), AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        breath.sent = breath.left;
        Network.sendAround(mount, new Network.MountBreath(mount.getId(), breath.left, endurance(mount), breath.burst));
    }

    private static Breath fresh(LivingEntity mount) {
        Breath breath = new Breath();
        breath.left = endurance(mount);
        return breath;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (Iterator<Map.Entry<LivingEntity, Breath>> it = BREATHS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Breath> entry = it.next();
            LivingEntity mount = entry.getKey();
            Breath breath = entry.getValue();
            boolean ridden = mount.getControllingPassenger() instanceof ServerPlayer;
            if (breath.burst > 0 && (--breath.burst == 0 || !ridden)) {
                breath.burst = 0;
                AttributeInstance speed = mount.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null) speed.removeModifier(GALLOP);
            }
            float most = endurance(mount);
            if (breath.rest > 0) breath.rest--;
            else breath.left = Math.min(most, breath.left + most / (20 * FlightConfig.boostRefill()));
            if (mount.isRemoved() || !ridden && breath.burst == 0 && breath.left >= most) {
                it.remove();
                continue;
            }
            if (ridden && ++breath.quiet >= 5 && Math.abs(breath.left - breath.sent) > .01F) {
                breath.quiet = 0;
                breath.sent = breath.left;
                Network.sendTo((ServerPlayer) mount.getControllingPassenger(), new Network.MountBreath(mount.getId(), breath.left, most, 0));
            }
        }
    }

    /** So that the bar is right from the first moment. */
    @SubscribeEvent
    public static void onPlayer(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer rider) || rider.tickCount % 10 != 0) return;
        LivingEntity mount = steered(rider);
        if (mount != null && FlightConfig.boosts()) BREATHS.computeIfAbsent(mount, MountBoost::fresh);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        BREATHS.clear();
    }

    public static float clampShare(float left, float most) {
        return most <= 0 ? 0 : Mth.clamp(left / most, 0, 1);
    }
}
