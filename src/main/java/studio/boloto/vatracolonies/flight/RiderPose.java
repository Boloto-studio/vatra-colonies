package studio.boloto.vatracolonies.flight;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

/** Whoever rides a flying creature leans over its neck and holds on, flat in a dive, into the turn in a turn. Epic Fight draws the player, so it bends its joints. */
public final class RiderPose {
    /** Degrees, easy to try out in a running game: back, chest, how much of it the head takes back, arms forward, arms in, elbows, knees out, knees up. */
    public static final float[] HOLD = {30, 16, .8F, 40, 14, 20, 8, 12};
    /**
     * Braking, the same way: back, chest, how much the head takes back, arms down, arms in, elbows, thighs (less than 0 swings them down and back), knees out, lower legs, and the seat forward and up in blocks.
     * Small ones: bent over the neck, legs gripping it. Big ones: on the belly along the neck, legs behind, chest and head up.
     */
    public static final float[] GRIP = {86, 16, .75F, 46, 14, -8, -25, 20, -20, .4F, -.06F}, PRONE = {66, -24, .5F, 60, 10, -6, -213, 4, 55, -.28F, -.24F},
            SNAKE = {92, -24, .5F, 60, 10, -6, -213, 4, 55, -.1F, .3F}; // an amphithere's whole back rears up, a dragon's neck stays nearly level
    private static final String[] SIDES = {"_R", "_L"};

    private RiderPose() {}

    public static Pose hold(Pose pose, LivingEntity rider, float part) {
        if (!(rider instanceof Player) || !(rider.getVehicle() instanceof FlyingBody body) || !FlightConfig.bodies()) return pose;
        Motion m = body.vatra$flight().motion;
        float air = m.air.at(part), tuck = m.tuck.at(part), flare = m.flare.at(part), effort = m.effort.at(part);
        float grip = .45F + .55F * air, roll = Mth.lerp(part, body.vatra$flight().rollO, body.vatra$flight().roll);
        float beat = air * effort * (1 - .8F * m.brace.at(part)) * Motion.stroke(m.beatsAt(part), .16), shake = tuck * Mth.sin((Minecraft.getInstance().level.getGameTime() % 24000 + part) * 2.1F) * 1.1F;
        LivingEntity mount = (LivingEntity) rider.getVehicle();
        float[] stop = !big(mount) ? GRIP : Flights.tipsItself(mount) ? PRONE : SNAKE;
        float brace = m.brace.at(part), surge = m.surge.at(part);
        float back = HOLD[0] * grip + 30 * tuck - 13 * flare + 4 * beat + shake + 26 * surge, chest = HOLD[1] * grip + 12 * tuck - 6 * flare + 3 * beat + 10 * surge;
        float side = Mth.clamp(roll, -50, 50) * .22F;
        back = Mth.lerp(brace, Math.min(back, 62), stop[0]);
        chest = Mth.lerp(brace, chest, stop[1]);
        if (brace > .001F) {
            JointTransform root = pose.getOrDefaultTransform("Root").copy();
            root.translation().add(0, stop[10] * brace, -stop[9] * brace);
            pose.putJointData("Root", root);
        }
        bend(pose, "Torso", -back, side);
        bend(pose, "Chest", -chest, side * .6F);
        bend(pose, "Head", (back + chest) * Mth.lerp(brace, HOLD[2], stop[2]), -side * 1.8F);
        boolean busy = rider.swinging || rider.isUsingItem();
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            if (!busy) {
                bend(pose, "Shoulder" + SIDES[i], Mth.lerp(brace, -HOLD[3] * grip + (back + chest) * .35F + 14 * flare, stop[3]), s * Mth.lerp(brace, HOLD[4] * grip, stop[4]));
                bend(pose, "Hand" + SIDES[i], Mth.lerp(brace, -HOLD[5] * grip + 8 * beat, stop[5]), 0);
            }
            bend(pose, "Thigh" + SIDES[i], Mth.lerp(brace, -HOLD[7] * grip - 8 * tuck, stop[6]), s * Mth.lerp(brace, HOLD[6] * grip, stop[7]));
            bend(pose, "Leg" + SIDES[i], Mth.lerp(brace, 14 * grip + 16 * tuck, stop[8]), 0);
        }
        return pose;
    }

    /** Too wide to sit on with the legs around it. */
    private static boolean big(LivingEntity mount) {
        return mount.getBbWidth() > 2.2F;
    }

    /** x: for the back and head less than 0 is forward, for the arms more than 0 is down. z: sideways, in degrees. */
    private static void bend(Pose pose, String joint, float x, float z) {
        JointTransform now = pose.getOrDefaultTransform(joint).copy();
        Quaternionf turn = Axis.ZP.rotationDegrees(z).mul(Axis.XP.rotationDegrees(-x));
        now.frontResult(JointTransform.getRotation(turn), OpenMatrix4f::mul);
        pose.putJointData(joint, now);
    }
}
