package studio.boloto.vatracolonies.flight;

import com.github.alexthe666.citadel.client.model.AdvancedModelBox;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A piece of wing that flutters along its back edge. Ice and Fire's wings are stiff boards, so the board is cut into a fine grid of the same picture, and
 * waves run over the grid. While nothing flutters the board is drawn as always.
 */
public final class Cloth {
    /** Carried by every part of a model, see mixin/client/flight/ModelBoxMixin. */
    public interface Part {
        Cloth vatra$cloth();

        void vatra$cloth(Cloth cloth);
    }

    /** SKIN hangs between two fingers and is loose at their tips. SAIL is held along its front and loose along its back. BACK is a whole body that bends. */
    enum Kind { SKIN, SAIL, BACK }

    private final Kind kind;
    private final float lag;
    private final List<Corner[]> quads = new ArrayList<>();
    private float amount, high, far;
    private float middle, half, round, aside, breath; // of a BACK
    private double time;

    /** x y z: where in the board, in model pixels. across, back: the same from 0 to 1. side: which way the face looks, 0 for the narrow edges. */
    private record Corner(float x, float y, float z, float u, float v, float across, float back, float side, Vector3f normal) {}

    private Cloth(Kind kind, float lag) {
        this.kind = kind;
        this.lag = lag;
    }

    /** amount: how far the edge swings, in model pixels. time: in waves. */
    static void flutter(AdvancedModelBox box, Kind kind, float lag, float amount, double time) {
        if (box == null) return;
        Part part = (Part) (Object) box;
        Cloth cloth = part.vatra$cloth();
        if (cloth == null) {
            if (amount == 0) return;
            part.vatra$cloth(cloth = new Cloth(kind, lag));
            cloth.cut(box);
        }
        cloth.amount = amount;
        cloth.time = time;
    }

    /** Bends a body around the spot where its rider sits. middle, half: that spot and how far the ends are from it. round, aside: how far the ends go down and sideways, in model pixels. */
    static void bend(AdvancedModelBox box, float middle, float half, float round, float aside, float breath) {
        Part part = (Part) (Object) box;
        Cloth cloth = part.vatra$cloth();
        if (cloth == null) {
            part.vatra$cloth(cloth = new Cloth(Kind.BACK, 0));
            cloth.cut(box);
        }
        cloth.middle = middle;
        cloth.half = half;
        cloth.round = round;
        cloth.aside = aside;
        cloth.breath = breath;
    }

    private void drawBack(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        Matrix4f place = pose.pose();
        Matrix3f turn = pose.normal();
        Vector3f at = new Vector3f(), normal = new Vector3f();
        for (Corner[] quad : quads) for (Corner c : quad) {
            float t = (c.z - middle) / half, down = 2 * round * t / half, over = 2 * aside * t / half, wide = 1 + breath * Math.max(0, 1 - t * t);
            normal.set(c.normal.x, c.normal.y, c.normal.z - c.normal.y * down - c.normal.x * over).normalize();
            turn.transform(normal);
            place.transformPosition(at.set((c.x * wide + aside * t * t) / 16, (c.y + round * t * t) / 16, c.z / 16));
            out.vertex(at.x, at.y, at.z, red, green, blue, alpha, c.u, c.v, overlay, light, normal.x, normal.y, normal.z);
        }
    }

    /** Citadel keeps these classes to itself, so this reads them once by name. */
    private void cut(AdvancedModelBox box) {
        try {
            for (var board : box.cubeList) {
                high = Math.max(.01F, board.posY2 - board.posY1);
                far = Math.max(.01F, board.posZ2 - board.posZ1);
                Object sides = board.getClass().getField("quads").get(board);
                for (int i = 0; i < Array.getLength(sides); i++) {
                    Object side = Array.get(sides, i);
                    Object corners = field(side, "vertexPositions");
                    Vector3f normal = (Vector3f) field(side, "normal");
                    Vector3f[] at = new Vector3f[4];
                    float[] u = new float[4], v = new float[4];
                    for (int k = 0; k < 4; k++) {
                        Object corner = Array.get(corners, k);
                        at[k] = (Vector3f) field(corner, "position");
                        u[k] = (float) field(corner, "textureU");
                        v[k] = (float) field(corner, "textureV");
                    }
                    float one = at[0].distance(at[1]), two = at[1].distance(at[2]);
                    if (one < .001F || two < .001F) continue;
                    int n = Mth.clamp(Math.round(one / 4.5F), 1, 8), m = Mth.clamp(Math.round(two / 4.5F), 1, 8);
                    for (int a = 0; a < n; a++) for (int b = 0; b < m; b++) {
                        quads.add(new Corner[]{corner(at, u, v, a / (float) n, b / (float) m, board.posY1, board.posZ1, normal), corner(at, u, v, (a + 1) / (float) n, b / (float) m, board.posY1, board.posZ1, normal),
                                corner(at, u, v, (a + 1) / (float) n, (b + 1) / (float) m, board.posY1, board.posZ1, normal), corner(at, u, v, a / (float) n, (b + 1) / (float) m, board.posY1, board.posZ1, normal)});
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            quads.clear(); // another Citadel: the board stays stiff
        }
    }

    private static Object field(Object of, String name) throws ReflectiveOperationException {
        Field field = of.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    private Corner corner(Vector3f[] at, float[] u, float[] v, float a, float b, float top, float front, Vector3f normal) {
        float[] w = {(1 - a) * (1 - b), a * (1 - b), a * b, (1 - a) * b};
        float x = 0, y = 0, z = 0, s = 0, t = 0;
        for (int k = 0; k < 4; k++) {
            x += at[k].x * w[k];
            y += at[k].y * w[k];
            z += at[k].z * w[k];
            s += u[k] * w[k];
            t += v[k] * w[k];
        }
        return new Corner(x, y, z, s, t, (y - top) / high, (z - front) / far, Math.abs(normal.x) > .5F ? Math.signum(normal.x) : 0, normal);
    }

    /** How far out of its plane this spot is. */
    private float swing(float across, float back) {
        float loose, run;
        if (kind == Kind.SKIN) {
            loose = (float) Math.pow(Mth.clamp(across, 0, 1), 1.5) * Mth.sin(Mth.PI * Mth.clamp(back, 0, 1));
            run = across * 1.35F + back * .45F;
        } else {
            loose = (float) Math.pow(Mth.clamp(back, 0, 1), 1.6) * Mth.sqrt(Mth.sin(Mth.PI * Mth.clamp(across, 0, 1))); // still where the next piece of skin begins
            run = back * .7F + across * .9F;
        }
        float p = (float) ((run - time + lag) % 64) * Mth.TWO_PI;
        return amount * loose * (Mth.sin(p) + .24F * Mth.sin(p * 2.3F + lag * 9));
    }

    /** False: draw the board itself. */
    public boolean draw(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (kind == Kind.BACK && !quads.isEmpty() && (round != 0 || aside != 0 || breath != 0)) {
            drawBack(pose, out, light, overlay, red, green, blue, alpha);
            return true;
        }
        if (amount < .02F || quads.isEmpty()) return false;
        Matrix4f place = pose.pose();
        Matrix3f turn = pose.normal();
        Vector3f at = new Vector3f(), normal = new Vector3f();
        for (Corner[] quad : quads) {
            for (Corner c : quad) {
                float here = swing(c.across, c.back);
                normal.set(c.normal);
                if (c.side != 0) {
                    float step = .02F;
                    normal.set(1, -(swing(c.across + step, c.back) - here) / (step * high), -(swing(c.across, c.back + step) - here) / (step * far)).normalize().mul(c.side);
                }
                turn.transform(normal);
                place.transformPosition(at.set((c.x + here) / 16, c.y / 16, c.z / 16));
                out.vertex(at.x, at.y, at.z, red, green, blue, alpha, c.u, c.v, overlay, light, normal.x, normal.y, normal.z);
            }
        }
        return true;
    }
}
