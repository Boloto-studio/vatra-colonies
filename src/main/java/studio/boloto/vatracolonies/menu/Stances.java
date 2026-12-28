package studio.boloto.vatracolonies.menu;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What the character in the pause menu does; the title the player shows decides which. Numbers from the approved preview (body.js). */
public enum Stances {
    /** Cleaning the sabre. */
    KOZAK(-24, true) {
        @Override
        Look at(float n) {
            Look p = sit(n);
            float k = .5f - .5f * cos(n * 1.9f);
            Matrix4f blade = thing(v(-.27f, .62f, .15f), v(1, .18f + .03f * sin(n * 1.5f), .06f), v(0, .35f, -1));
            p.pose.set(Pose.LEAN, 17, 3 + 3 * k).set(Pose.HEAD_DOWN, 20, 4 + 6 * k, 0).set(Pose.R_ARM, 20, -8, 12, 74).set(Pose.L_ARM, 24, -14, 14, 66);
            Vector3f cloth = along(blade, .30f + .28f * k);
            return p.hands(along(blade, 0), cloth.add(0, .075f, -.02f)).hold(blade, Thing.SABRE, .80f, .17f, 45);
        }
    },
    /** Standing on watch, both hands on the weapon. */
    WATCH(-20, false) {
        @Override
        Look at(float n) {
            Look p = stand(n);
            p.pose.set(Pose.LEAN, 3 + .5f * sin(n * 1.7f)).set(Pose.R_FOOT, .02f, 0, 14).set(Pose.L_FOOT, -.02f, 0, 14).set(Pose.R_ARM, 40, -20, 4, 40).set(Pose.L_ARM, 40, -20, 4, 40);
            return p.hands(v(-.03f, .84f, .30f), v(.03f, .90f, .31f)).hold(thing(v(0, .80f, .30f), v(0, -1, .03f), v(0, 0, 1)), Thing.SABRE, .80f, .17f, 45);
        }
    },
    /** Reading a book of spells. */
    MOLFAR(22, true) {
        @Override
        Look at(float n) {
            Look p = sit(n);
            float y = .62f + .006f * sin(n * 1.7f), turn = n % 5 / 1.1f, lift = turn < 1 ? sin((float) Math.PI * turn) : 0;
            p.pose.set(Pose.LEAN, 16).set(Pose.HEAD_DOWN, 20, 5 * sin(n * .7f), 0).set(Pose.R_ARM, 30, -10, 8, 70).set(Pose.L_ARM, 30, -10, 8, 70);
            p.book = new Matrix4f().translate(0, y, .30f).rotateX(26 * RAD).scale(1.25f);
            return p.hands(v(-.25f, y - .02f, .29f), v(.25f - .18f * lift, y + .14f * lift, .29f));
        }
    },
    /** Resting with the bow. */
    PLASTUN(20, true) {
        @Override
        Look at(float n) {
            Look p = sit(n);
            p.pose.set(Pose.LEAN, 10).set(Pose.HEAD_DOWN, 0, -8 + 10 * sin(n * .4f), 0).set(Pose.R_FOOT, -.02f, 0, 20).set(Pose.L_FOOT, .16f, 0, 10).set(Pose.R_ARM, 40, 16, 14, 40);
            return p.hands(v(-.38f, .72f, .20f), v(.20f, .50f, .10f)).hold(thing(v(-.38f, .72f, .22f), v(-.10f, 1, .04f), v(.35f, 0, 1)), Thing.BOW, 1.15f, .5f, 45);
        }
    },
    /** Leaning on the axe. */
    HUTSUL(-22, false) {
        @Override
        Look at(float n) {
            Look p = stand(n);
            p.pose.set(Pose.TWIST, -3, 2.5f).set(Pose.R_FOOT, .02f, 0, 8).set(Pose.L_FOOT, .09f, 0, 18).set(Pose.R_ARM, 40, 10, 10, 50).set(Pose.L_ARM, 6, -24, 10, 46);
            return p.hands(v(-.42f, .72f, .20f), null).hold(thing(v(-.42f, .72f, .22f), v(.03f, 1, -.03f), v(-.35f, 0, 1)), Thing.AXE, 1.28f, .44f, 45);
        }
    },
    /** Fixing a gear. */
    MAISTER(18, true) {
        @Override
        Look at(float n) {
            Look p = sit(n);
            float w = sin(n * 2.2f);
            Matrix4f gear = thing(v(.12f, .64f, .27f), v(0, 1, -.35f), v(-.05f, .35f, 1)).rotateZ(n * 18 % 360 * RAD);
            Matrix4f wrench = thing(v(-.24f, .60f + .02f * w, .27f), v(1, .12f + .2f * w, .16f), v(-.1f, .3f, 1));
            p.pose.set(Pose.LEAN, 14).set(Pose.HEAD_DOWN, 16, 6, 0).set(Pose.R_ARM, 26, 2, 12, 72).set(Pose.L_ARM, 26, -14, 10, 70);
            return p.hands(along(wrench, 0), v(.23f, .56f, .20f)).hold(gear, Thing.GEAR, .46f, .5f, 0).hold(wrench, Thing.WRENCH, .40f, .2f, 45);
        }
    },
    /** Nothing in the hands. */
    CALM(-18, true) {
        @Override
        Look at(float n) {
            Look p = sit(n);
            p.pose.set(Pose.LEAN, 13);
            return p;
        }
    };

    enum Thing { SABRE, BOW, AXE, GEAR, WRENCH }

    /** @param turn how far the picture is turned; 45 makes a diagonal tool stand upright */
    record Held(Matrix4f at, Thing thing, float size, float grip, float turn) {}

    /** The character and everything it holds at one moment, from its own feet. */
    static final class Look {
        final Pose pose = new Pose();
        final Vector3f[] want = {new Vector3f(), new Vector3f()};
        final float[] grip = {0, 0};
        final Held[] held = new Held[2];
        @Nullable
        Matrix4f book;

        Look hands(@Nullable Vector3f right, @Nullable Vector3f left) {
            hand(0, right);
            hand(1, left);
            return this;
        }

        private void hand(int side, @Nullable Vector3f at) {
            grip[side] = at == null ? 0 : 1;
            if (at != null) want[side].set(at);
        }

        Look hold(Matrix4f at, Thing thing, float size, float grip, float turn) {
            held[held[0] == null ? 0 : 1] = new Held(at, thing, size, grip, turn);
            return this;
        }
    }

    private static final float RAD = (float) (Math.PI / 180);

    /** How far the whole picture is turned, and whether there is a stump to sit on. */
    final float yaw;
    final boolean seat;

    Stances(float yaw, boolean seat) {
        this.yaw = yaw;
        this.seat = seat;
    }

    /** @param n seconds */
    abstract Look at(float n);

    /** @param title the short name of a title, see Titles */
    public static Stances of(String title) {
        String t = title.toLowerCase(Locale.ROOT);
        if (t.endsWith("_molfar")) return MOLFAR;
        return switch (t) {
            case "sabre_master", "sword_master", "kharakternyk" -> KOZAK;
            case "bulava_master", "spear_master", "shield_master", "master_rider" -> WATCH;
            case "bow_master", "crossbow_master", "beast_master", "knife_master", "poison_master", "shadow_master", "lisovyk", "big_game_hunter" -> PLASTUN;
            case "forest_keeper" -> HUTSUL;
            case "master_engineer" -> MAISTER;
            default -> CALM;
        };
    }

    private static Look sit(float n) {
        float breath = sin(n * 1.7f), sway = sin(n * .37f) + .5f * sin(n * .83f + 1);
        Look p = new Look();
        p.pose.set(Pose.HIP_Y, .25f + 2.1f * CamperBody.PX, -.35f, 15 + breath * 1.3f + sway, sway * 2.5f, sway * 1.4f).set(Pose.HEAD_DOWN, 2 - breath * .8f, 0, -sway * 1.5f)
                .set(Pose.R_ARM, 34, -4, 6, 46).set(Pose.L_ARM, 34, -4, 6, 46).set(Pose.R_FOOT, .05f, 0, 13).set(Pose.L_FOOT, 0, 0, 17);
        return p.hands(v(-.20f, .50f + breath * .004f, .04f), v(.21f, .50f + sin(n * 1.7f + 1) * .004f, -.02f));
    }

    private static Look stand(float n) {
        float breath = sin(n * 1.7f), sway = sin(n * .37f);
        Look p = new Look();
        p.pose.set(Pose.HIP_Y, 12 * CamperBody.PX, 0, 1 + breath * .5f, sway * 1.5f, sway * .8f).set(Pose.HEAD_DOWN, 0, 0, -sway).set(Pose.R_ARM, 3 + breath, 0, 4, 8)
                .set(Pose.L_ARM, 1 - breath, 0, 4, 8).set(Pose.R_FOOT, .03f, 0, 5).set(Pose.L_FOOT, -.02f, 0, 8);
        return p;
    }

    /** A frame at a spot, its length (+y) pointing one way and its flat side towards another. */
    private static Matrix4f thing(Vector3f at, Vector3f along, Vector3f face) {
        Vector3f y = along.normalize(), z = new Vector3f(y).mul(-y.dot(face)).add(face).normalize(), x = new Vector3f(y).cross(z);
        return new Matrix4f(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, at.x, at.y, at.z, 1);
    }

    private static Vector3f along(Matrix4f thing, float d) {
        return thing.transformPosition(0, d, 0, new Vector3f());
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }
}
