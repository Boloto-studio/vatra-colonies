package studio.boloto.vatracolonies.menu;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the player's character from a pose, with the normal skin layout. The game's own player model is not used on purpose: it needs a
 * player in a world, can't bend knees or elbows, and Epic Fight, Entity Model Features and Embeddium all change it.
 */
final class CamperBody {
    /** Receives four corners at a time, already in the scene. Texture positions run from 0 to 1. */
    interface Out {
        void vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v);
    }

    /** One pixel of the skin in blocks; players are drawn slightly smaller than 1/16. */
    static final float PX = 0.9375f / 16f;
    static final float LEG = 6 * PX;
    private static final float RAD = (float) (Math.PI / 180);

    /** Each hand after draw, right then left, from the camper's feet. */
    final Vector3f[] hands = {new Vector3f(), new Vector3f()};
    private final Vector3f a = new Vector3f(), b = new Vector3f();
    private Out out;

    /**
     * @param want where the hands should be, from the camper's feet, right then left
     * @param grip how much, from 0 (the arms stay as in the pose) to 1
     */
    void draw(Pose pose, Vector3f[] want, float[] grip, float groundY, boolean slim, Out out) {
        this.out = out;
        float[] p = pose.v;
        Matrix4f root = new Matrix4f().translate(p[Pose.X], groundY, p[Pose.Z]).rotateY(p[Pose.YAW] * RAD);
        Matrix4f hips = new Matrix4f(root).translate(0, p[Pose.HIP_Y], p[Pose.HIP_Z]);
        leg(hips, p, Pose.R_FOOT, -1, 0, 16, 0, 32);
        leg(hips, p, Pose.L_FOOT, 1, 16, 48, 0, 48);

        Matrix4f chest = new Matrix4f(hips).rotateY(p[Pose.TWIST] * RAD).rotateX(p[Pose.LEAN] * RAD).rotateZ(p[Pose.ROLL] * RAD).scale(PX);
        box(chest, -4, 0, -2, 8, 12, 4, 16, 16, 0);
        box(chest, -4, 0, -2, 8, 12, 4, 16, 32, 0.25f);

        Matrix4f head = new Matrix4f(chest).translate(0, 12, 0).rotateX(-p[Pose.LEAN] * RAD * 0.8f).rotateY(p[Pose.HEAD_YAW] * RAD)
                .rotateX(p[Pose.HEAD_DOWN] * RAD).rotateZ(p[Pose.HEAD_TILT] * RAD);
        box(head, -4, 0, -4, 8, 8, 8, 0, 0, 0);
        box(head, -4, 0, -4, 8, 8, 8, 32, 0, 0.5f);

        Matrix4f fromFeet = new Matrix4f(root).invert().mul(chest);
        arm(chest, fromFeet, want[0], grip[0], p, Pose.R_ARM, -1, slim, 40, 16, 40, 32);
        arm(chest, fromFeet, want[1], grip[1], p, Pose.L_ARM, 1, slim, 32, 48, 48, 48);
    }

    private void leg(Matrix4f hips, float[] p, int at, int side, int u, int v, int u2, int v2) {
        // two equal halves between the hip and the foot: the bend of the knee follows from the distance
        float forward = p[at] - p[Pose.HIP_Z], lift = 0, half = 0, line = 0;
        for (int i = 0; i < 4; i++) { // a leaning shin stands on the edge of its foot, so the ankle is a little higher
            float down = p[Pose.HIP_Y] - p[at + 1] - lift;
            float reach = Math.min((float) Math.sqrt(forward * forward + down * down), 2 * LEG * 0.9995f);
            half = (float) Math.acos(reach / (2 * LEG)); // the thigh's angle away from the straight line
            line = (float) Math.atan2(forward, down);
            lift = 2 * PX * Math.abs((float) Math.sin(line - half));
        }
        Matrix4f m = new Matrix4f(hips).translate(side * 2 * PX, 0, 0).rotateY(side * p[at + 2] * RAD).rotateX(-(line + half)).scale(PX);
        limb(m, -2, 4, 0, 6, 12, 2 * half, u, v, 0);
        limb(m, -2, 4, 0, 6, 12, 2 * half, u2, v2, 0.25f);
    }

    private void arm(Matrix4f chest, Matrix4f fromFeet, Vector3f want, float grip, float[] p, int at, int side, boolean slim, int u, int v, int u2, int v2) {
        int w = slim ? 3 : 4;
        float[] angles = {p[at], p[at + 1], p[at + 2], p[at + 3]};
        Vector3f hand = hands[side < 0 ? 0 : 1];
        if (grip > 0) {
            hand(fromFeet, angles, side, w, hand);
            reach(fromFeet, angles, side, w, new Vector3f(hand).lerp(want, grip));
        }
        hand(fromFeet, angles, side, w, hand);
        Matrix4f m = shoulder(chest, angles, side);
        float x = side > 0 ? -1 : 1 - w, bend = -angles[3] * RAD;
        limb(m, x, w, 2, 6, 12, bend, u, v, 0);
        limb(m, x, w, 2, 6, 12, bend, u2, v2, 0.25f);
    }

    private static Matrix4f shoulder(Matrix4f chest, float[] angles, int side) {
        return new Matrix4f(chest).translate(side * 5, 10, 0).rotateY(side * angles[1] * RAD).rotateX(-angles[0] * RAD).rotateZ(side * angles[2] * RAD);
    }

    private static void hand(Matrix4f chest, float[] angles, int side, int w, Vector3f out) {
        float x = (side > 0 ? -1 : 1 - w) + w / 2f;
        shoulder(chest, angles, side).translate(x, -4, 0).rotateX(-angles[3] * RAD).transformPosition(0, -5, 0, out);
    }

    /**
     * Bends the arm so that the hand gets to a spot, changing the pose's angles as little as it can. Always the same number of steps from the
     * same start, so a smoothly moving spot gives a smoothly moving arm. (Damped least squares; a 3 by 4 system each step.)
     */
    private static void reach(Matrix4f chest, float[] angles, int side, int w, Vector3f want) {
        Vector3f now = new Vector3f(), moved = new Vector3f();
        Vector3f[] by = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        for (int step = 0; step < 14; step++) {
            hand(chest, angles, side, w, now);
            Vector3f miss = new Vector3f(want).sub(now);
            if (miss.lengthSquared() < 1e-8f) return;
            org.joml.Matrix3f square = new org.joml.Matrix3f().scaling(2e-7f);
            for (int i = 0; i < 4; i++) {
                angles[i] += 0.5f;
                hand(chest, angles, side, w, moved);
                angles[i] -= 0.5f;
                Vector3f d = by[i].set(moved).sub(now).mul(2);
                square.m00 += d.x * d.x; square.m01 += d.x * d.y; square.m02 += d.x * d.z;
                square.m10 += d.y * d.x; square.m11 += d.y * d.y; square.m12 += d.y * d.z;
                square.m20 += d.z * d.x; square.m21 += d.z * d.y; square.m22 += d.z * d.z;
            }
            square.invert().transform(miss);
            for (int i = 0; i < 4; i++) angles[i] += Math.max(-25, Math.min(25, by[i].dot(miss)));
            angles[3] = Math.max(3, Math.min(135, angles[3]));
        }
    }

    /** A 4 deep arm or leg hanging down from y = top, bent at its middle. The cut runs through the middle of the bend, so no gap opens. */
    private void limb(Matrix4f m, float x, float w, float top, float half, float length, float bend, int u, int v, float grow) {
        float x0 = x - grow, x1 = x + w + grow, z0 = -2 - grow, z1 = 2 + grow, joint = top - half, slope = (float) Math.tan(bend / 2);
        Matrix4f lower = new Matrix4f(m).translate(0, joint, 0).rotateX(bend).translate(0, -joint, 0);
        float d = 4, h = length / 2;
        // the cut leans by half the bend: seen from the upper half it is at joint - z * slope, from the lower half at joint + z * slope
        tube(m, x0, x1, z0, z1, top + grow, top + grow, joint - z0 * slope, joint - z1 * slope, u, v + d, w, d, h);
        tube(lower, x0, x1, z0, z1, joint + z0 * slope, joint + z1 * slope, top - length - grow, top - length - grow, u, v + d + h, w, d, h);
        cap(m, x0, x1, z0, z1, top + grow, true, u + d, v, w, d);
        cap(lower, x0, x1, z0, z1, top - length - grow, false, u + d + w, v, w, d);
    }

    private void box(Matrix4f m, float x, float y, float z, float w, float h, float d, int u, int v, float grow) {
        float x0 = x - grow, x1 = x + w + grow, y0 = y - grow, y1 = y + h + grow, z0 = z - grow, z1 = z + d + grow;
        tube(m, x0, x1, z0, z1, y1, y1, y0, y0, u, v + d, w, d, h);
        cap(m, x0, x1, z0, z1, y1, true, u + d, v, w, d);
        cap(m, x0, x1, z0, z1, y0, false, u + d + w, v, w, d);
    }

    /** The four sides. The top and bottom edge can sit at different heights at the back (z0) and the front (z1). */
    private void tube(Matrix4f m, float x0, float x1, float z0, float z1, float topBack, float topFront, float lowBack, float lowFront,
                      float u, float v, float w, float d, float h) {
        // the character's right side is at -x, and the front faces +z
        quad(m, -1, 0, 0, x0, topBack, z0, x0, lowBack, z0, x0, lowFront, z1, x0, topFront, z1, u, v, u + d, v + h);
        quad(m, 0, 0, 1, x0, topFront, z1, x0, lowFront, z1, x1, lowFront, z1, x1, topFront, z1, u + d, v, u + d + w, v + h);
        quad(m, 1, 0, 0, x1, topFront, z1, x1, lowFront, z1, x1, lowBack, z0, x1, topBack, z0, u + d + w, v, u + 2 * d + w, v + h);
        quad(m, 0, 0, -1, x1, topBack, z0, x1, lowBack, z0, x0, lowBack, z0, x0, topBack, z0, u + 2 * d + w, v, u + 2 * d + 2 * w, v + h);
    }

    private void cap(Matrix4f m, float x0, float x1, float z0, float z1, float y, boolean up, float u, float v, float w, float d) {
        if (up) quad(m, 0, 1, 0, x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0, u, v, u + w, v + d);
        else quad(m, 0, -1, 0, x0, y, z1, x0, y, z0, x1, y, z0, x1, y, z1, u, v, u + w, v + d);
    }

    private void quad(Matrix4f m, float nx, float ny, float nz, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                      float dx, float dy, float dz, float u0, float v0, float u1, float v1) {
        m.transformDirection(nx, ny, nz, b).normalize();
        vertex(m, ax, ay, az, u0, v0);
        vertex(m, bx, by, bz, u0, v1);
        vertex(m, cx, cy, cz, u1, v1);
        vertex(m, dx, dy, dz, u1, v0);
    }

    private void vertex(Matrix4f m, float x, float y, float z, float u, float v) {
        m.transformPosition(x, y, z, a);
        out.vertex(a.x, a.y, a.z, b.x, b.y, b.z, u / 64f, v / 64f);
    }
}
