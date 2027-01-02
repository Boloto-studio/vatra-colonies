package studio.boloto.vatracolonies.flight;

import com.github.alexthe666.iceandfire.entity.EntityAmphithere;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityHippogryph;
import com.github.alexthe666.iceandfire.entity.EntityLightningDragon;
import com.github.alexthe666.iceandfire.entity.util.IFlyingMount;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import studio.boloto.vatracolonies.mounts.MountBoost;

/**
 * Ice and Fire's mounts fly by FlightModel while their owner rides them. The rider's own game moves them, like a horse, and tells the server; the
 * server only decides between flying, hovering and landing. Without a rider, on the ground and in water nothing changes. Only loaded when Ice and Fire is there.
 */
public final class Flights {
    private Flights() {}

    static FlightModel.Creature creature(LivingEntity mount) {
        if (mount instanceof EntityHippogryph) return FlightConfig.HIPPOGRYPH.get();
        if (mount instanceof EntityAmphithere) return FlightConfig.AMPHITHERE.get();
        double grown = mount instanceof EntityDragonBase dragon ? Mth.clamp((dragon.getAgeInDays() - 50) / 75.0, 0, 1) : 1;
        FlightModel.Creature creature = FlightConfig.YOUNG_DRAGON.get().towards(FlightConfig.OLD_DRAGON.get(), grown);
        return mount instanceof EntityLightningDragon ? creature.faster(FlightConfig.lightning()) : creature;
    }

    static boolean inAir(LivingEntity mount) {
        return mount instanceof IFlyingMount flyer && (flyer.isFlying() || flyer.isHovering());
    }

    /** Whether our flight applies: in the air, with its owner on it. */
    public static boolean ours(LivingEntity mount) {
        return FlightConfig.on() && inAir(mount) && mount.isAlive() && mount.getControllingPassenger() instanceof Player && !mount.isInWater() && !mount.isInLava();
    }

    /** In place of its own movement. False if it should move as always. */
    public static boolean travel(LivingEntity mount) {
        FlyingBody.Flight flight = ((FlyingBody) mount).vatra$flight();
        if (!ours(mount)) {
            flight.flying = flight.braking = false;
            return false;
        }
        if (!mount.isControlledByLocalInstance()) {
            mount.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        FlightModel model = flight.model;
        FlightModel.Creature creature = creature(mount);
        if (!flight.flying) {
            Vec3 now = mount.getDeltaMovement();
            model.start(mount.getYRot(), now.x, now.y, now.z, creature);
            flight.flying = true;
        }
        Player rider = (Player) mount.getControllingPassenger();
        IFlyingMount keys = (IFlyingMount) mount;
        Motion motion = flight.motion;
        model.burst = motion.bursting() ? creature.dive() / 20 * FlightConfig.surge() * MountBoost.power(mount) : 0;
        model.thrust = motion.thrust();
        flight.braking = rider.zza < 0 && !motion.bursting();
        model.step(new FlightModel.Rider(rider.getYRot(), rider.getXRot(), rider.zza > 0, rider.zza < 0, rider.xxa > 0 ? -1 : rider.xxa < 0 ? 1 : 0, keys.isGoingUp(), keys.isGoingDown()), creature);

        Vec3 before = mount.position();
        mount.setYRot((float) model.yaw);
        mount.setXRot((float) model.pitch);
        mount.setDeltaMovement(model.x, model.y, model.z);
        mount.move(MoverType.SELF, mount.getDeltaMovement());
        Vec3 went = mount.position().subtract(before);
        model.moved(went.x, went.y, went.z, mount.horizontalCollision || mount.verticalCollision);
        mount.setDeltaMovement(model.x, model.y, model.z);
        mount.resetFallDistance();
        mount.calculateEntityAnimation(false);
        return true;
    }

    /** At the start of a tick. */
    public static void before(LivingEntity mount) {
        ((FlyingBody) mount).vatra$flight().wasAirborne = ours(mount);
    }

    /** At the end of a tick, after Ice and Fire decided whether it flies or hovers by whether W is held. In a glide it isn't. */
    public static void after(LivingEntity mount) {
        FlyingBody.Flight flight = ((FlyingBody) mount).vatra$flight();
        if (mount.level().isClientSide) {
            lean(mount, flight);
            flight.motion.tick(mount, inAir(mount) && mount.isAlive(), creature(mount), flight.flying && flight.braking, flight.flying);
        }
        else {
            catchIt(mount, flight);
            land(mount, flight);
        }
        if (ours(mount)) mount.yBodyRot = mount.getYRot();
    }

    /**
     * The small mounts have their gravity switched off while they wander through the air by themselves, and Ice and Fire never switches it on again: they stayed
     * up there for good, and with somebody on them hung in their standing pose. So whatever isn't flying falls, and with a rider and nothing under it, it spreads its wings.
     */
    private static void catchIt(LivingEntity mount, FlyingBody.Flight flight) {
        if (inAir(mount) || !FlightConfig.on()) {
            flight.nothingBelow = 0;
            return;
        }
        if (!(mount instanceof EntityDragonBase) && mount.isNoGravity()) mount.setNoGravity(false); // a dragon sees to it itself
        boolean falling = mount.getControllingPassenger() instanceof Player && mount.isAlive() && !mount.isInWater() && !mount.isInLava() && !mount.onGround()
                && mount.level().noCollision(mount, mount.getBoundingBox().expandTowards(0, -4, 0));
        flight.nothingBelow = falling ? flight.nothingBelow + 1 : 0;
        if (flight.nothingBelow < 6) return;
        flight.nothingBelow = 0;
        set(mount, false, true);
    }

    private static void land(LivingEntity mount, FlyingBody.Flight flight) {
        double dx = mount.getX() - flight.lastX, dz = mount.getZ() - flight.lastZ, moved = Math.sqrt(dx * dx + dz * dz);
        flight.lastX = mount.getX();
        flight.lastZ = mount.getZ();
        if (!flight.wasAirborne) { // not in the air, or it only just left the ground
            flight.flatSpeed = 0;
            return;
        }
        if (moved < 10) flight.flatSpeed += (moved - flight.flatSpeed) * .4; // more is a teleport
        double hover = creature(mount).hover() / 20;
        IFlyingMount keys = (IFlyingMount) mount;
        boolean ground = mount.onGround() || !mount.level().noCollision(mount, mount.getBoundingBox().expandTowards(0, -1.2, 0));
        boolean slow = flight.flatSpeed < hover * 1.6;
        if (!inAir(mount)) {
            // Skimming over the ground at speed isn't a landing
            if (mount instanceof EntityAmphithere amphithere && mount.getControllingPassenger() instanceof Player && !slow && !mount.onGround() && !keys.isGoingDown()) amphithere.setFlying(true);
            return;
        }
        if (!ours(mount)) return;
        if (ground && !keys.isGoingUp() && (keys.isGoingDown() || slow)) set(mount, false, false);
        else set(mount, flight.flatSpeed > hover * .9, true);
        if (mount instanceof EntityDragonBase dragon) {
            dragon.setDragonPitch(Mth.clamp(dragon.isHovering() ? dragon.getDragonPitch() * .8F : mount.getXRot(), -60, 65));
            dragon.setTackling(dragon.isAttacking() && mount.getXRot() > -5 && flight.flatSpeed > 1 && dragon.isFlying());
        }
    }

    private static void set(LivingEntity mount, boolean fast, boolean air) {
        if (mount instanceof EntityDragonBase dragon) {
            if (dragon.isFlying() != (air && fast)) dragon.setFlying(air && fast);
            if (dragon.isHovering() != (air && !fast)) dragon.setHovering(air && !fast);
        } else if (mount instanceof EntityHippogryph hippogryph) {
            if (hippogryph.isFlying() != (air && fast)) hippogryph.setFlying(air && fast);
            if (hippogryph.isHovering() != (air && !fast)) hippogryph.setHovering(air && !fast);
        } else if (mount instanceof EntityAmphithere amphithere && amphithere.isFlying() != air) amphithere.setFlying(air); // it has no hovering of its own
    }

    /** The lean into a turn. Other players' games work it out from how the mount turns. */
    private static void lean(LivingEntity mount, FlyingBody.Flight flight) {
        flight.rollO = flight.roll;
        float turned = Mth.wrapDegrees(mount.getYRot() - flight.lastYaw);
        flight.lastYaw = mount.getYRot();
        if (!ours(mount)) flight.roll *= .8F;
        else if (flight.flying) flight.roll = (float) flight.model.roll;
        else flight.roll += ((float) Math.tanh(turned / (creature(mount).turn() / 20) * 1.9) * 52 - flight.roll) * .18F;
    }

    /** Ice and Fire turns the mount to where its rider looks, at once. In the air it turns there in its own time. */
    public static float yaw(LivingEntity mount, float rider) {
        return ours(mount) ? mount.getYRot() : rider;
    }

    public static float pitch(LivingEntity mount, float rider) {
        return ours(mount) ? mount.getXRot() : rider;
    }

    /** It looks where the rider looks, as far as a neck turns. */
    public static void neck(LivingEntity mount) {
        if (ours(mount)) mount.setYHeadRot(mount.getYRot() + Mth.clamp(Mth.wrapDegrees(mount.getYHeadRot() - mount.getYRot()), -60, 60));
    }

    /** Ice and Fire lifts an amphithere's rider off its back when it looks down, because it only bent the body. Ours leans rider and body together. */
    public static void seat(LivingEntity mount, Entity rider) {
        if (!(mount instanceof EntityAmphithere) || !ours(mount) || mount.getXRot() <= 0) return;
        double off = mount.getXRot() / 45 * .45, angle = Math.toRadians(mount.yBodyRot);
        rider.setPos(rider.getX() + off * Math.sin(angle), rider.getY() - off - Math.min(.22, mount.getXRot() / 60 * .22), rider.getZ() - off * Math.cos(angle));
    }

    /** The dragon's own drawing already tips it up and down. */
    static boolean tipsItself(LivingEntity mount) {
        return mount instanceof EntityDragonBase;
    }
}
