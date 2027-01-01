package studio.boloto.vatracolonies.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** What the rider sees and hears of the speed, and how mounts and riders lean. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class FlightView {
    private static float rush, rushO; // 0 at cruising speed, 1 in a full dive
    private static Wind wind;
    private static float kick, kickO, hurry, hurryO; // the jolt of a big wing beat, and how much a burst pulls the view wide
    private static int gallop;

    private FlightView() {}

    private static LivingEntity mount() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof FlyingBody && player.getVehicle() instanceof LivingEntity mount ? mount : null;
    }

    /** How much wider the view is now. */
    public static float wide() {
        return (Math.min(1, rush) + hurry) * FlightConfig.fov();
    }

    /** A jolt for whoever rides it. ticks: how long a gallop lasts, 0 in the air. */
    public static void kick(LivingEntity mount, float strength, int ticks) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.getVehicle() != mount) return;
        kick = Math.max(kick, strength);
        gallop = Math.max(gallop, ticks);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().isPaused()) return;
        rushO = rush;
        kickO = kick;
        kick = kick < .01F ? 0 : kick * .8F;
        hurryO = hurry;
        if (gallop > 0) gallop--;
        if (Minecraft.getInstance().player == null || Minecraft.getInstance().player.getVehicle() == null) gallop = 0;
        LivingEntity rides = mount();
        float pull = rides != null ? .75F * ((FlyingBody) rides).vatra$flight().motion.surge.now : 0;
        hurry += (Math.max(pull, gallop > 0 ? .5F : 0) - hurry) * .2F;
        LivingEntity mount = mount();
        float now = 0;
        if (mount != null && Flights.ours(mount) && ((FlyingBody) mount).vatra$flight().flying) {
            FlightModel.Creature creature = Flights.creature(mount);
            FlightModel model = ((FlyingBody) mount).vatra$flight().model;
            double speed = 20 * Math.sqrt(model.x * model.x + model.y * model.y + model.z * model.z);
            now = (float) Mth.clamp((speed - creature.cruise() * .8) / (creature.dive() - creature.cruise() * .8), 0, 1);
            if (FlightConfig.sound() > 0 && (wind == null || wind.isStopped())) Minecraft.getInstance().getSoundManager().play(wind = new Wind());
        }
        rush += (now - rush) * .15F;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        float part = (float) event.getPartialTick(), jolt = Mth.lerp(part, kickO, kick) * FlightConfig.shake();
        if (jolt > .01F && Minecraft.getInstance().player != null) {
            float t = (Minecraft.getInstance().player.tickCount + part) * 2.3F;
            event.setPitch(event.getPitch() + jolt * 1.5F * Mth.sin(t * 1.7F));
            event.setYaw(event.getYaw() + jolt * .9F * Mth.sin(t * 1.3F + 2));
            event.setRoll(event.getRoll() + jolt * 1.6F * Mth.sin(t));
        }
        LivingEntity mount = mount();
        if (mount == null || FlightConfig.tilt() == 0) return;
        FlyingBody.Flight flight = ((FlyingBody) mount).vatra$flight();
        event.setRoll(event.getRoll() + Mth.lerp((float) event.getPartialTick(), flight.rollO, flight.roll) * FlightConfig.tilt());
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        float wide = (Mth.lerp((float) event.getPartialTick(), rushO, rush) + Mth.lerp((float) event.getPartialTick(), hurryO, hurry)) * FlightConfig.fov();
        if (wide > .001F && event.usedConfiguredFov()) event.setFOV(Math.min(event.getFOV() * (1 + wide), 150));
    }

    /** Before a creature is turned to where it faces: leans a mount into the turn. */
    public static void lean(LivingEntity drawn, PoseStack pose, float part) {
        if (!(drawn instanceof FlyingBody body)) return;
        body.vatra$flight().motion.origin.set(pose.last().pose()); // where its feet are, for the wing tips
        lean(drawn, drawn, pose, part);
    }

    /** Whoever sits on it leans along. x, y, z: where the rider is, seen from the camera. */
    public static void leanRider(Entity rider, PoseStack pose, double x, double y, double z, float part) {
        if (!(rider.getVehicle() instanceof FlyingBody) || !(rider.getVehicle() instanceof LivingEntity mount) || Flights.tipsItself(mount)) return; // a dragon draws its rider itself
        pose.translate(x, y, z);
        lean(rider, mount, pose, part);
        pose.translate(-x, -y, -z);
    }

    private static void lean(Entity drawn, LivingEntity mount, PoseStack pose, float part) {
        FlyingBody.Flight flight = ((FlyingBody) mount).vatra$flight();
        float roll = Mth.lerp(part, flight.rollO, flight.roll);
        float tip = Flights.tipsItself(mount) || !Flights.ours(mount) ? 0 : Mth.lerp(part, mount.xRotO, mount.getXRot()) * .7F * (1 - .7F * flight.motion.brace.at(part)) - 40 * flight.motion.brace.at(part);
        float heave = flight.motion.heave(part);
        if (Math.abs(roll) < .1F && Math.abs(tip) < .1F && heave == 0) return;
        float turn = 180 - Mth.rotLerp(part, mount.yBodyRotO, mount.yBodyRot);
        double middle = mount.getBbHeight() * .5 + Mth.lerp(part, mount.yOld, mount.getY()) - Mth.lerp(part, drawn.yOld, drawn.getY());
        pose.translate(0, middle + heave, 0);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.ZP.rotationDegrees(-roll));
        pose.mulPose(Axis.XP.rotationDegrees(-tip));
        pose.mulPose(Axis.YP.rotationDegrees(-turn));
        pose.translate(0, -middle, 0);
    }

    /** The elytra's wind, by speed. */
    private static final class Wind extends AbstractTickableSoundInstance {
        Wind() {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            volume = .01F;
        }

        @Override
        public void tick() {
            LivingEntity mount = mount();
            if (mount == null || rush < .01F && !((FlyingBody) mount).vatra$flight().flying) {
                stop();
                return;
            }
            volume = Math.max(.01F, (.12F + .88F * rush) * FlightConfig.sound() * (((FlyingBody) mount).vatra$flight().flying ? 1 : .1F));
            pitch = .8F + .5F * rush;
        }
    }
}
