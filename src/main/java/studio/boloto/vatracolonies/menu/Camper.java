package studio.boloto.vatracolonies.menu;

/**
 * What the character by the fire is doing. Sits with small idle actions until told to look at itself or to leave.
 * Only works out poses; time is in seconds and comes from outside.
 */
final class Camper {
    enum Act { SIT, LOOK_AT_SELF, WALK_OFF }

    /** Idle round: rest, poke the fire, rest, clean the blade. Seconds from the start of the round. */
    private static final float POKE = 9, POKE_END = 17, CLEAN = 24, CLEAN_END = 36, ROUND = 42;
    /** Reaching down for a thing and lifting it. */
    private static final float REACH = 0.7f, LIFT = 1.4f;
    private static final float RISE = 1.0f, LOOK_END = 7.6f;
    private static final float WALK_SPEED = 1.9f;
    private static final float HIPS = 12 * CamperBody.PX;

    private final float x, z, yaw, seat, back, cameraYaw;
    private final float[][] path;
    private Act act = Act.SIT;
    private float since;
    private Pose last, from;
    private float blendStart = -10;
    boolean stickInHand, bladeInHand;
    /** 0 to 1 while the stick stirs the embers, for extra sparks. */
    float stirring;

    /**
     * @param x,z       where the feet are when sitting
     * @param yaw       the way it sits, degrees, 0 is south
     * @param seat      height of the seat
     * @param cameraYaw the way to face to look at the viewer
     * @param path      points to walk through when leaving
     */
    Camper(float x, float z, float yaw, float seat, float cameraYaw, float[][] path) {
        this.x = x;
        this.z = z;
        this.yaw = yaw;
        this.seat = seat;
        this.back = -0.44f;
        this.cameraYaw = cameraYaw;
        this.path = path;
    }

    Act act() {
        return act;
    }

    void start(Act next, float now) {
        if (act == next && next != Act.SIT) return;
        act = next;
        since = now;
        from = last;
        blendStart = now;
    }

    /** Seconds since the current act began. */
    float into(float now) {
        return now - since;
    }

    Pose update(float now) {
        float t = now - since;
        if (act == Act.LOOK_AT_SELF && t > LOOK_END) {
            start(Act.SIT, now);
            t = 0;
        }
        stirring = 0;
        Pose p = switch (act) {
            case SIT -> sit(t, now);
            case LOOK_AT_SELF -> look(t, now);
            case WALK_OFF -> walk(t, now);
        };
        if (from != null) {
            float share = Pose.smooth((now - blendStart) / 0.45f);
            if (share >= 1) from = null;
            else p = from.copy().towards(p, share);
        }
        last = p;
        return p;
    }

    private Pose sitting(float now) {
        float breath = (float) Math.sin(now * 1.7);
        Pose p = new Pose();
        p.set(Pose.X, x, z, yaw).set(Pose.HIP_Y, seat + 0.11f, back);
        p.set(Pose.LEAN, 17 + breath * 1.1f, 0, 0).set(Pose.HEAD_DOWN, 7 - breath * 0.6f, 0, 0);
        // forearms resting on the knees
        p.set(Pose.R_ARM, 42 - breath, -8, 6, 42).set(Pose.L_ARM, 45 - breath, -6, 6, 38);
        p.set(Pose.R_FOOT, 0.06f, 0, 9).set(Pose.L_FOOT, 0.0f, 0, 12);
        p.set(Pose.STICK_ANGLE, 100).set(Pose.BLADE_ANGLE, 90, 0);
        return p;
    }

    private Pose sit(float t, float now) {
        float r = t % ROUND;
        Pose p = sitting(now);
        float busy = Math.max(window(r, POKE, POKE_END), window(r, CLEAN, CLEAN_END));
        glance(p, now, 1 - busy);

        float poke = window(r, POKE, POKE_END), clean = window(r, CLEAN, CLEAN_END);
        stickInHand = r > POKE + REACH && r < POKE_END - REACH;
        bladeInHand = r > CLEAN + REACH && r < CLEAN_END - REACH;
        if (poke > 0) p.towards(reaching(r, POKE, POKE_END) ? reach(now) : poking(r, now), poke);
        if (clean > 0) p.towards(reaching(r, CLEAN, CLEAN_END) ? reach(now) : cleaning(r, now), clean);
        return p;
    }

    /** How far into an action the camper is: rises to 1 by the time the hand reaches the thing, dips never, falls at the end. */
    private static float window(float t, float start, float end) {
        return Pose.ramp(t, start, start + REACH) * (1 - Pose.ramp(t, end - REACH, end));
    }

    private static boolean reaching(float t, float start, float end) {
        return t < start + REACH || t > end - REACH;
    }

    /** From the reach into the action and back, so the two poses meet without a jump. */
    private static float lifted(float t, float start, float end) {
        return Pose.ramp(t, start + REACH, start + LIFT) * (1 - Pose.ramp(t, end - LIFT, end - REACH));
    }

    /** Bending down to the right, where the stick and the blade lie. */
    private Pose reach(float now) {
        Pose p = sitting(now);
        p.set(Pose.LEAN, 34, -18, 14).set(Pose.HEAD_DOWN, 22, -28, 0);
        p.set(Pose.R_ARM, 38, 12, 16, 8);
        return p;
    }

    private Pose poking(float t, float now) {
        Pose p = sitting(now);
        float up = lifted(t, POKE, POKE_END), stir = now * 3.1f;
        float work = Pose.ramp(t, POKE + 2, POKE + 2.6f) * (1 - Pose.ramp(t, POKE_END - 2.6f, POKE_END - 2));
        stirring = work * (0.5f + 0.5f * (float) Math.sin(stir));
        p.set(Pose.LEAN, 27 + 2 * (float) Math.sin(stir) * work, -26, 0).set(Pose.HEAD_DOWN, 14, -4, 0);
        p.set(Pose.R_ARM, 58 + 5 * (float) Math.sin(stir) * work, 4 + 6 * (float) Math.cos(stir * 0.6f) * work, 4, 12 - 8 * (float) Math.sin(stir) * work);
        p.set(Pose.STICK_ANGLE, 152);
        return reach(now).towards(p, up);
    }

    private Pose cleaning(float t, float now) {
        Pose p = sitting(now);
        float up = lifted(t, CLEAN, CLEAN_END);
        // slow strokes along the blade, and near the end the blade is held up to the firelight
        float stroke = 0.5f - 0.5f * (float) Math.cos(now * 2.6f);
        p.set(Pose.LEAN, 14, 4, 0).set(Pose.HEAD_DOWN, 27, 10 + 6 * stroke, 0);
        p.set(Pose.R_ARM, 6, -12, 10, 78).set(Pose.L_ARM, 16 + 14 * stroke, -40 + 36 * stroke, 6, 70 - 20 * stroke);
        p.set(Pose.BLADE_ANGLE, 84, 62);
        float admire = Pose.ramp(t, CLEAN_END - 4.6f, CLEAN_END - 3.9f) * (1 - Pose.ramp(t, CLEAN_END - 2.2f, CLEAN_END - 1.5f));
        if (admire > 0) {
            Pose q = sitting(now);
            q.set(Pose.LEAN, 6, 0, 0).set(Pose.HEAD_DOWN, -4, -8, 5);
            q.set(Pose.R_ARM, 62, -10, 2, 40).set(Pose.BLADE_ANGLE, 82, 5 + 25 * (float) Math.sin(now * 1.6f));
            p.towards(q, admire);
        }
        return reach(now).towards(p, up);
    }

    /** Looks at the fire, the sky and around, a new direction every few seconds. */
    private static void glance(Pose p, float now, float share) {
        float every = 3.7f;
        int n = (int) (now / every);
        float into = Pose.ramp(now - n * every, 0, 0.7f);
        for (int axis = 0; axis < 2; axis++) {
            float a = glanceAt(n - 1, axis), b = glanceAt(n, axis);
            p.add(axis == 0 ? Pose.HEAD_YAW : Pose.HEAD_DOWN, (a + (b - a) * into) * share);
        }
    }

    private static float glanceAt(int n, int axis) {
        if (Math.floorMod(n, 3) == 0) return axis == 0 ? 0 : 6; // back to the fire now and then
        double r = Math.sin(n * 78.233 + axis * 37.719) * 43758.5453;
        float f = (float) (r - Math.floor(r)) * 2 - 1;
        return axis == 0 ? f * 48 : f * 13 - 5;
    }

    private Pose standing(float now) {
        float breath = (float) Math.sin(now * 1.7);
        Pose p = new Pose();
        p.set(Pose.X, x, z, yaw).set(Pose.HIP_Y, HIPS, 0);
        p.set(Pose.LEAN, 1 + breath * 0.5f, 0, 0);
        p.set(Pose.R_ARM, 3 + breath, 0, 4, 8).set(Pose.L_ARM, 1 - breath, 0, 4, 8);
        p.set(Pose.R_FOOT, 0.03f, 0, 4).set(Pose.L_FOOT, -0.02f, 0, 6);
        p.set(Pose.STICK_ANGLE, 100).set(Pose.BLADE_ANGLE, 90, 0);
        return p;
    }

    /** Gets up from the seat: leans over the feet first, then straightens. t from 0 to RISE. */
    private Pose rising(float t, float now) {
        float forward = Pose.ramp(t, 0, RISE * 0.62f), up = Pose.ramp(t, RISE * 0.3f, RISE);
        Pose p = sitting(now).towards(standing(now), up);
        p.v[Pose.HIP_Z] = back * (1 - forward);
        p.v[Pose.HIP_Y] = seat + 0.11f + (HIPS - seat - 0.11f) * up;
        float over = (float) Math.sin(Math.PI * Math.min(1, t / RISE));
        p.add(Pose.LEAN, 26 * over).add(Pose.HEAD_DOWN, -8 * over).add(Pose.R_ARM, 10 * over).add(Pose.L_ARM, 10 * over);
        return p;
    }

    private Pose look(float t, float now) {
        stickInHand = bladeInHand = false;
        if (t < RISE) return rising(t, now);
        float sitDown = LOOK_END - RISE;
        if (t > sitDown) return rising(Math.max(0, LOOK_END - t), now);

        float turn = Pose.wrap(cameraYaw - yaw);
        Pose p = standing(now);
        p.v[Pose.YAW] = yaw + turn * Pose.ramp(t, RISE, RISE + 0.6f) * (1 - Pose.ramp(t, sitDown - 0.6f, sitDown));
        step(p, t, RISE, RISE + 0.6f);
        step(p, t, sitDown - 0.6f, sitDown);

        // both hands, front and back
        float turnHands = (float) Math.sin((t - 1.6f) * 3.2f);
        Pose hands = standing(now);
        hands.v[Pose.YAW] = p.v[Pose.YAW];
        hands.set(Pose.LEAN, 4, 5 * turnHands, 0).set(Pose.HEAD_DOWN, 26, 14 * turnHands, 0);
        hands.set(Pose.R_ARM, 48 + 7 * turnHands, 6, 6, 52).set(Pose.L_ARM, 48 - 7 * turnHands, 6, 6, 52);
        p.towards(hands, bump(t, 1.4f, 3.2f));

        // over the shoulder, down the back
        Pose behind = standing(now);
        behind.v[Pose.YAW] = p.v[Pose.YAW] + 62;
        behind.set(Pose.LEAN, -2, 24, 0).set(Pose.HEAD_DOWN, 24, 52, 0).set(Pose.R_ARM, 14, 0, 14, 22).set(Pose.L_ARM, -24, 0, 18, 16);
        p.towards(behind, bump(t, 3.1f, 4.7f));

        // and the legs, one foot forward
        Pose legs = standing(now);
        legs.v[Pose.YAW] = p.v[Pose.YAW];
        legs.set(Pose.LEAN, 15, -4, 0).set(Pose.HEAD_DOWN, 36, -8, 0).set(Pose.R_ARM, -8, 0, 13, 18).set(Pose.L_ARM, -8, 0, 13, 18);
        legs.set(Pose.R_FOOT, 0.25f, 0.09f + 0.03f * (float) Math.sin(t * 7), 10);
        p.towards(legs, bump(t, 4.6f, 6.0f));
        return p;
    }

    private static float bump(float t, float start, float end) {
        return Pose.ramp(t, start, start + 0.4f) * (1 - Pose.ramp(t, end - 0.4f, end));
    }

    /** Small steps on the spot while turning. */
    private static void step(Pose p, float t, float start, float end) {
        if (t <= start || t >= end) return;
        float s = (float) Math.sin((t - start) / (end - start) * Math.PI * 2);
        p.v[Pose.R_FOOT + 1] += Math.max(0, s) * 0.09f;
        p.v[Pose.L_FOOT + 1] += Math.max(0, -s) * 0.09f;
    }

    private Pose walk(float t, float now) {
        stickInHand = bladeInHand = false;
        if (t < RISE * 0.9f) {
            lastWalk = now;
            return rising(t / 0.9f, now);
        }
        t -= RISE * 0.9f;

        // speeds up over the first half second
        float gone = t < 0.5f ? WALK_SPEED * t * t : WALK_SPEED * (t - 0.25f);
        float px = x, pz = z, left = gone, heading = yaw;
        for (int i = 0; i < path.length; i++) {
            float dx = path[i][0] - px, dz = path[i][1] - pz, length = (float) Math.sqrt(dx * dx + dz * dz);
            heading = (float) Math.toDegrees(Math.atan2(dx, dz));
            if (left <= length || i == path.length - 1) {
                px += dx / length * left;
                pz += dz / length * left;
                break;
            }
            left -= length;
            px = path[i][0];
            pz = path[i][1];
        }
        float before = last == null ? yaw : last.v[Pose.YAW];
        float pace = Math.min(1, t / 0.5f), phase = gone * 4.6f;
        Pose p = standing(now);
        p.set(Pose.X, px, pz, 0);
        // turns towards where it is going, the head first
        float turned = Pose.wrap(heading - before);
        p.v[Pose.YAW] = before + turned * (1 - (float) Math.exp(-7 * Math.min(0.1f, now - lastWalk)));
        lastWalk = now;
        p.v[Pose.HEAD_YAW] = Math.max(-45, Math.min(45, turned * 0.7f));
        p.v[Pose.LEAN] = 5 * pace;
        p.v[Pose.TWIST] = 5 * (float) Math.sin(phase) * pace;
        foot(p, Pose.R_FOOT, phase, pace);
        foot(p, Pose.L_FOOT, phase + (float) Math.PI, pace);
        p.v[Pose.HIP_Y] = HIPS - (0.02f + 0.025f * (float) Math.abs(Math.cos(phase))) * pace;
        float swing = (float) Math.sin(phase) * 30 * pace;
        p.set(Pose.R_ARM, 4 - swing, 0, 4, 14 + 8 * pace).set(Pose.L_ARM, 4 + swing, 0, 4, 14 + 8 * pace);
        return p;
    }

    private float lastWalk;

    private static void foot(Pose p, int at, float phase, float pace) {
        p.v[at] = 0.33f * (float) Math.sin(phase) * pace;
        p.v[at + 1] = 0.13f * Math.max(0, (float) Math.cos(phase)) * pace;
    }

    /** How long after leaving the picture cuts to the loading screen. */
    static final float WALK_TIME = 3.0f;
}
