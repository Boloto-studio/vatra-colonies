package studio.boloto.vatracolonies.flight;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

/**
 * How a flying creature's body moves, worked out from how it really flies: it beats its wings to climb, to gather speed and on the spot, sails when it is
 * fast enough, folds them in a dive, spreads them to brake. One step a tick, on every player's own game, so it needs no messages from the server.
 */
public final class Motion {
    /** 0 on the ground, 1 in the air. */
    public final Soft air = new Soft();
    /** How hard it beats its wings, 0 is a glide. */
    public final Soft effort = new Soft();
    /** Wings folded back. */
    public final Soft tuck = new Soft();
    /** Wings and legs forward, against the air. */
    public final Soft flare = new Soft();
    /** Stopping hard: reared up, beating the wings against the way it flies. */
    public final Soft brace = new Soft();
    private final Soft holding = new Soft(); // in between, so that it begins and ends gently
    /** A burst: one huge beat. */
    public final Soft surge = new Soft();
    /** What the wings carry, more than 0 in tight turns and when it pulls up. They bend upwards. */
    public final Soft load = new Soft();
    /** How far the tail is behind the turn, in degrees. */
    public final Soft tailYaw = new Soft(), tailPitch = new Soft();
    /** Speed as a share of the cruising speed. */
    public final Soft pace = new Soft();
    /** Wing beats so far. Whole numbers: wings at the top. */
    public double beats, beatsO;
    /** The drawing of its feet, for the wing tips. */
    public final Matrix4f origin = new Matrix4f();
    public Trails.Tip left, right;
    /** From its feet to a wing tip, in blocks, at the widest of the last moments. */
    public float reach;
    /** How far its tail goes back, as a share of that. */
    public float tail = .6F;

    void reached(float now) {
        reach = now > reach ? reach + (now - reach) * .2F : reach + (now - reach) * .01F;
    }

    private double vx, vy, vz, speed, waves, wavesO;
    private float lastYaw, lastPitch, size = 1;
    private int sail; // ticks: above 0 it sails, below it beats
    private boolean known;
    private int burst, since; // ticks left of a burst, and since it began

    /** Ticks it gathers itself with the wings up, the one hard stroke down, and the wings coming back up into a glide. */
    private static final int GATHER = 6, STRIKE = 5, RECOVER = 14;

    /** Everyone's game gets told when one begins. */
    public void burst(int ticks) {
        burst = ticks;
        since = 0;
    }

    public boolean bursting() {
        return burst > 0;
    }

    /** How hard the wings push in this moment of a burst: all at once in the one stroke, then just enough to keep the speed. */
    double thrust() {
        if (since < GATHER) return 0;
        return since < GATHER + STRIKE + 1 ? 2.3 : .3;
    }

    public static final class Soft {
        public float now, old;

        void to(float target, float quick) {
            old = now;
            now += (target - now) * quick;
            if (Math.abs(now) < 1e-4F) now = 0;
        }

        public float at(float part) {
            return Mth.lerp(part, old, now);
        }
    }

    void tick(LivingEntity mount, boolean flying, FlightModel.Creature creature, boolean braking, boolean mine) {
        wavesO = waves;
        waves += .08 + .06 * Mth.clamp(pace.now, 0, 2); // 2 to 4 a second
        air.to(flying ? 1 : 0, flying ? .14F : .2F);
        beatsO = beats;
        double dx = mount.getX() - mount.xo, dy = mount.getY() - mount.yo, dz = mount.getZ() - mount.zo;
        float yaw = mount.getYRot(), pitch = mount.getXRot();
        if (!known || dx * dx + dy * dy + dz * dz > 64) { // it only just appeared, or a teleport
            known = true;
            dx = vx;
            dy = vy;
            dz = vz;
            lastYaw = yaw;
            lastPitch = pitch;
        }
        float turned = Mth.wrapDegrees(yaw - lastYaw), tipped = Mth.wrapDegrees(pitch - lastPitch);
        lastYaw = yaw;
        lastPitch = pitch;
        double lastVy = vy, lastSpeed = speed;
        vx += (dx - vx) * .4;
        vy += (dy - vy) * .4;
        vz += (dz - vz) * .4;
        speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        size = Mth.clamp(mount.getBbWidth(), .8F, 5);

        double cruise = creature.cruise() / 20;
        float fast = (float) (speed / cruise), climb = (float) (vy / cruise), gain = (float) ((speed - lastSpeed) / cruise) * 20;
        float slow = Mth.clamp(1.25F - (float) (speed / (creature.hover() / 20)) * .5F, 0, 1);
        pace.to(fast, .3F);
        float down = (float) Mth.clamp(-vy / Math.max(speed, .05), 0, 1); // 1 is straight down
        tuck.to(!flying || burst > 0 ? 0 : Mth.clamp((down - .28F) / .35F, 0, 1) * Mth.clamp((fast - .3F) / .3F, 0, 1), .16F);
        boolean wasBursting = burst > 0;
        if (!flying) burst = 0;
        if (burst > 0) {
            burst--;
            since++;
        }
        boolean striking = burst > 0 && since <= GATHER + STRIKE + 2;
        surge.to(striking ? 1 : 0, striking ? .4F : .11F);
        // On other players' screens only the speed says that it is being held back. Coming out of a dive or a burst isn't.
        float ahead = (float) Math.max(0, (-Math.sin(Math.toRadians(yaw)) * vx + Math.cos(Math.toRadians(yaw)) * vz) / cruise); // flying backwards isn't braking
        float held = mine ? braking ? Mth.clamp(ahead * 2.2F - .25F, 0, 1) : 0 : Mth.clamp((-gain - .5F) * 2, 0, 1) * Mth.clamp((1.25F - fast) * 4, 0, 1) * Mth.clamp(fast * 2.2F - .25F, 0, 1);
        holding.to(flying ? held * (1 - surge.now) : 0, held > holding.now ? .4F : .14F);
        brace.to(holding.now, .36F);
        flare.to(!flying ? 0 : Mth.clamp(Math.max((-gain * 1.1F - .15F) * Mth.clamp((1.3F - fast) * 3, 0, 1), slow * .35F), 0, 1) * (1 - tuck.now) * (1 - surge.now), .16F);
        load.to(flying ? Mth.clamp((float) ((vy - lastVy) / cruise) * 14 + Math.abs(turned) * fast * .14F, -.6F, 1.4F) : 0, .2F);

        // Level flight is a few beats, then a long glide
        if (sail == 0) sail = effort.now > .15F ? 35 + mount.getRandom().nextInt(50) : -(int) (period() * (2 + mount.getRandom().nextInt(2)));
        sail -= Integer.signum(sail);
        float level = sail < 0 && climb > -.12F ? .55F : 0;
        float wanted = Math.max(Math.max(slow, Mth.clamp((climb - .06F) * 2.6F, 0, 1)), Math.max(Mth.clamp(gain * .9F, 0, 1), level));
        wanted = Math.max(wanted, Math.max(brace.now * 1.1F, surge.now));
        effort.to(flying ? wanted * (1 - tuck.now) : 0, wanted > effort.now ? .16F + .3F * surge.now : .09F);
        if (burst > 0 && since <= GATHER + STRIKE + RECOVER) { // wings up first, then down with all it has, then slowly back
            beats = since <= GATHER ? beats + (Math.ceil(beats - 1e-6) - beats) * (since / (double) GATHER) : beats + (since <= GATHER + STRIKE ? .42 / STRIKE : .58 / RECOVER);
            if (since == GATHER + 1) Trails.blast(mount, size);
            if (since == GATHER + 2) FlightView.kick(mount, 1, 0);
        } else if (effort.now > .02F) beats += (.8F + .35F * effort.now) / period() * (1 + 1.9F * brace.now);
        else beats = Math.rint(beats * 4) / 4;
        if (flying && !wasBursting && Math.floor(beats + .12) != Math.floor(beatsO + .12) && effort.now > .2F) Trails.beat(mount, effort.now, size);

        tailYaw.to(Mth.clamp(tailYaw.now * 1.02F - turned * 1.6F, -70, 70), .8F);
        tailYaw.now *= .86F;
        tailPitch.to(Mth.clamp(tailPitch.now * 1.02F - tipped * 1.6F, -50, 50), .8F);
        tailPitch.now *= .86F;
    }

    /** Ticks for one wing beat: big wings are slow. */
    private float period() {
        return 11 + size * 4.2F;
    }

    /** -1 to 1 in one beat: down quickly, up slowly. late: how far behind the shoulder this part of the wing is, in beats. */
    public static float stroke(double beats, double late) {
        double p = beats - late;
        p -= Math.floor(p);
        return (float) (p < .42 ? Math.cos(Math.PI * p / .42) : -Math.cos(Math.PI * (p - .42) / .58));
    }

    /** Above 0 on the way down, below on the way up. */
    public static float pushing(double beats, double late) {
        double p = beats - late;
        p -= Math.floor(p);
        return (float) (p < .42 ? Math.sin(Math.PI * p / .42) : -Math.sin(Math.PI * (p - .42) / .58));
    }

    double wavesAt(float part) {
        return Mth.lerp(part, wavesO, waves);
    }

    public double beatsAt(float part) {
        return Mth.lerp(part, beatsO, beats);
    }

    /** The body rises as the wings go down, in blocks. */
    float heave(float part) {
        float strength = effort.at(part) * air.at(part);
        return strength < .01F ? 0 : -stroke(beatsAt(part), .1) * strength * size * (.09F + .1F * surge.at(part)) * (1 - .8F * brace.at(part));
    }

    /** The body tips with every beat, nose up as the wings push down, in degrees. The rider goes along. */
    float rock(float part) {
        return stroke(beatsAt(part), .16) * effort.at(part) * air.at(part) * (3.2F + 5 * surge.at(part)) * (1 - .8F * brace.at(part));
    }

    /** How visible the air is that comes off the wing tips. */
    float vapour() {
        if (air.now < .5F) return 0;
        if (surge.now > .3F) return 1;
        float fast = Mth.clamp((pace.now - .4F) / .45F, 0, 1);
        return Mth.clamp(fast * (.5F + .5F * tuck.now) + Mth.clamp(load.now - .25F, 0, 1) * Mth.clamp(pace.now, 0, 1) * .9F, 0, 1);
    }

    /** Extra lift of the wings while they carry more, in degrees. */
    public float bend(float part) {
        return load.at(part) * 13;
    }
}
