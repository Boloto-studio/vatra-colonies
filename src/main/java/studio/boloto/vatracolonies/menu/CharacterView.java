package studio.boloto.vatracolonies.menu;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import studio.boloto.vatracolonies.VatraColonies;

/** The player's character in the pause menu: the campfire character in one of the {@link Stances}, with its own light. Only its head follows the mouse. */
public final class CharacterView {
    private static final float RAD = (float) (Math.PI / 180), BLEND = .35f;
    private static final ResourceLocation LOG_SIDE = new ResourceLocation("textures/block/spruce_log.png"), LOG_TOP = new ResourceLocation("textures/block/spruce_log_top.png");
    private static final int COVER = 0x2F5A2B, PAGE = 0xF0DDB8, LEAF = 0xD8BE90, WRITING = 0xB58CFF;

    private final CamperBody body = new CamperBody();
    private final Map<Stances.Thing, SolidPicture> pictures = new EnumMap<>(Stances.Thing.class);
    private final long born = Util.getMillis();
    private Stances stance;
    @Nullable
    private Stances before;
    private float switched = -9, last, headYaw, headDown;

    public CharacterView(Stances stance) {
        this.stance = stance;
    }

    /** Slowly moves into another stance. */
    public void set(Stances next) {
        if (next == stance) return;
        before = stance;
        stance = next;
        switched = now();
    }

    public boolean glows() {
        return stance == Stances.MOLFAR;
    }

    private float now() {
        return (Util.getMillis() - born) / 1000f;
    }

    /**
     * @param x      the left edge of the picture in interface units, and so on
     * @param lookX  where the mouse is, seen from the head, in degrees to the right and down
     * @param still  whether nothing may move
     */
    public void draw(GuiGraphics g, AbstractClientPlayer player, float x, float y, float w, float h, float lookX, float lookY, boolean still) {
        Window window = Minecraft.getInstance().getWindow();
        if (window.getWidth() == 0 || window.getHeight() == 0) return;
        g.flush();
        float real = now(), n = still ? .6f : real, passed = Math.min(.2f, real - last);
        last = real;
        Stances.Look look = stance.at(n);
        float share = still || before == null ? 1 : Pose.smooth((real - switched) / BLEND), yaw = stance.yaw, middle = middle(stance);
        if (share < 1) {
            Pose pose = before.at(n).pose.towards(look.pose, share);
            System.arraycopy(pose.v, 0, look.pose.v, 0, Pose.SIZE);
            yaw = before.yaw + (yaw - before.yaw) * share;
            middle = middle(before) + (middle - middle(before)) * share;
        }
        float ease = still ? 1 : 1 - (float) Math.exp(-7.7f * passed);
        headYaw += ((still ? 0 : lookX) - headYaw) * ease;
        headDown += ((still ? 0 : lookY) - headDown) * ease;
        float[] v = look.pose.v;
        v[Pose.HEAD_DOWN] = clamp(v[Pose.HEAD_DOWN] * (1 - Math.min(1, Math.abs(headYaw) / 30)) + headDown, 28);
        v[Pose.HEAD_YAW] = clamp(v[Pose.HEAD_YAW] + headYaw - yaw * .5f, 48);

        // the picture is a part of the window: draw as if it was all of it, then shrink and move that
        float wide = window.getGuiScaledWidth(), tall = window.getGuiScaledHeight();
        Matrix4f projection = new Matrix4f().translation((x + w / 2) / wide * 2 - 1, 1 - (y + h / 2) / tall * 2, 0).scale(w / wide, h / tall, 1)
                .mul(new Matrix4f().setPerspective(.30f, w / h, 1, 20));
        Matrix4f view = new Matrix4f().translate(0, 0, -6.9f).rotateX(7 * RAD).translate(0, -middle, 0).rotateY(yaw * RAD);

        PoseStack stack = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        stack.pushPose();
        try {
            stack.setIdentity();
            RenderSystem.applyModelViewMatrix(); // corners are moved into view here, so that the light stays where the viewer is
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            Shapes shapes = new Shapes(view);
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
            shapes.begin(player.getSkinTextureLocation());
            body.draw(look.pose, look.want, look.grip, 0, "slim".equals(player.getModelName()), shapes::vertex);
            shapes.end();
            if (stance.seat) seat(shapes);
            for (Stances.Held held : look.held) if (held != null) held(shapes, held);
            if (look.book != null) book(shapes, look.book, n);
        } finally {
            stack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.enableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            // everything drawn on the menu after this must not end up behind the character
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }

    private static float middle(Stances stance) {
        return stance.seat ? .78f : .93f;
    }

    private static float clamp(float value, float most) {
        return Math.max(-most, Math.min(most, value));
    }

    /** Collects corners, moves them into view and lights them: a cool light from the upper left and a warm one from the right. */
    private static final class Shapes {
        private static final Vector3f KEY = new Vector3f(-.45f, .75f, .6f).normalize(), FIRE = new Vector3f(.8f, -.1f, .5f).normalize();

        private final Matrix4f view;
        private final BufferBuilder out = Tesselator.getInstance().getBuilder();
        private final Vector3f p = new Vector3f(), n = new Vector3f();

        Shapes(Matrix4f view) {
            this.view = view;
        }

        void begin(ResourceLocation texture) {
            RenderSystem.setShaderTexture(0, texture);
            out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        }

        void end() {
            BufferUploader.drawWithShader(out.end());
        }

        void vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v) {
            corner(x, y, z, nx, ny, nz, 0xFFFFFF).uv(u, v).endVertex();
        }

        com.mojang.blaze3d.vertex.VertexConsumer corner(float x, float y, float z, float nx, float ny, float nz, int rgb) {
            view.transformPosition(x, y, z, p);
            view.transformDirection(nx, ny, nz, n).normalize();
            float light = .62f + .34f * Math.max(0, n.dot(KEY)) + .16f * Math.max(0, n.z), warm = Math.max(0, n.dot(FIRE));
            return out.vertex(p.x, p.y, p.z).color(tone(rgb >> 16, light + warm * .22f), tone(rgb >> 8, light * .97f + warm * .12f), tone(rgb, light * .92f + warm * .03f), 1f);
        }

        private static float tone(int part, float light) {
            return Math.min(1, (part & 255) / 255f * light);
        }
    }

    // ---- things

    private static SolidPicture load(Stances.Thing thing) {
        try {
            return switch (thing) {
                case SABRE -> SolidPicture.load(item("minecolonies", "iron_scimitar"), item("minecraft", "iron_sword"));
                case BOW -> SolidPicture.load(item("magistuarmory", "longbow"), item("minecraft", "bow"));
                case AXE -> SolidPicture.load(item("slavicarmory", "steel_rus_axe"), item("minecraft", "iron_axe"));
                case GEAR -> SolidPicture.load(item("create", "precision_mechanism"), item("minecraft", "clock_00"));
                case WRENCH -> SolidPicture.load(new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/menus/wrench.png"));
            };
        } catch (IOException e) {
            LogUtils.getLogger().error("The character in the pause menu has nothing to hold", e);
            return new SolidPicture(LOG_SIDE, List.of());
        }
    }

    private static ResourceLocation item(String mod, String name) {
        return new ResourceLocation(mod, "textures/item/" + name + ".png");
    }

    private void held(Shapes shapes, Stances.Held held) {
        SolidPicture picture = pictures.computeIfAbsent(held.thing(), CharacterView::load);
        if (picture.quads().isEmpty()) return;
        Matrix4f at = new Matrix4f(held.at()).scale(held.size()).rotateZ(held.turn() * RAD).translate(-held.grip(), -held.grip(), 0);
        Vector3f p = new Vector3f(), n = new Vector3f();
        shapes.begin(picture.texture());
        for (float[] quad : picture.quads()) {
            at.transformDirection(SceneMesh.normal(quad, 0, 5, n)).normalize();
            for (int i = 0; i < 20; i += 5) {
                at.transformPosition(quad[i], quad[i + 1], quad[i + 2], p);
                shapes.vertex(p.x, p.y, p.z, n.x, n.y, n.z, quad[i + 3], quad[i + 4]);
            }
        }
        shapes.end();
    }

    /** A low stump, fourteen pixels wide. */
    private static void seat(Shapes shapes) {
        float w = 7 / 16f, h = 4.3f / 16, z0 = -.47f - 5 / 16f, z1 = -.47f + 5 / 16f;
        shapes.begin(LOG_SIDE);
        side(shapes, 0, 1, -w, z1, w, z1, h, 14 / 16f);
        side(shapes, 0, -1, w, z0, -w, z0, h, 14 / 16f);
        side(shapes, -1, 0, -w, z0, -w, z1, h, 10 / 16f);
        side(shapes, 1, 0, w, z1, w, z0, h, 10 / 16f);
        shapes.end();
        shapes.begin(LOG_TOP);
        shapes.vertex(-w, h, z0, 0, 1, 0, 0, 3 / 16f);
        shapes.vertex(-w, h, z1, 0, 1, 0, 0, 13 / 16f);
        shapes.vertex(w, h, z1, 0, 1, 0, 1, 13 / 16f);
        shapes.vertex(w, h, z0, 0, 1, 0, 1, 3 / 16f);
        shapes.end();
    }

    private static void side(Shapes shapes, float nx, float nz, float x0, float z0, float x1, float z1, float h, float u) {
        shapes.vertex(x0, h, z0, nx, 0, nz, 0, 0);
        shapes.vertex(x0, 0, z0, nx, 0, nz, 0, h);
        shapes.vertex(x1, 0, z1, nx, 0, nz, u, h);
        shapes.vertex(x1, h, z1, nx, 0, nz, u, 0);
    }

    private record Block(Matrix4f at, float x, float y, float z, float w, float h, float d, int rgb) {}

    /** An open book in the lap; every five seconds a page turns. */
    private static void book(Shapes shapes, Matrix4f at, float n) {
        List<Block> blocks = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            Matrix4f half = new Matrix4f(at).rotateZ(side * 9 * RAD);
            float x = side < 0 ? -.20f : 0;
            blocks.add(new Block(half, x - .01f, -.025f, -.15f, .22f, .02f, .30f, COVER));
            blocks.add(new Block(half, x, -.005f, -.135f, .195f, .03f, .27f, PAGE));
            for (int i = 0; i < 5; i++) blocks.add(new Block(half, x + .03f, .0252f, -.10f + i * .045f, .12f - i % 2 * .03f, .001f, .014f, i == 0 ? WRITING : 0x6B4A2A));
        }
        float turn = n % 5 / 1.1f;
        if (turn < 1) blocks.add(new Block(new Matrix4f(at).rotateZ((9 + 162 * Pose.smooth(turn)) * RAD), 0, .028f, -.13f, .19f, .004f, .26f, LEAF));
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        shapes.out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Block b : blocks) block(shapes, b);
        shapes.end();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
    }

    private static void block(Shapes shapes, Block b) {
        float a = b.x + b.w, t = b.y + b.h, e = b.z + b.d;
        face(shapes, b, 0, 0, 1, b.x, t, e, b.x, b.y, e, a, b.y, e, a, t, e);
        face(shapes, b, 0, 0, -1, a, t, b.z, a, b.y, b.z, b.x, b.y, b.z, b.x, t, b.z);
        face(shapes, b, -1, 0, 0, b.x, t, b.z, b.x, b.y, b.z, b.x, b.y, e, b.x, t, e);
        face(shapes, b, 1, 0, 0, a, t, e, a, b.y, e, a, b.y, b.z, a, t, b.z);
        face(shapes, b, 0, 1, 0, b.x, t, b.z, b.x, t, e, a, t, e, a, t, b.z);
        face(shapes, b, 0, -1, 0, b.x, b.y, e, b.x, b.y, b.z, a, b.y, b.z, a, b.y, e);
    }

    private static void face(Shapes shapes, Block b, float nx, float ny, float nz, float... c) {
        Vector3f n = b.at.transformDirection(new Vector3f(nx, ny, nz)).normalize(), p = new Vector3f();
        for (int i = 0; i < 12; i += 3) {
            b.at.transformPosition(c[i], c[i + 1], c[i + 2], p);
            shapes.corner(p.x, p.y, p.z, n.x, n.y, n.z, b.rgb).endVertex();
        }
    }
}
