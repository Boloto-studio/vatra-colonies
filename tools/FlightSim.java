import studio.boloto.vatracolonies.flight.FlightModel;
import studio.boloto.vatracolonies.flight.FlightModel.*;

/** Flies every creature through the same manoeuvres. javac -d /tmp/x src/main/java/studio/boloto/vatracolonies/flight/FlightModel.java tools/FlightSim.java && java -cp /tmp/x FlightSim */
public class FlightSim {
    static Creature c; static FlightModel m; static double h, px, pz, min, max;
    static void fresh(double speed) { m = new FlightModel(); m.start(0, 0, -.25, speed / 20, c); h = px = pz = 0; }
    static void fly(double secs, Rider r) { min = 1e9; max = 0; for (int i = 0; i < secs * 20; i++) { m.step(r, c); h += m.y; px += m.x; pz += m.z; double s = v(); min = Math.min(min, s); max = Math.max(max, s); if (Double.isNaN(s) || s > 9.5 * 20) throw new RuntimeException("bad " + s); } }
    static double v() { return 20 * Math.sqrt(m.x * m.x + m.y * m.y + m.z * m.z); }
    static Rider look(double yaw, double pitch, String k) { return new Rider(yaw, pitch, k.contains("w"), k.contains("s"), k.contains("d") ? 1 : k.contains("a") ? -1 : 0, k.contains("u"), k.contains("c")); }
    static void test(String n, Creature k) {
        c = k; System.out.println("== " + n);
        fresh(0); int t = 0; while (v() < c.cruise() * .9 && t++ < 400) { m.step(look(0, 0, "w"), c); } System.out.printf("hover to 90%% of cruise   %.1f s%n", t / 20.0);
        fly(20, look(0, 0, "w")); System.out.printf("level, W                 %.1f b/s, height %+.2f%n", v(), h);
        h = 0; fly(10, look(0, 0, "wu")); System.out.printf("W+Space 10 s             %.1f b/s, height %+.0f%n", v(), h);
        fresh(c.cruise()); double z0 = pz; fly(60, look(0, 0, "")); System.out.printf("glide 60 s               %.1f b/s, sinks %.1f b/s, %.1f forward per 1 down, hovering %b%n", v(), -h / 60, (pz - z0) / -h, m.hovering);
        fresh(c.cruise()); fly(4, look(0, 60, "")); System.out.printf("open dive 60 deg, 4 s    %.1f b/s, height %+.0f%n", v(), h);
        fresh(c.cruise()); fly(4, look(0, 60, "c")); double hd = h, vd = v(); System.out.printf("folded dive 4 s          %.1f b/s, height %+.0f%n", vd, h);
        double low = h; for (int i = 0; i < 400 && !(m.y > 0); i++) { m.step(look(0, -30, "w"), c); h += m.y; } System.out.printf("  pull out               loses another %.0f blocks, %.1f b/s%n", low - h, v());
        double b = h; int i = 0; for (; i < 600 && m.speed * 20 > c.hover() * 1.05; i++) { m.step(look(0, -45, ""), c); h += m.y; } System.out.printf("  climb without beating  gets back %.0f of %.0f blocks in %.1f s%n", h - b, -b, i / 20.0);
        fresh(c.cruise()); fly(12, look(0, -45, "w")); System.out.printf("climb 45 deg, W          %.1f b/s along the slope, %+.1f b/s up%n", v(), 20 * m.y);
        fly(10, look(0, -45, "wu")); System.out.printf("climb 45 deg, W+Space    %.1f b/s, %+.1f b/s up, breath %.2f%n", v(), 20 * m.y, m.wind);
        fresh(c.cruise()); double over = 0; int done = -1; for (i = 0; i < 400; i++) { m.step(look(90, 0, "w"), c); px += m.x; pz += m.z; over = Math.max(over, m.yaw - 90); if (done < 0 && Math.abs(m.yaw - 90) < 5) { done = i; } if (i == 0) max = 0; max = Math.max(max, m.roll); } System.out.printf("quarter turn             %.1f s, %.0f blocks wide, bank %.0f deg, swings past %.1f deg%n", done / 20.0, pz, max, over);
        fresh(c.cruise()); for (i = 0; i < 400 && !m.hovering; i++) { m.step(look(0, 0, "s"), c); pz += m.z; } for (int q = 0; q < 60; q++) { m.step(look(0, 0, ""), c); pz += m.z; } System.out.printf("brake to a hover         %.1f s, %.0f blocks, then moves %.2f b/s%n", i / 20.0, pz, v());
        h = 0; fly(5, look(0, 0, "")); System.out.printf("hover 5 s                height %+.2f%n", h); fly(5, look(0, 0, "u")); System.out.printf("hover up / down          %+.1f", 20 * m.y); fly(5, look(0, 0, "c")); System.out.printf(" / %+.1f b/s%n", 20 * m.y);
        fresh(c.cruise()); m.moved(0, 0, 0, true); System.out.printf("wall                     %.1f b/s after%n", 20 * m.speed);
        fresh(c.cruise()); java.util.Random r = new java.util.Random(4); for (i = 0; i < 4000; i++) { String keys = (r.nextBoolean() ? "w" : "") + (r.nextInt(4) == 0 ? "s" : "") + (r.nextInt(3) == 0 ? "c" : "") + (r.nextInt(3) == 0 ? "u" : "") + (r.nextInt(3) == 0 ? "a" : ""); m.burst = 0; fly(.5, look(r.nextInt(360) - 180, r.nextInt(180) - 90, keys)); if (max > c.dive() * 1.12) throw new RuntimeException("too fast " + max); } System.out.println("33 minutes of random keys never above the dive speed");
    }
    public static void main(String[] a) {
        test("old dragon", new Creature(38, 72, 9, 75, .25, .16, 16, .75, 6)); test("young dragon", new Creature(28, 56, 7, 105, .32, .20, 16, .8, 6));
        test("hippogryph", new Creature(23, 46, 5, 150, .45, .28, 16, .9, 5)); test("amphithere", new Creature(25, 54, 6, 125, .36, .24, 15, .7, 7));
    }
}
