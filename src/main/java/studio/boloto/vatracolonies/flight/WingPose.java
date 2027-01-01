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

    /** How far they rear up to brake, in degrees. Neck and head take it back, so the head stays level. */
    static final float REAR = 60;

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
    private record Wings(float raise, float push, float up, float hand, float tip, float tuck, float flare, float effort, float brace, float surge) {
        static Wings of(Motion m, float part) {
            double b = m.beatsAt(part);
            float e = m.effort.at(part), wide = m.flare.at(part), brace = m.brace.at(part), surge = m.surge.at(part);
            float breath = Mth.sin((Minecraft.getInstance().level.getGameTime() % 24000 + part) * .11F) * 1.6F; // a glide is never quite still
            float raise = mix(13 + breath + m.bend(part), 2 + (45 + 15 * brace + 24 * surge) * Motion.stroke(b, 0), Math.min(1, e)) + 8 * wide * (1 - e);
            float push = Motion.pushing(b, .05) * e * (1 + .35F * surge);
            return new Wings(raise, push, Math.max(0, -push), Motion.pushing(b, .13) * e, Motion.pushing(b, .2) * e, m.tuck.at(part), wide, e, brace, surge);
        }
    }

    // ---------------- dragons ----------------

    public static void dragon(TabulaModel model, EntityDragonBase dragon, TabulaModel fly, TabulaModel dive) {
        Motion m = ((FlyingBody) dragon).vatra$flight().motion;
        float part = Minecraft.getInstance().getFrameTime(), w = weight(dragon, m, part);
        float cloth = ripple(m, part, w);
        double waves = waves(m);
        for (String side : SIDES) for (int i = 1; i <= 6; i++) Cloth.flutter(model.getCube("membrane" + side + i), i < 5 ? Cloth.Kind.SKIN : Cloth.Kind.SAIL, i * .37F, cloth * (i < 5 ? 1.9F : 1.6F), waves);
        if (w <= .001F || dragon.isModelDead()) return;
        if (dragon.getAnimation() == EntityDragonBase.ANIMATION_WINGBLAST || dragon.getAnimation() == EntityDragonBase.ANIMATION_EPIC_ROAR && !Flights.ours(dragon)) return; // with a rider it roars with its head only
        Wings g = Wings.of(m, part);
        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1 : -1;
            String n = side == 0 ? "L" : "R";
            turn(model.getCube("arm" + n + "1"), w, mix(10 + 6 * g.up - 14 * g.flare - 26 * g.brace + 10 * g.surge * g.up, 45, g.tuck), s * mix(4 - g.raise * .12F, 10, g.tuck), -s * mix(90 + g.raise, 100, g.tuck));
            turn(model.getCube("arm" + n + "2"), w, mix(-44 - 26 * g.up + 16 * g.flare, -90, g.tuck), 0, s * mix(5 - 30 * g.push - m.bend(part) * .5F, 0, g.tuck));
        }
        // The fingers have their places in the mod's own poses: spread and folded
        float fold = Mth.clamp(g.tuck + .3F * g.up, 0, 1);
        for (AdvancedModelBox box : model.getCubes().values()) {
            if (!box.boxName.startsWith("finger")) continue;
            AdvancedModelBox a = fly.getCube(box.boxName), b = dive.getCube(box.boxName);
            if (a == null || b == null) continue;
            float s = box.boxName.startsWith("fingerL") ? 1 : -1, much = 1 - .25F * (box.boxName.charAt(7) - '1'), bend = (-s * (box.boxName.endsWith("2") ? 15 * g.tip : 17 * g.hand) - s * m.bend(part) * .35F) * Mth.clamp(much, .25F, 1), r = Mth.RAD_TO_DEG;
            turn(box, w, mix(a.rotateAngleX, b.rotateAngleX, fold) * r, mix(a.rotateAngleY, b.rotateAngleY, fold) * r, mix(a.rotateAngleZ, b.rotateAngleZ, fold) * r + bend);
        }
        if (Flights.ours(dragon)) {
            AdvancedModelBox body = model.getCube("BodyUpper");
            body.rotateAngleZ *= 1 - w; // the whole dragon leans already
            float tip = Mth.lerp(part, dragon.xRotO, dragon.getXRot()) * (1 - Math.max(g.flare, g.brace)) * .72F - 9 * g.flare * (1 - g.brace) - REAR * g.brace;
            body.rotateAngleX += ((5 + tip) * Mth.DEG_TO_RAD - body.rotateAngleX) * w;
        }
        double b = m.beatsAt(part);
        for (int i = 1; i <= 5; i++) add(model.getCube("Tail" + i), w * (3.2F * g.effort * Motion.stroke(b, .12 + i * .08) + m.tailPitch.at(part) * .1F - 4 * g.flare), w * m.tailYaw.at(part) * .12F);
        for (int i = 1; i <= 3; i++) add(model.getCube("Neck" + i), w * (-2.4F * g.effort * Motion.stroke(b, i * .06) + 4 * g.tuck * (2 - i) - 5 * g.flare * (2 - i) + (i == 1 ? .55F : .14F) * REAR * g.brace + 5 * g.surge * (2 - i)), 0);
        add(model.getCube("Head"), w * .17F * REAR * g.brace, 0); // level, and so is the rider's seat on the first piece of the neck
        for (int i = 1; i <= 3; i++) add(model.getCube("Tail" + i), w * -9 * g.brace, 0);
        for (String n : new String[]{"ThighL", "ThighR"}) add(model.getCube(n), w * (-42 * Math.max(g.flare, g.brace) + 10 * g.tuck + 12 * g.surge), 0); // feet forward to land
    }

    // ---------------- hippogryph and amphithere ----------------

    /** Their wings are built alike: arm, forearm, hand and four feathered fingers. */
    private static void feathers(Wings g, Motion m, float part, float w, AdvancedModelBox[] left, AdvancedModelBox[] right, float[] spread, float[] folded) {
        for (int side = 0; side < 2; side++) {
            float s = side == 0 ? 1 : -1;
            AdvancedModelBox[] wing = side == 0 ? left : right;
            turn(wing[0], w, mix(5 + 8 * g.up - 12 * g.flare - 24 * g.brace, 38, g.tuck), 0, -s * mix(90 + g.raise * .95F, 97, g.tuck));
            turn(wing[1], w, mix(-20 - 14 * g.up + 8 * g.flare, -24, g.tuck), 0, -s * mix(8 + 28 * g.push + m.bend(part) * .5F, -18, g.tuck));
            turn(wing[2], w, mix(spread[0] + 26 * g.up - 10 * g.flare, 85, g.tuck), 0, -s * 20 * g.hand * (1 - g.tuck));
            for (int i = 0; i < 4; i++) turn(wing[3 + i], w, mix(spread[1 + i], folded[i], g.tuck), 0, -s * (5 + 3 * i) * g.tip * (1 - g.tuck));
        }
    }

    private static final String[] SIDES = {"L", "R"};

    /** How much the back of the wings flutters: always a little, more the faster it goes, hardly when they are folded. */
    private static float ripple(Motion m, float part, float w) {
        return FlightConfig.cloth() * w * .55F * (.55F + .55F * Mth.clamp(m.pace.at(part), 0, 2)) * (1 - .6F * m.tuck.at(part));
    }

    private static double waves(Motion m) {
        return m.wavesAt(Minecraft.getInstance().getFrameTime());
    }

    /** The feathers: hand, forearm and arm are held in front, and every long feather shivers in its own time. */
    private static void plumes(Motion m, float part, float w, AdvancedModelBox[]... wings) {
        float cloth = ripple(m, part, w);
        double waves = waves(m);
        for (AdvancedModelBox[] wing : wings) {
            for (int i = 0; i < 3; i++) Cloth.flutter(wing[i], Cloth.Kind.SAIL, 1.7F - i * .5F, cloth * .85F, waves);
            for (int i = 3; i < 7; i++) if (w > .001F && cloth > 0) wing[i].rotateAngleZ += cloth * 2.6F * Mth.DEG_TO_RAD * Mth.sin((float) ((waves * 1.3 + i * .31) % 64) * Mth.TWO_PI);
        }
    }

    private static final float[] FOLDED = {2, 4, 8, 15}, HIPPOGRYPH = {28, 2, 13, 23, 40};

    public static void hippogryph(ModelHippogryph model, EntityHippogryph mount) {
        Motion m = ((FlyingBody) mount).vatra$flight().motion;
        float part = Minecraft.getInstance().getFrameTime(), w = weight(mount, m, part);
        AdvancedModelBox[] left = new AdvancedModelBox[]{model.WingL, model.WingL2, model.WingL3, model.FingerL1, model.FingerL2, model.FingerL3, model.FingerL4},
                right = new AdvancedModelBox[]{model.WingR, model.WingR2, model.WingR3, model.FingerR1, model.FingerR2, model.FingerR3, model.FingerR4};
        if (w <= .001F) {
            plumes(m, part, 0, left, right);
            Cloth.bend(model.Body, -7, 12, 0, 0, 0);
            return;
        }
        Wings g = Wings.of(m, part);
        feathers(g, m, part, w, left, right, HIPPOGRYPH, FOLDED);
        plumes(m, part, w, left, right);
        double b = m.beatsAt(part);
        hippogryphBody(model, mount, m, g, b, part, w);
    }

    /** Everything but the wings: a back that bends, legs that are folded and swing each in its own time, a neck that keeps the head still, and feathers in the wind. */
    private static void hippogryphBody(ModelHippogryph model, EntityHippogryph mount, Motion m, Wings g, double b, float part, float w) {
        double now = mount.tickCount + part;
        float calm = (1 - .7F * g.tuck) * (1 - g.brace), lag = m.tailYaw.at(part), nod = m.tailPitch.at(part), pace = Mth.clamp(m.pace.at(part), 0, 1.3F);
        // The back: hollow as the wings come up, round as they push, curled up to brake, and bent into every turn
        float quiet = 1 - .7F * g.brace; // the fast beats of a stop stay in the wings
        float round = 2.1F * quiet * g.effort * (1 + .9F * g.surge) * Motion.pushing(b, .1) + .45F * sway(now, .09, 0) * calm + 1.9F * g.brace + 1.1F * Mth.clamp(m.load.at(part), -.5F, 1.2F) - .7F * g.tuck;
        float aside = Mth.clamp(lag * .045F, -2.4F, 2.4F) + .35F * sway(now, .053, 1) * calm;
        Cloth.bend(model.Body, -7, 12, round * w, aside * w, w * .035F * sway(now, .16, 0));
        for (AdvancedModelBox box : new AdvancedModelBox[]{model.Neck, model.WingL, model.WingR, model.BackLegR1, model.BackLegR1_1, model.HindThighL, model.HindThighR, model.Tail1}) {
            float t = (box.rotationPointZ + 7) / 12;
            box.rotationPointY += round * w * t * t;
            box.rotationPointX += aside * w * t * t;
            if (box != model.WingL && box != model.WingR) add(box, -w * slope(round, t), w * slope(aside, t));
        }
        // The tail swings behind, every part later than the one before
        AdvancedModelBox[] tail = {model.Tail1, model.Tail2, model.Tail3};
        for (int i = 0; i < 3; i++) add(tail[i], w * (8 * quiet * g.effort * Motion.stroke(b, .18 + i * .14) + nod * .24F + 3.5F * sway(now - i * 5, .11, 2) * calm + (i == 0 ? 22 * g.tuck - 26 * g.flare : 0) - 14 * g.brace),
                w * (lag * .3F + (4 + 2 * i) * sway(now - i * 6, .083, 3) * calm));
        // Neck and head: they swing against the body so that the head stays level, and look into the turn
        float look = Mth.clamp(-lag * .35F, -22, 22) + 9 * sway(now, .031, 4) * calm;
        add(model.Neck, 0, w * look * .35F);
        add(model.Neck2, 0, w * look * .35F);
        add(model.HeadPivot, 0, w * look * .5F);
        gyro(model, mount, m, part, w, 16 * g.tuck - 6 * g.flare + 9 * g.surge + 2 * sway(now, .067, 5) * calm, -10 * g.tuck + 4 * g.flare - 4 * g.surge, -3 * g.surge + 3 * sway(now, .049, 6) * calm);
        model.HeadPivot.rotateAngleZ += w * look * .25F * Mth.DEG_TO_RAD;
        add(model.Jaw, w * (16 * g.brace + 12 * g.surge), 0);
        float wind = (.5F + .5F * pace) * FlightConfig.cloth();
        add(model.Crest1, w * (-16 * g.brace + 4.5F * wind * sway(now, .61, 0)), w * 3 * wind * sway(now, .43, 1));
        add(model.Crest1_1, w * (-20 * g.brace + 5.5F * wind * sway(now, .66, 2)), w * 4 * wind * sway(now, .47, 3));
        add(model.Quill_L, w * (9 * g.brace - 12 * g.surge + 5 * wind * sway(now, .58, 4)), 0);
        add(model.Quill_R, w * (9 * g.brace - 12 * g.surge + 5 * wind * sway(now, .58, 5)), 0);
        // Legs: folded under it at speed, loose when slow, thrown forward with the claws open to brake
        float open = Math.max(g.flare * .7F, g.brace), fold = pace * (1 - open);
        AdvancedModelBox[] arm = {model.BackLegR1, model.BackLegR1_1}, claw = {model.BackLegR2, model.BackLegR2_1}, thigh = {model.HindThighR, model.HindThighL}, shin = {model.HindLegR, model.HindLegL}, foot = {model.HindFootR, model.HindFootL};
        for (int i = 0; i < 2; i++) {
            double own = i * .09;
            float loose = (5 + 5 * (1 - fold)) * calm;
            add(arm[i], w * (7 * quiet * g.effort * Motion.stroke(b, .2 + own) + loose * sway(now, .071, i * 2.4) + 16 * g.tuck - 14 * fold - 74 * open + 10 * g.surge), w * (i == 0 ? 6 : -6) * open);
            add(claw[i], w * (-9 * quiet * g.effort * Motion.stroke(b, .32 + own) + loose * 1.2F * sway(now - 7, .071, i * 2.4) - 12 * g.tuck - 16 * fold + 62 * open), 0);
            add(thigh[i], w * (9 * quiet * g.effort * Motion.stroke(b, .28 + own) + loose * sway(now, .063, 1 + i * 2.1) + 18 * g.tuck + 10 * fold - 66 * open + 14 * g.surge), 0);
            add(shin[i], w * (10 * quiet * g.effort * Motion.stroke(b, .42 + own) + loose * 1.3F * sway(now - 8, .063, 1 + i * 2.1) + 14 * fold + 12 * g.tuck + 20 * open), 0);
            add(foot[i], w * (12 * quiet * g.effort * Motion.stroke(b, .55 + own) + 26 * fold - 18 * open), 0);
        }
    }

    /** Where the head goes when the body rears up under it, in the model's small steps: up and back. */
    public static final float[] PERCH = {3, 3, 4};

    /**
     * Like a chicken's: the head stays where it would be if the body neither bobbed, rocked nor reared up, and the two pieces of the neck make up the difference.
     * neck, neck2, head: degrees on top of the mod's flying pose, all slow. In the plane seen from the side: y down, z back, angles more than 0 lean forward.
     */
    private static void gyro(ModelHippogryph model, EntityHippogryph mount, Motion m, float part, float w, float neck, float neck2, float head) {
        double r = Math.PI / 180, brace = m.brace.at(part), middle = 24 - mount.getBbHeight() * .5 * 16 / 1.2;
        double steady = FlightView.tip(mount, part, false), real = FlightView.tip(mount, part, true);
        // The head without any of it
        double a1 = (67.8 + neck) * r, a2 = a1 + (-33.9 + neck2) * r, a3 = a2 + (-7.8 + head) * r;
        double sy = 9.9, sz = -9.2; // where the neck begins
        double hy = sy + y(a1, -6.8, .2) + y(a2, -7.8, 1.2), hz = sz + z(a1, -6.8, .2) + z(a2, -7.8, 1.2);
        double calm = (steady + REAR * brace) * r;
        double ty = y(calm, hy - middle, hz) - PERCH[0] * brace, tz = z(calm, hy - middle, hz) + PERCH[1] * brace, facing = calm + a3 + PERCH[2] * brace * r;
        // The same spot seen from the body as it really is now
        ty += m.heave(part) * 16 / 1.2;
        double now = real * r, py = y(-now, ty, tz) + middle, pz = z(-now, ty, tz);
        double ny = py - (model.Body.rotationPointY + model.Neck.rotationPointY), nz = pz - (model.Body.rotationPointZ + model.Neck.rotationPointZ);
        double one = Math.hypot(6.8, .2), two = Math.hypot(7.8, 1.2), far = Mth.clamp(Math.hypot(ny, nz), 6, (one + two) * .985);
        double way = Math.atan2(-nz, -ny);
        double b1 = way + Math.acos(Mth.clamp((one * one + far * far - two * two) / (2 * one * far), -1, 1)) - Math.atan2(-.2, 6.8);
        double b2 = way - Math.acos(Mth.clamp((two * two + far * far - one * one) / (2 * two * far), -1, 1)) - Math.atan2(-1.2, 7.8);
        pitch(model.Neck, w, b1 - model.Body.rotateAngleX);
        pitch(model.Neck2, w, b2 - b1);
        pitch(model.HeadPivot, w, facing - now - b2);
    }

    private static void pitch(AdvancedModelBox box, float w, double angle) {
        box.rotateAngleX += (Mth.wrapDegrees((float) Math.toDegrees(angle)) * Mth.DEG_TO_RAD - box.rotateAngleX) * w;
    }

    private static double y(double a, double y, double z) {
        return y * Math.cos(a) - z * Math.sin(a);
    }

    private static double z(double a, double y, double z) {
        return y * Math.sin(a) + z * Math.cos(a);
    }

    /** -1 to 1, never quite the same twice. quick: radians a tick. */
    private static float sway(double now, double quick, double own) {
        return (float) (.65 * Math.sin(now * quick + own) + .35 * Math.sin(now * quick * 1.73 + own * 2.3 + 1));
    }

    /** How steep the bent back is at this spot, in degrees. */
    private static float slope(float bend, float t) {
        return (float) Math.toDegrees(Math.atan(2 * bend * t / 12));
    }

    public static void amphithere(ModelAmphithere model, EntityAmphithere mount) {
        Motion m = ((FlyingBody) mount).vatra$flight().motion;
        m.tail = 1.2F; // a snake
        float part = Minecraft.getInstance().getFrameTime(), w = weight(mount, m, part);
        AdvancedModelBox[] left = new AdvancedModelBox[]{model.WingL, model.WingL2, model.WingL3, model.FingerL1, model.FingerL2, model.FingerL3, model.FingerL4},
                right = new AdvancedModelBox[]{model.WingR, model.WingR2, model.WingR3, model.FingerR1, model.FingerR2, model.FingerR3, model.FingerR4};
        if (w <= .001F || mount.getAnimation() == EntityAmphithere.ANIMATION_WING_BLAST) {
            plumes(m, part, 0, left, right);
            return;
        }
        Wings g = Wings.of(m, part);
        float r = Mth.RAD_TO_DEG;
        float[] spread = {model.WingL3.defaultRotationX * r, model.FingerL1.defaultRotationX * r, model.FingerL2.defaultRotationX * r, model.FingerL3.defaultRotationX * r, model.FingerL4.defaultRotationX * r};
        feathers(g, m, part, w, left, right, spread, FOLDED);
        plumes(m, part, w, left, right);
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
        for (int i = 0; i < 3; i++) add(neck[i], w * (-2.5F * wave * Motion.stroke(slow, .05 * i) + 5 * g.tuck * (1 - i) - 7 * g.flare * (1 - i) + .3F * REAR * g.brace), 0);
    }
}
