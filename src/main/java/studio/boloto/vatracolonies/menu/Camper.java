package studio.boloto.vatracolonies.menu;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the character by the fire is doing. Sits with small idle actions until told to look at itself or to leave.
 * Only works out poses; time is in seconds and comes from outside.
 */
final class Camper {
    enum Act { SIT, LOOK_AT_SELF, WALK_OFF }

    /** Idle round: rest, poke the fire, rest, clean the blade, rest, warm the hands. Seconds from the start of the round. */
    private static final float POKE = 7, POKE_END = 17, CLEAN = 22, CLEAN_END = 36, WARM = 40, WARM_END = 47, ROUND = 50;
    /** From the knee to the thing, and from there to where it is used. */
    private static final float REACH = 0.9f, LIFT = 1.6f;
    private static final float RISE = 1.25f, LOOK_END = 8.1f;
    /** While looking at itself: it has turned to the viewer, and it has seen everything and is about to turn back. */
    private static final float FACING = RISE + 0.6f, LOOKED = LOOK_END - RISE - 0.6f;
    /** Putting a thing back when something interrupts. */
    private static final float PUT_BACK = 1.1f;
    /** The hips are this much above the seat: half a thigh. */
    private static final float SEAT_TO_HIP = 2.1f * CamperBody.PX;
    private static final float WALK_SPEED = 1.9f;
    private static final float HIPS = 12 * CamperBody.PX;

    private final float x, z, yaw, seat, back, cameraYaw;
    private final float[][] path;
    private Act act = Act.SIT;
    private float since;
    /** Something else was put on it while it was looking, so it looks once more. */
    private boolean again;
    private Pose last;
    /** Where the things are, from the camper's feet: x to its left, z ahead. They move on their own paths and the hands go with them. */
    final Thing stick = new Thing(new Vector3f(-0.52f, 0.62f, 0.27f), new Vector3f(-0.12f, -1, 0.22f), new Vector3f(1, 0, 0.1f));
    final Thing blade = new Thing(new Vector3f(-0.66f, 0.66f, 0.0f), new Vector3f(0.08f, -1, -0.12f), new Vector3f(0.35f, 0, 1));
    /** Where each hand wants to be and how much (0 to 1), right then left. */
    final Vector3f[] hand = {new Vector3f(), new Vector3f()};
    final float[] grip = new float[2];
    private final Pose smooth = new Pose();
    private boolean started;
    private float lastNow, putBack = -10;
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
        this.back = -0.35f;
        this.cameraYaw = cameraYaw;
        this.path = path;
    }

    Act act() {
        return act;
    }

    /** A thing the camper uses: the spot its grip is at, and how it is turned. Its length runs along +y. */
    static final class Thing {
        final Vector3f restAt, at;
        final Quaternionf rest, turn;
        /** Where it was when it had to be put back. */
        final Vector3f fromAt = new Vector3f();
        final Quaternionf fromTurn = new Quaternionf();

        Thing(Vector3f at, Vector3f along, Vector3f face) {
            restAt = at;
            this.at = new Vector3f(at);
            rest = Camper.turned(along, face);
            turn = new Quaternionf(rest);
        }

        void lie() {
            at.set(restAt);
            turn.set(rest);
        }

        boolean away() {
            return at.distanceSquared(restAt) > 1e-6f;
        }

        /** Out of the ground along its own length first, then over to where it is used; share 0 is at rest. */
        void carry(Vector3f to, Quaternionf turnTo, float share) {
            Vector3f pulled = spun(rest, 0, -0.55f, 0).add(restAt);
            float s = share, r = 1 - s;
            at.set(restAt).mul(r * r).add(pulled.mul(2 * r * s)).add(new Vector3f(to).mul(s * s));
            rest.slerp(turnTo, Pose.ramp(s, 0.22f, 1), turn);
        }

        /** A spot this far along the thing from its grip. */
        Vector3f along(float d) {
            return spun(turn, 0, d, 0).add(at);
        }

        private static Vector3f spun(Quaternionf q, float x, float y, float z) {
            return q.transform(new Vector3f(x, y, z));
        }
    }

    /** The turn that points a thing along one way with its flat side to another. */
    static Quaternionf turned(Vector3f along, Vector3f face) {
        Vector3f y = new Vector3f(along).normalize(), z = new Vector3f(face), x = new Vector3f();
        z.sub(new Vector3f(y).mul(z.dot(y))).normalize();
        y.cross(z, x);
        return new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, y, z));
    }

    void start(Act next, float now) {
        if (act == next && next != Act.SIT) return;
        // whatever is in the hand goes back first
        float wait = act == Act.SIT && next != Act.SIT && (stick.away() || blade.away()) ? PUT_BACK : 0;
        if (wait > 0) {
            putBack = now;
            for (Thing thing : new Thing[]{stick, blade}) {
                thing.fromAt.set(thing.at);
                thing.fromTurn.set(thing.turn);
            }
        }
        act = next;
        since = now + wait;
        again = false;
    }

    /** Gets up to look at itself. Already on its feet, it goes on and then starts over, without sitting down in between. */
    void lookAtSelf(float now) {
        if (act == Act.LOOK_AT_SELF) again = now - since > FACING;
        else if (act == Act.SIT) start(Act.LOOK_AT_SELF, now);
    }

    /** Seconds since the current act began. Below 0 while something is still being put back. */
    float into(float now) {
        return now - since;
    }

    Pose update(float now) {
        float t = now - since;
        if (act == Act.LOOK_AT_SELF && again && lastNow - since < LOOKED && t >= LOOKED) {
            again = false;
            since = now - FACING;
            t = FACING;
        }
        if (act == Act.LOOK_AT_SELF && t > LOOK_END) {
            boolean more = again;
            start(Act.SIT, now);
            if (more) start(Act.LOOK_AT_SELF, now);
            t = 0;
        }
        stirring = 0;
        grip[0] = grip[1] = 0;
        Pose p;
        if (act == Act.SIT) p = sit(t, now);
        else if (t < 0) p = puttingBack(now);
        else {
            stick.lie();
            blade.lie();
            p = act == Act.WALK_OFF ? walk(t, now) : look(t, now);
        }

        // the body follows softly, the head and arms a little later than the back
        float dt = Math.min(0.1f, now - lastNow);
        lastNow = now;
        if (!started) {
            started = true;
            smooth.towards(p, 1);
        } else {
            for (int i = 0; i < Pose.SIZE; i++) {
                float lag = i <= Pose.HIP_Z || i >= Pose.R_FOOT ? 0 : i <= Pose.ROLL ? 0.07f : i <= Pose.HEAD_TILT ? 0.13f : 0.10f;
                smooth.v[i] += (p.v[i] - smooth.v[i]) * (lag == 0 ? 1 : 1 - (float) Math.exp(-dt / lag));
            }
        }
        last = smooth;
        return smooth;
    }

    // ---- sitting

    private Pose sitting(float now) {
        float breath = (float) Math.sin(now * 1.7), shift = (float) Math.sin(now * 0.37) + 0.5f * (float) Math.sin(now * 0.83 + 1);
        Pose p = new Pose();
        p.set(Pose.X, x, z, yaw).set(Pose.HIP_Y, seat + SEAT_TO_HIP, back);
        p.set(Pose.LEAN, 19 + breath * 1.3f + shift * 1.5f, shift * 2.5f, shift * 1.6f).set(Pose.HEAD_DOWN, 4 - breath * 0.8f, 0, -shift * 1.5f);
        p.set(Pose.R_ARM, 34, -4, 6, 46).set(Pose.L_ARM, 34, -4, 6, 46);
        p.set(Pose.R_FOOT, 0.05f, 0, 13).set(Pose.L_FOOT, 0.0f, 0, 17);
        return p;
    }

    /** Where a hand rests: on its knee, with the fingers over the edge. */
    private static Vector3f knee(int side, float now) {
        float breath = (float) Math.sin(now * 1.7 + side);
        return new Vector3f(side == 0 ? -0.20f : 0.21f, 0.50f + breath * 0.004f, side == 0 ? 0.04f : -0.02f);
    }

    private void hold(int side, Vector3f at, float weight) {
        hand[side].set(at);
        grip[side] = weight;
    }

    private Pose sit(float t, float now) {
        float r = t % ROUND;
        stick.lie();
        blade.lie();
        Pose p = sitting(now);
        hold(0, knee(0, now), 1);
        hold(1, knee(1, now), 1);
        float poke = window(r, POKE, POKE_END), clean = window(r, CLEAN, CLEAN_END), warm = window(r, WARM, WARM_END);
        glance(p, now, 1 - Math.max(poke, Math.max(clean, warm)));
        if (poke > 0) poke(p, r, now, poke);
        if (clean > 0) clean(p, r, now, clean);
        if (warm > 0) warm(p, now, warm);
        return p;
    }

    private static float window(float t, float start, float end) {
        return Pose.ramp(t, start, start + REACH) * (1 - Pose.ramp(t, end - REACH, end));
    }

    /** 0 while the thing is still where it lies, 1 when it is being used. */
    private static float lifted(float t, float start, float end) {
        return Pose.ramp(t, start + REACH, start + REACH + LIFT) * (1 - Pose.ramp(t, end - REACH - LIFT, end - REACH));
    }

    /** The right hand goes from the knee, a little outwards, to the thing, and stays on it while it is carried. */
    private void fetch(Thing thing, float reach, float now) {
        if (reach >= 1) {
            hold(0, thing.at, 1);
            return;
        }
        Vector3f from = knee(0, now), over = new Vector3f(from).lerp(thing.restAt, 0.5f).add(-0.05f, 0.14f, 0.04f);
        float s = reach, q = 1 - s;
        hold(0, from.mul(q * q).add(over.mul(2 * q * s)).add(new Vector3f(thing.restAt).mul(s * s)), 1);
    }

    /** Bending to the right, where the stick and the blade are. */
    private Pose reach(float now, boolean far) {
        Pose p = sitting(now);
        p.set(Pose.LEAN, far ? 27 : 19, far ? -10 : -20, 9).set(Pose.HEAD_DOWN, 20, far ? -30 : -42, 0);
        p.set(Pose.R_ARM, 34, 14, 16, 30);
        return p;
    }

    private void poke(Pose p, float t, float now, float window) {
        float up = lifted(t, POKE, POKE_END), stir = now * 2.7f;
        float work = Pose.ramp(t, POKE + 2.6f, POKE + 3.3f) * (1 - Pose.ramp(t, POKE_END - 3.3f, POKE_END - 2.5f));
        float push = (float) Math.sin(stir) * work, round = (float) Math.cos(stir * 0.63f) * work;
        stirring = work * (0.5f + 0.5f * (float) Math.sin(stir));
        Vector3f to = new Vector3f(-0.40f + 0.02f * round, 0.66f + 0.02f * round, 0.26f + 0.06f * push), ember = new Vector3f(-0.66f + 0.10f * round, 0.24f, 1.10f + 0.05f * push);
        stick.carry(to, turned(ember.sub(to), new Vector3f(1, 0.4f, 0)), up);
        fetch(stick, window, now);
        Pose q = sitting(now);
        q.set(Pose.LEAN, 26 + 3 * push, -13 + 2 * round, 3).set(Pose.L_ARM, 30, 6, 24, 50).set(Pose.HEAD_DOWN, 10, -16 + 3 * round, 0).set(Pose.R_ARM, 46, 6, 14, 40);
        p.towards(reach(now, true).towards(q, up), window);
    }

    private void clean(Pose p, float t, float now, float window) {
        float up = lifted(t, CLEAN, CLEAN_END);
        // slow strokes along the blade, and near the end the blade is held up to the firelight
        float stroke = 0.5f - 0.5f * (float) Math.cos(now * 2.3f);
        float work = Pose.ramp(t, CLEAN + 2.6f, CLEAN + 3.7f) * (1 - Pose.ramp(t, CLEAN_END - 7.2f, CLEAN_END - 6.1f));
        float admire = Pose.ramp(t, CLEAN_END - 6.1f, CLEAN_END - 5.0f) * (1 - Pose.ramp(t, CLEAN_END - 3.6f, CLEAN_END - 2.5f));
        float tilt = (float) Math.sin(now * 1.5f);
        Vector3f lap = new Vector3f(-0.27f, 0.66f, 0.13f), high = new Vector3f(-0.34f, 0.84f, 0.22f);
        Quaternionf across = turned(new Vector3f(1, 0.16f + 0.03f * tilt, 0.10f), new Vector3f(0, 0.75f, -1));
        Quaternionf raised = turned(new Vector3f(0.10f, 1, 0.62f), new Vector3f(1, 0.2f * tilt, -0.35f + 0.5f * tilt));
        blade.carry(lap.lerp(high, admire), across.slerp(raised, admire), up);
        fetch(blade, window, now);
        // the left hand comes over the top of the blade, not through it
        float over = (float) Math.sin(Math.PI * work);
        hold(1, knee(1, now).lerp(blade.along(0.34f + 0.30f * stroke).add(0, 0.095f, -0.04f), work).add(0.10f * over, 0.17f * over, 0.05f * over), 1);
        Pose q = sitting(now);
        q.set(Pose.LEAN, 17, 3 + 3 * stroke, 0).set(Pose.HEAD_DOWN, 24, 6 + 7 * stroke, 0).set(Pose.R_ARM, 20, -8, 12, 74).set(Pose.L_ARM, 24, -14, 14, 66);
        Pose light = sitting(now);
        light.set(Pose.LEAN, 9, -5, 0).set(Pose.HEAD_DOWN, 0, -14, 6).set(Pose.R_ARM, 44, 0, 10, 58);
        p.towards(reach(now, false).towards(q.towards(light, admire), up), window);
    }

    /** Both palms to the fire, rubbed together now and then. */
    private void warm(Pose p, float now, float window) {
        float rub = Pose.smooth((float) Math.sin(now * 1.1f) * 2), quick = (float) Math.sin(now * 11) * rub;
        for (int side = 0; side < 2; side++) {
            float out = side == 0 ? -1 : 1;
            Vector3f to = new Vector3f(-0.13f + out * (0.17f - 0.085f * rub), 0.74f + 0.012f * (float) Math.sin(now * 2 + side), 0.29f - 0.07f * rub + out * 0.03f * quick);
            hold(side, knee(side, now).lerp(to, window), 1);
        }
        Pose q = sitting(now);
        q.add(Pose.LEAN, 7).add(Pose.TWIST, -11).add(Pose.HEAD_DOWN, 5).add(Pose.HEAD_YAW, -14);
        q.set(Pose.R_ARM, 44, -4, 10, 46).set(Pose.L_ARM, 44, -4, 10, 46);
        p.towards(q, window);
    }

    private Pose puttingBack(float now) {
        float t = now - putBack, share = Pose.ramp(t, 0, PUT_BACK * 0.7f), let = Pose.ramp(t, PUT_BACK * 0.7f, PUT_BACK);
        Thing used = stick.fromAt.distanceSquared(stick.restAt) > blade.fromAt.distanceSquared(blade.restAt) ? stick : blade;
        used.carry(used.fromAt, used.fromTurn, 1 - share);
        hold(0, new Vector3f(used.at).lerp(knee(0, now), let), 1);
        hold(1, knee(1, now), 1);
        return reach(now, used == stick).towards(sitting(now), let);
    }

    /** Looks at the fire, the sky and around, a new direction every few seconds; the shoulders go along a little. */
    private static void glance(Pose p, float now, float share) {
        float every = 3.7f;
        int n = (int) (now / every);
        float into = Pose.ramp(now - n * every, 0, 1.0f);
        for (int axis = 0; axis < 2; axis++) {
            float a = glanceAt(n - 1, axis), b = glanceAt(n, axis), to = (a + (b - a) * into) * share;
            p.add(axis == 0 ? Pose.HEAD_YAW : Pose.HEAD_DOWN, to);
            if (axis == 0) p.add(Pose.TWIST, to * 0.16f);
        }
    }

    private static float glanceAt(int n, int axis) {
        if (Math.floorMod(n, 3) == 0) return axis == 0 ? -12 : 6; // back to the fire now and then
        double r = Math.sin(n * 78.233 + axis * 37.719) * 43758.5453;
        float f = (float) (r - Math.floor(r)) * 2 - 1;
        return axis == 0 ? f * 48 : f * 13 - 5;
    }

    // ---- on its feet

    private Pose standing(float now) {
        float breath = (float) Math.sin(now * 1.7);
        Pose p = new Pose();
        p.set(Pose.X, x, z, yaw).set(Pose.HIP_Y, HIPS, 0);
        p.set(Pose.LEAN, 1 + breath * 0.5f, 0, 0);
        p.set(Pose.R_ARM, 3 + breath, 0, 4, 8).set(Pose.L_ARM, 1 - breath, 0, 4, 8);
        p.set(Pose.R_FOOT, 0.03f, 0, 4).set(Pose.L_FOOT, -0.02f, 0, 6);
        return p;
    }

    /** Gets up from the seat: leans over the feet first, then straightens. t from 0 to RISE. */
    private Pose rising(float t, float now) {
        float forward = Pose.ramp(t, 0, RISE * 0.62f), up = Pose.ramp(t, RISE * 0.3f, RISE);
        Pose p = sitting(now).towards(standing(now), up);
        p.v[Pose.HIP_Z] = back * (1 - forward);
        p.v[Pose.HIP_Y] = seat + SEAT_TO_HIP + (HIPS - seat - SEAT_TO_HIP) * up;
        float over = (float) Math.sin(Math.PI * Math.min(1, t / RISE));
        // pushes itself up from the knees
        float push = 1 - Pose.ramp(t, RISE * 0.45f, RISE * 0.8f);
        for (int side = 0; side < 2; side++) hold(side, knee(side, now).add((side == 0 ? -0.17f : 0.17f) * forward, 0.06f * forward, 0.10f * forward), push);
        p.add(Pose.R_ARM + 2, 16 * over).add(Pose.L_ARM + 2, 16 * over).add(Pose.LEAN, 17 * over).add(Pose.HEAD_DOWN, -8 * over).add(Pose.R_ARM, 10 * over).add(Pose.L_ARM, 10 * over);
        return p;
    }

    private Pose look(float t, float now) {
        if (t < RISE) return rising(t, now);
        float sitDown = LOOK_END - RISE;
        if (t > sitDown) return rising(Math.max(0, LOOK_END - t), now);

        float turn = Pose.wrap(cameraYaw - yaw);
        Pose p = standing(now);
        p.v[Pose.YAW] = yaw + turn * Pose.ramp(t, RISE, RISE + 0.6f) * (1 - Pose.ramp(t, sitDown - 0.6f, sitDown));
        // and a little away from the log, or the heels would be in it
        float away = 0.17f * Pose.ramp(t, RISE, RISE + 0.6f) * (1 - Pose.ramp(t, sitDown - 0.6f, sitDown));
        p.v[Pose.X] += away * (float) Math.sin(Math.toRadians(yaw));
        p.v[Pose.Z] += away * (float) Math.cos(Math.toRadians(yaw));
        step(p, t, RISE, RISE + 0.6f);
        step(p, t, sitDown - 0.6f, sitDown);

        // both hands, front and back
        float turnHands = (float) Math.sin((t - 1.85f) * 3.2f);
        Pose hands = standing(now);
        hands.set(Pose.X, p.v[Pose.X], p.v[Pose.Z]);
        hands.v[Pose.YAW] = p.v[Pose.YAW];
        hands.set(Pose.LEAN, 4, 5 * turnHands, 0).set(Pose.HEAD_DOWN, 26, 14 * turnHands, 0);
        hands.set(Pose.R_ARM, 48 + 7 * turnHands, 6, 6, 52).set(Pose.L_ARM, 48 - 7 * turnHands, 6, 6, 52);
        p.towards(hands, bump(t, 1.65f, 3.5f));

        // over the shoulder, down the back
        Pose behind = standing(now);
        behind.set(Pose.X, p.v[Pose.X], p.v[Pose.Z]);
        behind.v[Pose.YAW] = p.v[Pose.YAW] + 62;
        behind.set(Pose.LEAN, -2, 24, 0).set(Pose.HEAD_DOWN, 24, 52, 0).set(Pose.R_ARM, 14, 0, 14, 22).set(Pose.L_ARM, -24, 0, 18, 16);
        p.towards(behind, bump(t, 3.4f, 5.0f));

        // and the legs, one foot forward
        Pose legs = standing(now);
        legs.set(Pose.X, p.v[Pose.X], p.v[Pose.Z]);
        legs.v[Pose.YAW] = p.v[Pose.YAW];
        legs.set(Pose.LEAN, 15, -4, 0).set(Pose.HEAD_DOWN, 36, -8, 0).set(Pose.R_ARM, -8, 0, 13, 18).set(Pose.L_ARM, -8, 0, 13, 18);
        legs.set(Pose.R_FOOT, 0.25f, 0.09f + 0.03f * (float) Math.sin(t * 7), 10);
        p.towards(legs, bump(t, 4.9f, 6.3f));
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
    static final float WALK_TIME = 3.2f;
}
