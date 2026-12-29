package studio.boloto.vatracolonies.citizens;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.tags.FluidTags;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * Citizens move like the player of "Fresh Animations: Player Extension" by FreshLX. The formulas are read from that pack's own, unchanged file in
 * the resourcepacks folder (it doesn't have to be switched on, and shouldn't be: then it would also change real players, who belong to Epic Fight).
 * Without the file citizens move as Minecraft has them. Citizens with the same job share one model, so everything is put back after each one.
 */
public final class CitizenMoves {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String FILE = "FA+Player-v1.1.zip";
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"}, AXES = {"rx", "ry", "rz", "tx", "ty", "tz"};
    /** Where Minecraft hangs these parts on a player; the pack counts from there. */
    private static final float[][] HUNG = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};
    private static final float[][] PACK = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-2, 12, 0}, {2, 12, 0}};
    private static final List<String> INPUTS = List.of("limb_swing", "limb_speed", "head_pitch", "head_yaw", "frame_time", "swing_progress", "is_hurt", "age", "id",
            "is_riding", "rot_x", "rot_y", "pos_y", "is_on_ground", "is_in_water", "is_climbing", "is_jumping", "is_using_item", "is_blocking", "is_right_handed",
            "is_swinging_right_arm", "is_swinging_left_arm", "is_holding_item_right", "is_holding_item_left", "fluid_depth_up", "is_in_lava");
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>(), IN_WINDOWS = new WeakHashMap<>();
    /** Set while a window is drawn. A citizen's picture in it has a clock of its own, or it would pull the one in the world back and forth. */
    public static boolean window;

    private static Formulas formulas;
    private static boolean tried;
    private static int[] in, out;
    private static final ModelPart[] parts = new ModelPart[7];
    private static final PartPose[] before = new PartPose[7];
    private static boolean changed;
    private static final List<String> SKIRTS = List.of("dress", "skirt", "NobleDress");
    private static ModelPart skirt;
    private static PartPose skirtBefore;
    private static int legScaleRight, legScaleLeft;

    /** What one citizen's movement remembers from picture to picture. */
    private static final class State {
        float[] v;
        float last = -1, yaw;
    }

    private CitizenMoves() {}

    private static boolean ready() {
        if (tried) return formulas != null;
        tried = true;
        Path file = FMLPaths.GAMEDIR.get().resolve("resourcepacks").resolve(FILE);
        if (!Files.exists(file)) {
            LOG.info("No {} in resourcepacks: citizens move as usual", FILE);
            return false;
        }
        try {
            Map<String, Float> fixed = new HashMap<>();
            for (String each : List.of("is_first_person_hand", "is_gliding", "is_in_gui", "is_paused", "is_crawling", "is_swimming", "is_sneaking", "is_sprinting",
                    "move_forward", "move_strafing", "rule_index", "varb.fcc",
                    // what citizens never do: fly, glide, swim like a fish, crouch, step sideways
                    "var.gliding", "var.gfast", "var.flying", "var.is_flying", "var.swim", "var.swim_up", "var.sneak", "var.sneak2", "var.Asneak", "var.strafe", "var.sidwd_drag",
                    "var.sprint", "var.root_angle", "var.laying", "var.Rmap", "var.Lmap")) fixed.put(each, 0F);
            Set<String> inputs = new HashSet<>(INPUTS), results = new HashSet<>(List.of("right_leg.sy", "left_leg.sy"));
            for (String part : PARTS) for (String axis : AXES) results.add(part + "." + axis);
            Formulas made = new Formulas(file, "player.jem", inputs, fixed, results);
            in = INPUTS.stream().mapToInt(made::place).toArray();
            out = new int[36];
            for (int p = 0; p < 6; p++) for (int a = 0; a < 6; a++) out[p * 6 + a] = made.place(PARTS[p] + "." + AXES[a]);
            legScaleRight = made.place("right_leg.sy");
            legScaleLeft = made.place("left_leg.sy");
            formulas = made;
            LOG.info("Citizens move with {} formulas of Fresh Animations: Player Extension by FreshLX", made.count());
        } catch (Exception e) {
            LOG.error("Can't read the citizens' movement from {}", FILE, e);
        }
        return formulas != null;
    }

    public static void before(EntityModel<?> model, LivingEntity entity, float partial) {
        changed = false;
        if (!(entity instanceof AbstractEntityCitizen citizen) || !(model instanceof HumanoidModel<?> m) || !MovesConfig.on.get()) return;
        if (citizen.getPose() == Pose.SLEEPING || citizen.deathTime > 0 || !ready()) return;
        if (citizen.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > 64 * 64) return;
        ModelPart[] all = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.hat};
        for (int i = 0; i < 7; i++) {
            parts[i] = all[i];
            before[i] = all[i].storePose();
        }
        changed = true;
        float time = window ? Minecraft.getInstance().getFrameTime() : partial; // windows always pass 1: they turn the citizen to the mouse and leave its old direction as it was
        State s = (window ? IN_WINDOWS : STATES).computeIfAbsent(citizen, c -> new State());
        float now = citizen.tickCount + time;
        if (s.v == null || now != s.last) work(m, citizen, s, partial, time, now); // shaders draw everyone twice per picture
        pose(s.v);
        skirt = null;
        for (String each : SKIRTS) if (skirt == null && m.body.hasChild(each)) skirt = m.body.getChild(each);
        if (skirt != null && citizen.isPassenger()) skirt = null;
        if (skirt != null) skirt();
    }

    /** Shorter steps under a skirt, which hangs straight down from the hips and swings out with the legs. */
    private static void skirt() {
        skirtBefore = skirt.storePose();
        float open = 0, hip = parts[1].z + 12 * Mth.sin(parts[1].xRot);
        for (int i = 4; i < 6; i++) {
            float was = parts[i].xRot, now = .3F * (float) Math.tanh(was / .45F);
            parts[i].y = Math.max(11.2F, parts[i].y + 12 * (Mth.cos(was) - Mth.cos(now))); // the feet stay on the ground
            parts[i].z = hip;
            parts[i].xRot = now;
            open = Math.max(open, 10 * Mth.sin(Math.abs(now)) + 2.4F);
        }
        float lean = -parts[1].xRot;
        Vector3f hang = new Vector3f(skirt.x, skirt.y - 12, skirt.z).rotateX(lean);
        skirt.setPos(hang.x, hang.y + 12, hang.z);
        skirt.xRot += lean;
        skirt.zScale = Mth.clamp(open / 4.5F, 1, 1.25F);
    }

    public static void after() {
        if (!changed) return;
        for (int i = 0; i < 7; i++) parts[i].loadPose(before[i]);
        parts[4].yScale = parts[5].yScale = 1;
        if (skirt != null) {
            skirt.loadPose(skirtBefore);
            skirt.zScale = 1;
            skirt = null;
        }
        changed = false;
    }

    private static void work(HumanoidModel<?> m, AbstractEntityCitizen c, State s, float partial, float time, float now) {
        float passed = Mth.clamp((now - s.last) / 20, 0, .1F), yaw = Mth.rotLerp(partial, c.yBodyRotO, c.yBodyRot);
        if (s.v == null || now < s.last || now - s.last > 20) { // first seen, or not for a while: nothing to go on from
            s.v = new float[formulas.size()];
            s.yaw = yaw;
            passed = 0;
        }
        s.last = now;
        s.yaw += Mth.wrapDegrees(yaw - s.yaw); // never jumps from 180 to -180
        float[] v = s.v;
        boolean right = c.getMainArm() == HumanoidArm.RIGHT, swings = m.attackTime > 0, main = c.swingingArm != InteractionHand.OFF_HAND;
        float speed = Math.min(1, c.walkAnimation.speed(time)), look = Mth.rotLerp(partial, c.yHeadRotO, c.yHeadRot);
        float[] known = {c.walkAnimation.position(time) * (c.isBaby() ? 3 : 1), c.isPassenger() ? 0 : speed, Mth.lerp(partial, c.xRotO, c.getXRot()), Mth.wrapDegrees(look - yaw), passed, m.attackTime,
                yes(c.hurtTime > 0), now, c.getId(), yes(c.isPassenger()), Mth.lerp(partial, c.xRotO, c.getXRot()) * Mth.DEG_TO_RAD, s.yaw * Mth.DEG_TO_RAD, (float) Mth.lerp(partial, c.yo, c.getY()),
                yes(c.onGround()), yes(c.isInWater()), yes(c.onClimbable()), yes(!c.onGround() && c.getDeltaMovement().y > .1), yes(c.isUsingItem()), yes(c.isBlocking()), yes(right),
                yes(swings && main == right), yes(swings && main != right), yes(!(right ? c.getMainHandItem() : c.getOffhandItem()).isEmpty()),
                yes(!(right ? c.getOffhandItem() : c.getMainHandItem()).isEmpty()), (float) c.getFluidHeight(FluidTags.WATER), yes(c.isInLava())};
        for (int i = 0; i < known.length; i++) v[in[i]] = known[i];
        for (int p = 0; p < 6; p++) {
            ModelPart part = parts[p];
            v[out[p * 6]] = p == 1 ? 0 : part.xRot;
            v[out[p * 6 + 1]] = part.yRot;
            v[out[p * 6 + 2]] = part.zRot;
            boolean arm = p == 2 || p == 3;
            v[out[p * 6 + 3]] = arm ? part.x : PACK[p][0];
            v[out[p * 6 + 4]] = PACK[p][1];
            v[out[p * 6 + 5]] = arm ? part.z : 0;
        }
        formulas.run(v);
    }

    private static void pose(float[] v) {
        for (int p = 0; p < 6; p++) {
            ModelPart part = parts[p];
            float rx = v[out[p * 6]], ry = v[out[p * 6 + 1]], rz = v[out[p * 6 + 2]];
            // some jobs' models hang a part elsewhere: that bit turns along
            boolean arm = p == 2 || p == 3;
            Vector3f off = new Vector3f(arm ? 0 : part.x - HUNG[p][0], part.y - HUNG[p][1], arm ? 0 : part.z - HUNG[p][2]).rotate(new Quaternionf().rotationZYX(rz, ry, rx));
            part.setPos(v[out[p * 6 + 3]] + HUNG[p][0] - PACK[p][0] + off.x, v[out[p * 6 + 4]] + off.y, v[out[p * 6 + 5]] + off.z);
            part.setRotation(p == 1 ? rx + part.xRot : rx, ry, rz);
        }
        parts[6].copyFrom(parts[0]);
        parts[4].yScale = v[legScaleRight];
        parts[5].yScale = v[legScaleLeft];
    }

    private static float yes(boolean b) { return b ? 1 : 0; }
}
