package studio.boloto.vatracolonies.citizens;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.ForgeConfigSpec;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Livelier citizens: a real walk, breathing, small gestures while they stand about, talking with their hands, and leaning into work.
 * It is added on top of Minecraft's plain movement every time one is drawn and taken off again after, because citizens with the same job
 * share one model. Only what is seen changes, nothing about how citizens behave.
 */
public final class CitizenMoves {
    private static final float PI = (float) Math.PI, HIP = 12, SLOT = 7;
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
    private static ForgeConfigSpec.BooleanValue on;

    private static final ModelPart[] parts = new ModelPart[7];
    private static final PartPose[] before = new PartPose[7];
    private static boolean changed;

    /** What has to be remembered from one picture to the next, so that nothing jumps. */
    private static final class State {
        float talk, still, last;
        int checked = -100;
        LivingEntity partner;
    }

    private CitizenMoves() {}

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("citizens");
        on = builder.comment("Livelier movement for the citizens of cities. Only changes how they look, and only for you.").define("livelyMovement", true);
        builder.pop();
    }

    public static void before(EntityModel<?> model, LivingEntity entity, float partial) {
        changed = false;
        if (!(entity instanceof AbstractEntityCitizen citizen) || !(model instanceof HumanoidModel<?> m) || !on.get()) return;
        if (citizen.getPose() == Pose.SLEEPING || citizen.isPassenger() || citizen.isInWater() || citizen.deathTime > 0) return;
        if (citizen.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 48 * 48) return;
        ModelPart[] all = {m.head, m.hat, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < 7; i++) {
            parts[i] = all[i];
            before[i] = all[i].storePose();
        }
        changed = true;
        move(m, citizen, partial);
    }

    public static void after() {
        if (changed) for (int i = 0; i < 7; i++) parts[i].loadPose(before[i]);
        changed = false;
    }

    private static void move(HumanoidModel<?> m, AbstractEntityCitizen citizen, float partial) {
        float time = (citizen.tickCount + partial) / 20, own = citizen.getId() * .618F % 1 * 100, t = time + own;
        float speed = Math.min(1, citizen.walkAnimation.speed(partial)), step = citizen.walkAnimation.position(partial) * (citizen.isBaby() ? 3 : 1) * .6662F;
        float walk = Mth.clamp(speed * 1.8F, 0, 1);
        State s = STATES.computeIfAbsent(citizen, c -> new State());
        float passed = Mth.clamp(time - s.last, 0, .25F);
        s.last = time;
        boolean aiming = busy(m.rightArmPose) || busy(m.leftArmPose), hitting = m.attackTime > 0;
        s.still = toward(s.still, walk < .1F && !hitting && !aiming ? 1 : 0, passed * 3);
        s.talk = toward(s.talk, s.still > .5F && partner(citizen, s) != null ? 1 : 0, passed * 2);

        // walking: the hips sink as the legs open, so that the feet stay on the ground, and the shoulders turn against them
        m.rightLeg.xRot *= .85F;
        m.leftLeg.xRot *= .85F;
        float open = Math.max(Math.abs(m.rightLeg.xRot), Math.abs(m.leftLeg.xRot));
        float drop = HIP * (1 - Mth.cos(open)) * .9F, side = 0;
        float lean = .07F * walk, turn = -Mth.cos(step) * .17F * walk, roll = Mth.sin(step) * .045F * walk;
        if (!aiming && !hitting) {
            m.rightArm.xRot *= .8F;
            m.leftArm.xRot *= .8F;
        }
        float headX = 0, headY = 0, headZ = -roll * .5F;

        // standing: breathing, and the weight going from one leg to the other
        float breath = Mth.sin(t * 1.7F), idle = 1 - walk;
        float sway = smooth(Mth.sin(t * .42F) * 1.6F) * s.still;
        lean += breath * .012F;
        side += sway * .8F;
        roll += sway * .03F;
        headZ -= sway * .03F;
        m.rightArm.zRot += (.03F + breath * .015F) * idle;
        m.leftArm.zRot -= (.03F + breath * .015F) * idle;

        if (hitting) { // working: the whole back goes into the swing
            float swing = Mth.sin(m.attackTime * PI);
            lean += .24F * swing;
            headX += .12F * swing;
            drop += .5F * swing;
        }

        float gesture = s.still * (1 - s.talk);
        if (gesture > .01F) {
            float at = t / SLOT;
            int which = Math.floorMod((int) at * 31 + citizen.getId() * 17, 11);
            float u = at - (int) at, e = ease(u / .16F) * ease((1 - u) / .16F) * gesture;
            boolean free = citizen.getMainHandItem().isEmpty() && citizen.getOffhandItem().isEmpty();
            switch (free ? which : which % 3) {
                case 0, 1 -> { // looks around
                    float look = Mth.sin(u * 2 * PI) * e;
                    headY += look * .75F;
                    turn += look * .22F;
                }
                case 3 -> { // scratches their head
                    arm(m.rightArm, -2.55F + Mth.sin(t * 16) * .07F, .35F, -.38F, e);
                    headZ += .13F * e;
                    headX += .08F * e;
                }
                case 4 -> { // stretches
                    arm(m.rightArm, -2.95F, 0, .22F, e);
                    arm(m.leftArm, -2.95F, 0, -.22F, e);
                    lean -= .11F * e;
                    headX -= .3F * e;
                }
                case 5 -> { // looks at their hands
                    float turned = Mth.sin(t * 2.4F) * .12F;
                    arm(m.rightArm, -.95F + turned, -.3F, 0, e);
                    arm(m.leftArm, -.95F - turned, .3F, 0, e);
                    headX += .5F * e;
                }
                case 6, 7 -> { // hands behind the back, chest out
                    arm(m.rightArm, .5F, 0, -.24F, e);
                    arm(m.leftArm, .5F, 0, .24F, e);
                    lean -= .05F * e;
                    headX -= .06F * e;
                }
                case 8 -> { // wipes their brow
                    arm(m.leftArm, -2.05F, .55F + Mth.sin(t * 5) * .22F, .1F, e);
                    headX += .14F * e;
                }
                case 9 -> { // taps a foot
                    m.rightLeg.xRot -= Math.max(0, Mth.sin(t * 9)) * .13F * e;
                    headX += .05F * e;
                }
                default -> {}
            }
        }

        if (s.talk > .01F && s.partner != null) { // they take turns: one tells something, the other listens
            float shared = citizen.level().getGameTime() % 100000 + partial, turnTime = shared / 64;
            boolean first = citizen.getId() < s.partner.getId();
            float mine = Mth.clamp(Mth.sin(turnTime * PI) * (first ? 4 : -4) + .5F, 0, 1) * s.talk, listening = s.talk - mine;
            float a = Mth.sin(t * 3.1F), b = Mth.sin(t * 2.3F + 1.4F);
            boolean free = citizen.getMainHandItem().isEmpty();
            if (free) arm(m.rightArm, -.75F + a * .3F, -.15F + b * .2F, .12F, mine);
            arm(m.leftArm, -.5F + b * .3F, .15F + a * .2F, -.12F, mine * .8F);
            turn += b * .07F * mine;
            headX += (a * .06F) * mine + Math.max(0, Mth.sin(t * 5.2F)) * .11F * listening * (Mth.sin(t * .9F) > 0 ? 1 : 0);
            headZ += b * .05F * mine + .05F * listening;
        }

        // everything above the hips turns as one piece around them
        Quaternionf q = new Quaternionf().rotationZYX(roll, turn, lean);
        for (int i = 0; i < 5; i++) {
            Vector3f p = new Vector3f(parts[i].x, parts[i].y - HIP, parts[i].z).rotate(q);
            parts[i].setPos(p.x + side, p.y + HIP + drop, p.z);
        }
        m.body.xRot += lean;
        m.body.yRot += turn;
        m.body.zRot += roll;
        for (ModelPart arm : new ModelPart[]{m.rightArm, m.leftArm}) {
            arm.yRot += turn;
            arm.zRot += roll;
        }
        for (ModelPart head : new ModelPart[]{m.head, m.hat}) {
            head.xRot += headX;
            head.yRot += headY;
            head.zRot += headZ;
        }
        for (ModelPart leg : new ModelPart[]{m.rightLeg, m.leftLeg}) {
            leg.x += side;
            leg.y += drop;
            leg.zRot += side / HIP; // the feet stay where they are
        }
    }

    /** Whoever stands close by, looked for once a second. */
    private static LivingEntity partner(AbstractEntityCitizen citizen, State s) {
        if (citizen.tickCount - s.checked >= 20) {
            s.checked = citizen.tickCount;
            s.partner = null;
            double best = 3.2 * 3.2;
            for (LivingEntity other : citizen.level().getEntitiesOfClass(LivingEntity.class, citizen.getBoundingBox().inflate(3.2, 1, 3.2),
                    o -> o != citizen && (o instanceof AbstractEntityCitizen || o instanceof Player && !o.isSpectator()) && o.getPose() != Pose.SLEEPING && o.walkAnimation.speed() < .1F)) {
                double far = other.distanceToSqr(citizen);
                if (far < best && facing(citizen, other)) {
                    best = far;
                    s.partner = other;
                }
            }
        }
        return s.partner;
    }

    private static boolean facing(LivingEntity a, LivingEntity b) {
        double x = b.getX() - a.getX(), z = b.getZ() - a.getZ();
        float to = (float) (Mth.atan2(z, x) * 180 / Math.PI) - 90;
        return Math.abs(Mth.wrapDegrees(to - a.getYHeadRot())) < 50;
    }

    /** Bows, crossbows and shields have a pose of their own. */
    private static boolean busy(HumanoidModel.ArmPose pose) {
        return pose != HumanoidModel.ArmPose.EMPTY && pose != HumanoidModel.ArmPose.ITEM;
    }

    private static void arm(ModelPart arm, float x, float y, float z, float much) {
        arm.xRot = Mth.lerp(much, arm.xRot, x);
        arm.yRot = Mth.lerp(much, arm.yRot, y);
        arm.zRot = Mth.lerp(much, arm.zRot, z);
    }

    private static float toward(float from, float to, float by) {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }

    private static float ease(float u) {
        u = Mth.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    private static float smooth(float u) {
        return Mth.clamp(u, -1, 1) * (1.5F - .5F * Mth.clamp(u, -1, 1) * Mth.clamp(u, -1, 1));
    }
}
