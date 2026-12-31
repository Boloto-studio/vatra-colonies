package studio.boloto.vatracolonies.flight;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.github.alexthe666.citadel.client.model.TabulaModel;
import com.github.alexthe666.iceandfire.client.model.ModelAmphithere;
import com.github.alexthe666.iceandfire.client.model.ModelHippogryph;
import com.github.alexthe666.iceandfire.entity.EntityAmphithere;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityHippogryph;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Puts Ice and Fire's models into the pose Motion asks for, after their own animation. On the ground and in roars and wing blasts theirs stays. */
public final class WingPose {
    private WingPose() {}

    private static float weight(LivingEntity mount, Motion motion, float part) {
        return FlightConfig.bodies() && mount.isAlive() ? Mth.clamp(motion.air.at(part), 0, 1) : 0;
    }

    /** In degrees. w: how much of it, over what is there. */
    private static void turn(AdvancedModelBox box, float w, float x, float y, float z) {
        if (box == null) return;
        float r = Mth.DEG_TO_RAD;
        box.rotateAngleX += (x * r - box.rotateAngleX) * w;
        box.rotateAngleY += (y * r - box.rotateAngleY) * w;
        box.rotateAngleZ += (z * r - box.rotateAngleZ) * w;
    }

    private static void add(AdvancedModelBox box, float x, float y) {
        if (box == null) return;
        box.rotateAngleX += x * Mth.DEG_TO_RAD;
        box.rotateAngleY += y * Mth.DEG_TO_RAD;
    }

    private static float mix(float a, float b, float part) {
        return a + (b - a) * part;
    }

    /** One moment of the wings, the same for all: where the upper arm is and how the parts behind it follow. */
    private record Wings(float raise, float push, float up, float hand, float tip, float tuck, float flare, float effort) {
        static Wings of(Motion m, float part) {
            double b = m.beatsAt(part);
            float e = m.effort.at(part), wide = m.flare.at(part);
            float breath = Mth.sin((Minecraft.getInstance().level.getGameTime() % 24000 + part) * .11F) * 1.6F; // a glide is never quite still
            float raise = mix(13 + breath + m.bend(part), 2 + 45 * Motion.stroke(b, 0), Math.min(1, e)) + 8 * wide * (1 - e);
            float push = Motion.pushing(b, .05) * e;
            return new Wings(raise, push, Math.max(0, -push), Motion.pushing(b, .13) * e, Motion.pushing(b, .2) * e, m.tuck.at(part), wide, e);
        }
    }

    // ---------------- dragons ----------------

    public static void dragon(TabulaModel model, EntityDragonBase dragon, TabulaModel fly, TabulaModel dive) {
        Motion m = ((FlyingBody) dragon).vatra$flight().motion;
        float part = Minecraft.getInstance().getFrameTime(), w = weight(dragon, m, part);
        if (w <= .001F || dragon.isModelDead()) return;
        if (dragon.getAnimation() == EntityDragonBase.ANIMATION_WINGBLAST || dragon.getAnimation() == EntityDragonBase.ANIMATION_EPIC_ROAR) return;
        Wings g = Wings.of(m, part);
        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1 : -1;
            String n = side == 0 ? "L" : "R";
            turn(model.getCube("arm" + n + "1"), w, mix(10 + 6 * g.up - 14 * g.flare, 45, g.tuck), s * mix(4 - g.raise * .12F, 10, g.tuck), -s * mix(90 + g.raise, 100, g.tuck));
            turn(model.getCube("arm" + n + "2"), w, mix(-44 - 26 * g.up + 16 * g.flare, -90, g.tuck), 0, s * mix(5 - 30 * g.push - m.bend(part) * .5F, 0, g.tuck));
        }
        // The fingers have their places in the mod's own poses: spread and folded
        float fold = Mth.clamp(g.tuck + .3F * g.up, 0, 1);
        for (AdvancedModelBox box : model.getCubes().values()) {
            if (!box.boxName.startsWith("finger")) continue;
            AdvancedModelBox a = fly.getCube(box.boxName), b = dive.getCube(box.boxName);
            if (a == null || b == null) continue;
            float s = box.boxName.startsWith("fingerL") ? 1 : -1, bend = -s * (box.boxName.endsWith("2") ? 15 * g.tip : 17 * g.hand) - s * m.bend(part) * .35F, r = Mth.RAD_TO_DEG;
            turn(box, w, mix(a.rotateAngleX, b.rotateAngleX, fold) * r, mix(a.rotateAngleY, b.rotateAngleY, fold) * r, mix(a.rotateAngleZ, b.rotateAngleZ, fold) * r + bend);
        }
        if (Flights.ours(dragon)) {
            AdvancedModelBox body = model.getCube("BodyUpper");
            body.rotateAngleZ *= 1 - w; // the whole dragon leans already
            float tip = Mth.lerp(part, dragon.xRotO, dragon.getXRot()) * (1 - g.flare) * .72F - 9 * g.flare;
            body.rotateAngleX += ((5 + tip) * Mth.DEG_TO_RAD - body.rotateAngleX) * w;
        }
        double b = m.beatsAt(part);
        for (int i = 1; i <= 5; i++) add(model.getCube("Tail" + i), w * (3.2F * g.effort * Motion.stroke(b, .12 + i * .08) + m.tailPitch.at(part) * .1F - 4 * g.flare), w * m.tailYaw.at(part) * .12F);
        for (int i = 1; i <= 3; i++) add(model.getCube("Neck" + i), w * (-2.4F * g.effort * Motion.stroke(b, i * .06) + 4 * g.tuck * (2 - i) - 5 * g.flare * (2 - i)), 0);
        for (String n : new String[]{"ThighL", "ThighR"}) add(model.getCube(n), w * (-42 * g.flare + 10 * g.tuck), 0); // feet forward to land
    }

    // ---------------- hippogryph and amphithere ----------------

    /** Their wings are built alike: arm, forearm, hand and four feathered fingers. */
    private static void feathers(Wings g, Motion m, float part, float w, AdvancedModelBox[] left, AdvancedModelBox[] right, float[] spread, float[] folded) {
        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1 : -1;
            AdvancedModelBox[] wing = side == 0 ? left : right;
            turn(wing[0], w, mix(5 + 8 * g.up - 12 * g.flare, 38, g.tuck), 0, -s * mix(90 + g.raise * .95F, 97, g.tuck));
            turn(wing[1], w, mix(-20 - 14 * g.up + 8 * g.flare, -24, g.tuck), 0, -s * mix(8 + 28 * g.push + m.bend(part) * .5F, -18, g.tuck));
            turn(wing[2], w, mix(spread[0] + 26 * g.up - 10 * g.flare, 85, g.tuck), 0, -s * 20 * g.hand * (1 - g.tuck));
            for (int i = 0; i < 4; i++) turn(wing[3 + i], w, mix(spread[1 + i], folded[i], g.tuck), 0, -s * (5 + 3 * i) * g.tip * (1 - g.tuck));
        }
    }

    private static final float[] FOLDED = {2, 4, 8, 15}, HIPPOGRYPH = {28, 2, 13, 23, 40};

    public static void hippogryph(ModelHippogryph model, EntityHippogryph mount) {
        Motion m = ((FlyingBody) mount).vatra$flight().motion;
        float part = Minecraft.getInstance().getFrameTime(), w = weight(mount, m, part);
        if (w <= .001F) return;
        Wings g = Wings.of(m, part);
        feathers(g, m, part, w, new AdvancedModelBox[]{model.WingL, model.WingL2, model.WingL3, model.FingerL1, model.FingerL2, model.FingerL3, model.FingerL4},
                new AdvancedModelBox[]{model.WingR, model.WingR2, model.WingR3, model.FingerR1, model.FingerR2, model.FingerR3, model.FingerR4}, HIPPOGRYPH, FOLDED);
        double b = m.beatsAt(part);
        AdvancedModelBox[] tail = {model.Tail1, model.Tail2, model.Tail3};
        for (int i = 0; i < 3; i++) add(tail[i], w * (6 * g.effort * Motion.stroke(b, .1 + i * .1) + m.tailPitch.at(part) * .22F + (i == 0 ? 22 * g.tuck - 20 * g.flare : 0)), w * m.tailYaw.at(part) * .28F);
        add(model.Neck, w * (-4 * g.effort * Motion.stroke(b, .05) + 16 * g.tuck - 14 * g.flare), 0);
        add(model.Neck2, w * (3 * g.effort * Motion.stroke(b, .12) - 10 * g.tuck + 8 * g.flare), 0);
        // Legs trail behind, swing with the beat and reach out to land
        float swing = 5 * g.effort * Motion.stroke(b, .15);
        for (AdvancedModelBox box : new AdvancedModelBox[]{model.BackLegR1, model.BackLegR1_1}) add(box, w * (swing + 14 * g.tuck - 62 * g.flare), 0);
        for (AdvancedModelBox box : new AdvancedModelBox[]{model.BackLegR2, model.BackLegR2_1}) add(box, w * (-swing - 12 * g.tuck + 48 * g.flare), 0);
        for (AdvancedModelBox box : new AdvancedModelBox[]{model.HindThighR, model.HindThighL}) add(box, w * (swing + 16 * g.tuck - 50 * g.flare), 0);
        for (AdvancedModelBox box : new AdvancedModelBox[]{model.HindLegR, model.HindLegL}) add(box, w * (swing * .6F + 10 * g.tuck), 0);
    }

    public static void amphithere(ModelAmphithere model, EntityAmphithere mount) {
        Motion m = ((FlyingBody) mount).vatra$flight().motion;
        float part = Minecraft.getInstance().getFrameTime(), w = weight(mount, m, part);
        if (w <= .001F || mount.getAnimation() == EntityAmphithere.ANIMATION_WING_BLAST) return;
        Wings g = Wings.of(m, part);
        float r = Mth.RAD_TO_DEG;
        float[] spread = {model.WingL3.defaultRotationX * r, model.FingerL1.defaultRotationX * r, model.FingerL2.defaultRotationX * r, model.FingerL3.defaultRotationX * r, model.FingerL4.defaultRotationX * r};
        feathers(g, m, part, w, new AdvancedModelBox[]{model.WingL, model.WingL2, model.WingL3, model.FingerL1, model.FingerL2, model.FingerL3, model.FingerL4},
                new AdvancedModelBox[]{model.WingR, model.WingR2, model.WingR3, model.FingerR1, model.FingerR2, model.FingerR3, model.FingerR4}, spread, FOLDED);
        if (Flights.ours(mount)) { // the whole creature leans and tips already
            model.BodyUpper.rotateAngleX = mix(model.BodyUpper.rotateAngleX, model.BodyUpper.defaultRotationX, w);
            model.BodyUpper.rotateAngleZ *= 1 - w;
        }
        // A snake with wings: every beat runs down the body as a wave
        double b = m.beatsAt(part);
        float wave = .25F + .75F * g.effort;
        AdvancedModelBox[] body = {model.BodyLower, model.Tail1, model.Tail2, model.Tail3, model.Tail4};
        double slow = b + (Minecraft.getInstance().level.getGameTime() % 24000 + part) * .012;
        for (int i = 0; i < body.length; i++) add(body[i], w * ((4 + i) * wave * (1 - .7F * g.tuck) * Motion.stroke(slow, .1 + i * .13) + m.tailPitch.at(part) * .13F), w * m.tailYaw.at(part) * .1F);
        AdvancedModelBox[] neck = {model.Neck1, model.Neck2, model.Neck3};
        for (int i = 0; i < 3; i++) add(neck[i], w * (-2.5F * wave * Motion.stroke(slow, .05 * i) + 5 * g.tuck * (1 - i) - 7 * g.flare * (1 - i)), 0);
    }
}
