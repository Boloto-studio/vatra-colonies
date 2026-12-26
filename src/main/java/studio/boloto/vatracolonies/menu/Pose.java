package studio.boloto.vatracolonies.menu;

/** Where every part of the camper is at one moment. Angles in degrees, lengths in blocks. */
final class Pose {
    static final int X = 0, Z = 1, YAW = 2, // the spot on the ground and the way the body faces (0 is south)
            HIP_Y = 3, HIP_Z = 4, // hips above and in front of that spot
            LEAN = 5, TWIST = 6, ROLL = 7, // the upper body: forward, turned, to the side
            HEAD_DOWN = 8, HEAD_YAW = 9, HEAD_TILT = 10,
            // each arm: raised forward, turned (outwards), held away from the body, elbow
            R_ARM = 11, L_ARM = 15,
            // each foot from the spot on the ground: forward, up, outwards
            R_FOOT = 19, L_FOOT = 22,
            STICK_ANGLE = 25, BLADE_ANGLE = 26, BLADE_TURN = 27, SIZE = 28;

    final float[] v = new float[SIZE];

    Pose set(int at, float... values) {
        System.arraycopy(values, 0, v, at, values.length);
        return this;
    }

    Pose add(int at, float value) {
        v[at] += value;
        return this;
    }

    Pose copy() {
        Pose p = new Pose();
        System.arraycopy(v, 0, p.v, 0, SIZE);
        return p;
    }

    /** Moves this pose towards another; 1 is all the way. Turns go the short way round. */
    Pose towards(Pose other, float share) {
        for (int i = 0; i < SIZE; i++) {
            float d = other.v[i] - v[i];
            if (i == YAW) d = wrap(d);
            v[i] += d * share;
        }
        return this;
    }

    static float wrap(float degrees) {
        float d = degrees % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** 0 before start, 1 after end, smooth between. */
    static float ramp(float t, float start, float end) {
        return smooth((t - start) / (end - start));
    }
}
