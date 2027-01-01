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
    private static final String[] SIDES = {"_R", "_L"};

    private RiderPose() {}

    public static Pose hold(Pose pose, LivingEntity rider, float part) {
        if (!(rider instanceof Player) || !(rider.getVehicle() instanceof FlyingBody body) || !FlightConfig.bodies()) return pose;
        Motion m = body.vatra$flight().motion;
        float air = m.air.at(part), tuck = m.tuck.at(part), flare = m.flare.at(part), effort = m.effort.at(part);
        float grip = .45F + .55F * air, roll = Mth.lerp(part, body.vatra$flight().rollO, body.vatra$flight().roll);
        float beat = air * effort * Motion.stroke(m.beatsAt(part), .16), shake = tuck * Mth.sin((Minecraft.getInstance().level.getGameTime() % 24000 + part) * 2.1F) * 1.1F;
        float seat = Flights.tipsItself((LivingEntity) rider.getVehicle()) ? .4F : 1; // a dragon's neck keeps the seat nearly level
        float brace = m.brace.at(part), surge = m.surge.at(part);
        float back = HOLD[0] * grip + 30 * tuck - 13 * flare + 4 * beat + shake + 26 * surge + 32 * seat * brace, chest = HOLD[1] * grip + 12 * tuck - 6 * flare + 3 * beat + 10 * surge + 12 * seat * brace;
        float side = Mth.clamp(roll, -50, 50) * .22F;
        back = Math.min(back, 62);
        bend(pose, "Torso", -back, side);
        bend(pose, "Chest", -chest, side * .6F);
        bend(pose, "Head", (back + chest) * HOLD[2] * (1 - .85F * brace), -side * 1.8F);
        boolean busy = rider.swinging || rider.isUsingItem();
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            if (!busy) {
                bend(pose, "Shoulder" + SIDES[i], -HOLD[3] * grip + (back + chest) * .35F + 14 * flare - 12 * brace, s * HOLD[4] * grip);
                bend(pose, "Hand" + SIDES[i], -HOLD[5] * grip * (1 - .3F * brace) + 8 * beat, 0);
            }
            bend(pose, "Thigh" + SIDES[i], -HOLD[7] * grip - 8 * tuck, -s * HOLD[6] * grip);
            bend(pose, "Leg" + SIDES[i], 14 * grip + 16 * tuck, 0);
        }
        return pose;
    }

    /** x: for the back and head less than 0 is forward, for the arms more than 0 is down. z: sideways, in degrees. */
    private static void bend(Pose pose, String joint, float x, float z) {
        JointTransform now = pose.getOrDefaultTransform(joint).copy();
        Quaternionf turn = Axis.ZP.rotationDegrees(z).mul(Axis.XP.rotationDegrees(-x));
        now.frontResult(JointTransform.getRotation(turn), OpenMatrix4f::mul);
        pose.putJointData(joint, now);
    }
}
