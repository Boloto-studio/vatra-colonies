package studio.boloto.vatracolonies.flight;

/**
 * How a ridden creature flies. Only numbers: no Minecraft in here, so tools/FlightSim.java can check it outside the game.
 * One step is one tick. Speeds in here are blocks per tick, angles are degrees the way Minecraft counts them (pitch: down is positive).
 *
 * The idea: height is speed. The creature follows the mouse with a delay that depends on its weight. Flying down makes it faster,
 * flying up costs what it gained, beating the wings adds a little all the time, folded wings slip through the air.
 */
public final class FlightModel {
    /**
     * One creature's numbers, in blocks and seconds.
     * @param cruise speed when it beats its wings, flying level
     * @param dive the most it reaches with folded wings, straight down
     * @param hover below this it can't glide and beats its wings on the spot
     * @param turn degrees per second at most
     * @param nimble how quickly it answers the mouse, 0.05 (a ship) to 1 (at once)
     * @param grip how quickly its path follows where it points, 0.05 (slides far) to 1 (rails)
     * @param pull how strongly it gains speed downwards and loses it upwards, blocks per second each second
     * @param beat strength of the hard wing beats as a share of the pull
     * @param wind seconds of hard wing beats until it is out of breath
     */
    public record Creature(double cruise, double dive, double hover, double turn, double nimble, double grip, double pull, double beat, double wind) {
        /** Between two creatures, for one that grows. */
        public Creature towards(Creature old, double part) {
            double a = 1 - part;
            return new Creature(a * cruise + part * old.cruise, a * dive + part * old.dive, a * hover + part * old.hover, a * turn + part * old.turn,
                    a * nimble + part * old.nimble, a * grip + part * old.grip, a * pull + part * old.pull, a * beat + part * old.beat, a * wind + part * old.wind);
        }

        public Creature faster(double times) {
            return new Creature(cruise * times, dive * times, hover, turn, nimble, grip, pull * times, beat, wind);
        }
    }

    /** What the rider does. side: 1 is right. */
    public record Rider(double yaw, double pitch, boolean forward, boolean brake, double side, boolean up, boolean down) {}

    private static final double GLIDE = 6, STEEP = 1.35, SPREAD = 0.35;

    public double yaw, pitch, yawRate, pitchRate, roll;
    public double x, y, z;      // velocity
    public double speed;        // along the way it points
    public double side;         // sliding sideways
    public double wind = 1;     // breath left, 0 to 1
    public boolean hovering;
    private boolean stopping; // the brake is still held from before it stood still: it stays there instead of flying backwards
    /** A burst: the speed it reaches for, in blocks a tick, and how hard the wings push right now, 0 to 1. Set from outside before every step. */
    public double burst, thrust;

    public void start(double yaw, double vx, double vy, double vz, Creature c) {
        this.yaw = yaw;
        pitch = yawRate = pitchRate = roll = side = 0;
        x = vx;
        y = vy + 0.25;
        z = vz;
        speed = Math.sqrt(vx * vx + vz * vz);
        hovering = speed < c.hover / 20;
        wind = 1;
    }

    public void step(Rider r, Creature c) {
        double cruise = c.cruise / 20, dive = c.dive / 20, slow = c.hover / 20, g = c.pull / 400;
        if (hovering) hovering = !r.forward;
        else hovering = !r.forward && !r.down && speed < (r.brake ? slow * 1.3 : slow);

        if (burst > 0) hovering = false;
        stopping = r.brake && (stopping || !hovering);

        double aim = clamp(r.pitch, -85, 85);
        boolean beating = r.up && !r.down;
        if (!hovering) {
            if (r.down) aim = clamp(aim + 40, 25, 85);              // folded wings: nose down
            else if (r.up && aim < 15) aim = Math.max(aim - 20, Math.min(aim, -60));
            if (!r.forward && !r.up && !r.down && aim > -3) aim = Math.max(aim, GLIDE); // a glide always sinks a little
        } else aim = 0;
        turn(r.yaw, aim, c, hovering ? 0 : speed / dive);
        double bank = Math.tanh(yawRate / (c.turn / 20) * 1.9) * 52 + r.side * 18; // a gentle turn already leans visibly
        roll += ((hovering ? bank * 0.3 : bank) - roll) * 0.18;

        if (hovering) {
            wind = Math.min(1, wind + 1 / (20 * c.wind * 1.5));
            double back = r.brake && !stopping ? -0.25 * cruise : 0, right = r.side * 0.3 * cruise;
            double sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw));
            double up = r.up ? 0.32 * cruise : r.down ? -0.35 * cruise : 0;
            double k = 0.06 + c.grip * 0.25;
            double dx = (-sin * back - cos * right - x) * k, dz = (cos * back - sin * right - z) * k, much = Math.sqrt(dx * dx + dz * dz), most = stopping ? 0.028 * cruise : 9;
            if (much > most) { // coming to a stop as evenly as it slowed down before
                dx *= most / much;
                dz *= most / much;
            }
            x += dx;
            z += dz;
            y += (up - y) * k;
            speed = Math.max(0, -sin * x + cos * z);
            side = 0;
            return;
        }

        double rise = -Math.sin(Math.toRadians(pitch));
        double drag = g / (STEEP * STEEP * cruise * cruise), folded = g / (dive * dive);
        double push = 0, slip;
        if (r.down) slip = folded;
        else {
            // Spread wings slip well up to gliding speed and hold back more and more above it. Beating them drags, and no longer helps above the cruise speed.
            double spread = drag * clamp(SPREAD + (speed / cruise - 0.9) * 0.6, SPREAD, 1), over = clamp((speed / cruise - 1) * 5, 0, 1);
            slip = r.brake ? drag : r.forward ? drag + (spread - drag) * over : spread;
            if (r.forward) push = drag * cruise * cruise * (1 + 0.8 * Math.max(0, 1 - speed / cruise)) * (1 - over);
        }
        if (beating) {
            push += c.beat * g * (0.35 + 0.65 * wind);
            wind = Math.max(0, wind - 1 / (20 * c.wind));
        } else wind = Math.min(1, wind + 1 / (20 * c.wind * 1.5));
        double weight = g * rise;
        if (burst > 0 && rise > 0) weight *= .3;
        else if (rise > 0 && push > 0) weight *= 0.35 + 0.65 * Math.min(1, speed / cruise); // beating wings carry it up a slope, slowly
        speed += push - weight - slip * speed * speed;
        if (burst > 0) speed += Math.max(0, burst - speed) * 0.13 * thrust;
        else if (r.brake) speed -= 0.25 * g + speed * 0.03; // wings beat against the air
        speed = Math.max(0, speed - Math.abs(yawRate) / 90 * speed * 0.05);

        side += (r.side * 0.22 * cruise - side) * 0.12;
        double sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw)), flat = Math.cos(Math.toRadians(pitch));
        x += (-sin * flat * speed - cos * side - x) * c.grip;
        y += (rise * speed - y) * c.grip;
        z += (cos * flat * speed - sin * side - z) * c.grip;
    }

    /** The nose follows the mouse like something heavy on a spring that never swings past much. Fast flight makes wider turns. */
    private void turn(double toYaw, double toPitch, Creature c, double fast) {
        double most = c.turn / 20 * clamp(1.2 - 0.6 * fast, 0.5, 1.2), pull = c.nimble / 3.2;
        yawRate += (clamp(wrap(toYaw - yaw) * pull, -most, most) - yawRate) * c.nimble;
        pitchRate += (clamp((toPitch - pitch) * pull, -most, most) - pitchRate) * c.nimble;
        yaw = wrap(yaw + yawRate);
        pitch = clamp(pitch + pitchRate, -85, 85);
    }

    /** What the world let it do in the end. Hitting a wall takes its speed. */
    public void moved(double dx, double dy, double dz, boolean hit) {
        if (!hit) return;
        x = dx;
        y = dy;
        z = dz;
        double flat = Math.cos(Math.toRadians(pitch));
        double along = -Math.sin(Math.toRadians(yaw)) * flat * dx - Math.sin(Math.toRadians(pitch)) * dy + Math.cos(Math.toRadians(yaw)) * flat * dz;
        speed = clamp(along, 0, speed);
    }

    public double flatSpeed() {
        return Math.sqrt(x * x + z * z);
    }

    static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    static double wrap(double a) {
        a %= 360;
        return a >= 180 ? a - 360 : a < -180 ? a + 360 : a;
    }
}
