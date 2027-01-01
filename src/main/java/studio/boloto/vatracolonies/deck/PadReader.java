package studio.boloto.vatracolonies.deck;

import com.mojang.logging.LogUtils;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Reads the Deck's controls straight from the system, 250 times a second. Every program may listen to them at the same time, so this works next to Steam,
 * whatever button layout the player has there, and it has what a normal gamepad doesn't: the back buttons, the trackpads, whether a thumb rests on a
 * stick, and how the Deck is being tilted.
 */
final class PadReader {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int SIZE = 64, KIND_DECK = 9, KIND_TEST_TOUCH = 0xF0;
    private static final float STICK = 32767, DEGREES = 2000 / 32768F;
    /** The setting that switches the motion sensor, and its value for raw turning and gravity. The same as in the Linux driver. */
    private static final int MOTION = 48, MOTION_ON = 0x18;

    /** One moment. Sticks and pads go from -1 to 1, up and right are positive. */
    record State(long buttons, long bits, float lx, float ly, float rx, float ry, float l2, float r2, float lpx, float lpy, float rpx, float rpy, long at) {
        static final State NONE = new State(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

        boolean sensor(int bit) {
            return (bits >> bit & 1) != 0;
        }
    }

    static volatile State now = State.NONE;
    /** When something was last pressed, let go or pushed, in nanoseconds. */
    static volatile long changed;
    /** When a finger was last on the screen. */
    static volatile long finger;
    /** Which turning to add up: nothing, always, or only while a thumb rests on the right stick. */
    static volatile int motion;
    static final int MOTION_OFF = 0, MOTION_ALWAYS = 1, MOTION_TOUCHED = 2;

    private static final AtomicLong pressed = new AtomicLong();
    private static double turned, tilted;
    private static boolean motionSet;

    private PadReader() {}

    static void start() {
        if (DeckHere.TEST != null) {
            thread("Vatra Deck controls (test)", () -> Path.of(DeckHere.TEST), PadReader::report);
            return;
        }
        thread("Vatra Deck controls", () -> device(text -> text.contains(":000028DE:00001205") && text.contains("/input2")), PadReader::report);
        thread("Vatra Deck touch", () -> device(text -> text.contains("DRIVER=hid-multitouch")), (bytes, size, from) -> finger = System.nanoTime());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (motionSet && source != null) setMotion(source, 0);
        }));
    }

    static boolean there() {
        return System.nanoTime() - now.at < 500_000_000L && now.at != 0;
    }

    /** What was pressed since the last call, also if it was let go again in the meantime. */
    static long takePressed() {
        return pressed.getAndSet(0);
    }

    /** How far the Deck turned and tilted since the last call, in degrees: {right, down}. */
    static synchronized double[] takeTurn() {
        double[] all = {turned, tilted};
        turned = tilted = 0;
        return all;
    }

    // ---- listening

    private interface Finder {
        @Nullable
        Path find() throws IOException;
    }

    private interface Reports {
        void take(ByteBuffer bytes, int size, Path from);
    }

    private static void thread(String name, Finder finder, Reports reports) {
        Thread thread = new Thread(() -> listen(name, finder, reports), name);
        thread.setDaemon(true);
        thread.start();
    }

    private static void listen(String name, Finder finder, Reports reports) {
        byte[] bytes = new byte[256];
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        boolean told = false;
        while (true) {
            try {
                Path path = finder.find();
                if (path != null) try (FileInputStream in = new FileInputStream(path.toFile())) {
                    LOG.info("{}: reading {}", name, path);
                    for (int size; (size = in.read(bytes, 0, DeckHere.TEST == null ? bytes.length : SIZE)) > 0; ) reports.take(buffer, size, path);
                }
                else if (!told) LOG.info("{}: nothing to read", name);
            } catch (IOException | RuntimeException e) { // gone while the Deck sleeps, for instance
                if (!told) LOG.info("{}: {}", name, e.toString());
            }
            told = true;
            now = State.NONE;
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    @Nullable
    private static Path device(Predicate<String> wanted) throws IOException {
        try (DirectoryStream<Path> all = Files.newDirectoryStream(Path.of("/sys/class/hidraw"))) {
            for (Path each : all) {
                Path dev = Path.of("/dev").resolve(each.getFileName());
                if (wanted.test(Files.readString(each.resolve("device/uevent"))) && Files.isReadable(dev)) return dev;
            }
        }
        return null;
    }

    // ---- what a report says

    private static long before;
    private static boolean wasPushed;
    private static double upX, upY = 1, upZ;
    private static double restX, restY, restZ;
    private static int still;
    private static long quietSince, asked;
    @Nullable
    private static volatile Path source;

    private static void report(ByteBuffer in, int size, Path from) {
        if (size < SIZE || in.get(0) != 1 || in.get(1) != 0) return;
        int kind = in.get(2) & 255;
        long time = System.nanoTime();
        if (kind == KIND_TEST_TOUCH) finger = time;
        if (kind != KIND_DECK) return;
        source = from;
        long bits = in.getLong(8), buttons = 0;
        float l2 = (in.getShort(44) & 0xFFFF) / STICK, r2 = (in.getShort(46) & 0xFFFF) / STICK;
        for (PadButton each : PadButton.REAL) if (each.bit >= 0 && (bits >> each.bit & 1) != 0) buttons |= each.mask();
        // a little further in than out, so that a resting finger doesn't flutter
        if (l2 > ((before & PadButton.L2.mask()) != 0 ? .2F : .3F)) buttons |= PadButton.L2.mask();
        if (r2 > ((before & PadButton.R2.mask()) != 0 ? .2F : .3F)) buttons |= PadButton.R2.mask();
        State state = new State(buttons, bits, axis(in, 48), axis(in, 50), axis(in, 52), axis(in, 54), l2, r2, axis(in, 16), axis(in, 18), axis(in, 20), axis(in, 22), time);
        boolean pushed = Math.hypot(state.lx, state.ly) > .3 || Math.hypot(state.rx, state.ry) > .3 || state.sensor(PadButton.RPAD_TOUCH) || state.sensor(PadButton.LPAD_TOUCH);
        if (buttons != before || pushed || wasPushed) changed = time;
        wasPushed = pushed;
        pressed.accumulateAndGet(buttons & ~before, (a, b) -> a | b);
        before = buttons;
        now = state;
        if (motion != MOTION_OFF) turn(in, state, from, time);
    }

    private static float axis(ByteBuffer in, int at) {
        return Math.max(-1, in.getShort(at) / STICK);
    }

    /**
     * Turning is measured around the real up and down, not the Deck's own, so it feels the same however the player holds it. What the sensor shows while
     * the Deck lies still is taken off.
     */
    private static void turn(ByteBuffer in, State state, Path from, long time) {
        double ax = in.getShort(24), ay = in.getShort(26), az = in.getShort(28), gx = in.getShort(30), gy = in.getShort(32), gz = in.getShort(34), pull = Math.sqrt(ax * ax + ay * ay + az * az);
        if (pull == 0) { // the sensor is off, Steam only wants it for layouts that use it
            if (quietSince == 0) quietSince = time;
            if (time - quietSince > 200_000_000L && time - asked > 2_000_000_000L && DeckHere.TEST == null) {
                asked = time;
                motionSet |= setMotion(from, MOTION_ON);
            }
            return;
        }
        quietSince = 0;
        upX += (ax / pull - upX) * .02;
        upY += (ay / pull - upY) * .02;
        upZ += (az / pull - upZ) * .02;
        if (Math.abs(gx - restX) < 12 && Math.abs(gy - restY) < 12 && Math.abs(gz - restZ) < 12 || still < 50 && Math.abs(gx) < 60 && Math.abs(gy) < 60 && Math.abs(gz) < 60) {
            if (++still > 50) {
                restX += (gx - restX) * .01;
                restY += (gy - restY) * .01;
                restZ += (gz - restZ) * .01;
            }
        } else still = 0;
        if (motion == MOTION_TOUCHED && !state.sensor(PadButton.RSTICK_TOUCH)) return;
        gx -= restX;
        gy -= restY;
        gz -= restZ;
        double side = Math.hypot(upY, upZ), yaw = side < .1 ? 0 : (gy * upY + gz * upZ) / side, seconds = .004;
        synchronized (PadReader.class) {
            turned -= calm(yaw * DEGREES) * seconds;
            tilted -= calm(gx * DEGREES) * seconds;
        }
    }

    /** Takes away the smallest movements, which are only the hands' own shaking. */
    private static double calm(double speed) {
        double size = Math.abs(speed);
        return size < .25 ? 0 : size < 1 ? speed * (size - .25) / .75 : speed;
    }

    /** Asks the Deck for the motion sensor. It forgets this when Steam changes the layout, so it is asked again when needed. */
    private static boolean setMotion(Path path, int value) {
        try {
            Function open = Function.getFunction("c", "open"), control = Function.getFunction("c", "ioctl"), close = Function.getFunction("c", "close");
            int file = open.invokeInt(new Object[]{path.toString(), 2});
            if (file < 0) return false;
            try (Memory memory = new Memory(65)) {
                memory.clear();
                memory.setByte(1, (byte) 0x87);
                memory.setByte(2, (byte) 3);
                memory.setByte(3, (byte) MOTION);
                memory.setShort(4, (short) value);
                int done = control.invokeInt(new Object[]{file, 0xC0000000L | 65L << 16 | 0x4806L, memory});
                LOG.info("Steam Deck motion sensor {}: {}", value == 0 ? "off" : "on", done >= 0 ? "done" : "refused");
                return done >= 0;
            } finally {
                close.invokeInt(new Object[]{file});
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not switch the Steam Deck's motion sensor", e);
            return false;
        }
    }
}
