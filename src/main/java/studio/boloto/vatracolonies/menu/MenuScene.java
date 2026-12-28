package studio.boloto.vatracolonies.menu;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.List;
import java.util.Random;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * The campsite behind the title screen. Built the first time it is drawn, thrown away when a world loads. Everything is drawn with the
 * game's plainest shader and its own light, so nothing here needs a world. If anything fails, it is logged once and the
 * usual background comes back until the next resource reload.
 */
public final class MenuScene {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation FILE = new ResourceLocation(VatraColonies.MOD_ID, "menu_scene/campsite.json");
    private static final ResourceLocation FLAME = new ResourceLocation(VatraColonies.MOD_ID, "menu_flame");
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");
    private static final int SMOKE = 9, SPARKS = 14, GLOW_EDGES = 24;

    @Nullable
    private static MenuScene current;
    private static boolean failed, resourcesReady;

    /** Changes with every resource reload. */
    private final BakedModel models;
    private final SceneFile scene;
    private final SceneMesh mesh;
    private final VertexBuffer stars;
    private final List<float[]> stick, blade;
    private final int flameFrames;
    private final CamperBody body = new CamperBody();
    private Camper camper;
    private final long born = Util.getMillis();
    private float swayX, swayY, lastNow, zoom = 1;
    private boolean wantCloser;
    private final Vector3f right = new Vector3f(), up = new Vector3f();

    // ---- from outside

    /** Draws the scene where the title screen's panorama would be. @return false if the panorama should be drawn after all */
    public static boolean drawOnTitle() {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof TitleScreen) || mc.level != null) return false;
        if (!MenuConfig.on(MenuConfig.enabled)) {
            close();
            return false;
        }
        return draw(false);
    }

    /** Draws the camp behind a menu opened from the title screen; only once the title screen has built it. FancyMenu's own screens are a few buttons, all others get dimmed. */
    public static boolean drawBehind(Screen screen, GuiGraphics g) {
        return drawBehind(screen, g, 0xA0000000);
    }

    /** @param shade laid over the camp, so that what is in front can be read */
    public static boolean drawBehind(Screen screen, GuiGraphics g, int shade) {
        if (current == null || Minecraft.getInstance().level != null || !MenuConfig.on(MenuConfig.enabled)) return false;
        g.flush();
        if (!draw(false)) return false;
        if (!screen.getClass().getName().startsWith("de.keksuccino.fancymenu")) g.fill(0, 0, screen.width, screen.height, shade);
        return true;
    }

    /** @param leaving whether the walk-off is being shown for real; otherwise the camper comes back after it */
    static boolean draw(boolean leaving) {
        if (failed || !resourcesReady) return false;
        try {
            BakedModel models = Minecraft.getInstance().getModelManager().getMissingModel();
            if (models == null) return false;
            if (current != null && current.models != models) close(); // new ones were loaded, so every texture position may have moved
            if (current == null) current = new MenuScene(models);
            current.render(leaving);
            return true;
        } catch (Exception | LinkageError | AssertionError e) {
            fail(e);
            return false;
        }
    }

    private static void fail(Throwable e) {
        failed = true;
        LOG.error("The living main menu failed, so the usual background is shown instead", e);
        try {
            BufferBuilder builder = Tesselator.getInstance().getBuilder();
            if (builder.building()) builder.end().release(); // or the next thing drawn on the menu would crash
            close();
        } catch (RuntimeException again) {
            LOG.error("It couldn't be cleaned up either", again);
        }
    }

    /** Frees the graphics memory. The scene is built again when the title screen next needs it. */
    static void close() {
        MenuScene scene = current;
        if (scene == null) return;
        current = null;
        scene.mesh.close();
        scene.stars.close();
        Minecraft.getInstance().getTextureManager().release(FLAME);
    }

    /** Reads the scene file again and gives a scene that failed another chance. */
    static void resourcesReloaded() {
        close();
        resourcesReady = true;
        failed = false;
    }

    static boolean isShowing() {
        return current != null && !failed;
    }

    static void leave() {
        if (current != null) current.camper.start(Camper.Act.WALK_OFF, current.now());
    }

    static float sinceLeaving() {
        return current == null ? Float.MAX_VALUE : current.camper.into(current.now());
    }

    /** Moves the camera closer to the camp, behind the settings. Has to be asked for before each frame. */
    public static void closer() {
        if (current != null) current.wantCloser = true;
    }

    /** The camp as it is, for the skin screen. */
    public static boolean drawPlain(GuiGraphics g) {
        if (Minecraft.getInstance().level != null || !MenuConfig.on(MenuConfig.enabled)) return false;
        g.flush();
        return draw(false);
    }

    public static void lookAtSelf() {
        if (current != null) current.camper.lookAtSelf(current.now());
    }

    /** For tests: "walk", "look" or "join", which plays everything joining does and then returns to the title screen. */
    public static void test(String what) {
        Minecraft mc = Minecraft.getInstance();
        if (!isShowing()) return;
        switch (what) {
            case "walk" -> leave();
            case "look" -> lookAtSelf();
            case "join" -> mc.setScreen(new DepartureScreen(() -> mc.setScreen(new TitleScreen())));
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- building

    private MenuScene(BakedModel models) throws Exception {
        this.models = models;
        Minecraft mc = Minecraft.getInstance();
        try (Reader reader = mc.getResourceManager().openAsReader(FILE)) {
            scene = new Gson().fromJson(reader, SceneFile.class);
        }
        stick = SceneMesh.item(stack(scene.stick, Items.STICK));
        List<float[]> sharp = SceneMesh.item(stack(scene.blade, Items.IRON_SWORD));
        blade = sharp.isEmpty() ? SceneMesh.item(new ItemStack(Items.IRON_SWORD)) : sharp;
        camper = newCamper();
        CamperSkin.request();
        mesh = new SceneMesh(scene);
        try {
            flameFrames = mesh.flameTexture == null ? 1 : loadFlame(mesh.flameTexture);
            stars = stars();
        } catch (Exception e) {
            mesh.close();
            throw e;
        }
    }

    private static ItemStack stack(String name, Item otherwise) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(name));
        return new ItemStack(item == null || item == Items.AIR ? otherwise : item);
    }

    private Camper newCamper() {
        float toViewer = (float) Math.toDegrees(Math.atan2(scene.eye[0] - scene.camper[0], scene.eye[2] - scene.camper[1]));
        return new Camper(scene.camper[0], scene.camper[1], scene.facing, scene.stumpHeight, toViewer, scene.walk);
    }

    /**
     * Loads our own copy of the flame's picture, because another mod in the pack replaces the usual one with a single moving frame.
     *
     * @return how many frames it has; they are below each other
     */
    private static int loadFlame(ResourceLocation texture) throws IOException {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(texture)) {
            NativeImage image = NativeImage.read(in);
            Minecraft.getInstance().getTextureManager().register(FLAME, new DynamicTexture(image));
            return Math.max(1, image.getHeight() / image.getWidth());
        }
    }

    private static VertexBuffer stars() {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Random random = new Random(41);
        Vector3f at = new Vector3f(), side = new Vector3f(), over = new Vector3f();
        for (int i = 0; i < 900; i++) {
            at.set(random.nextFloat() * 2 - 1, random.nextFloat(), random.nextFloat() * 2 - 1);
            if (at.lengthSquared() > 1 || at.lengthSquared() < 0.01f) continue;
            at.normalize();
            float size = 0.05f + random.nextFloat() * 0.06f, bright = (0.25f + 0.75f * random.nextFloat()) * Math.min(1, at.y * 4);
            at.cross(0, 1, 0, side).normalize().mul(size);
            side.cross(at, over).normalize().mul(size);
            at.mul(60);
            for (int c = 0; c < 4; c++) {
                float s = c == 0 || c == 3 ? -1 : 1, o = c < 2 ? -1 : 1;
                b.vertex(at.x + side.x * s + over.x * o, at.y + side.y * s + over.y * o, at.z + side.z * s + over.z * o).color(bright * 0.85f, bright * 0.9f, bright, 1f).endVertex();
            }
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(b.end());
        VertexBuffer.unbind();
        return buffer;
    }

    // ---- drawing

    private float now() {
        return (Util.getMillis() - born) / 1000f;
    }

    private void render(boolean leaving) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        if (window.getWidth() == 0 || window.getHeight() == 0) return;
        float now = now();
        if (!leaving && camper.act() == Camper.Act.WALK_OFF && camper.into(now) > Camper.WALK_TIME + 0.7f) camper = newCamper();
        Pose pose = camper.update(now);
        float flicker = CampLight.flicker(now);

        // the picture shifts slightly with the mouse
        float toX = (float) (mc.mouseHandler.xpos() / Math.max(1, window.getScreenWidth()) * 2 - 1), toY = (float) (mc.mouseHandler.ypos() / Math.max(1, window.getScreenHeight()) * 2 - 1);
        float ease = 1 - (float) Math.exp(-4 * Math.min(0.2f, now - lastNow));
        lastNow = now;
        zoom += ((wantCloser ? 1.35f : 1) - zoom) * ease;
        wantCloser = false;
        swayX += (Math.max(-1, Math.min(1, toX)) - swayX) * ease;
        swayY += (Math.max(-1, Math.min(1, toY)) - swayY) * ease;

        float aspect = (float) window.getWidth() / window.getHeight(), wide = 16f / 9f;
        float half = (float) Math.tan(Math.toRadians(scene.fov) / 2);
        if (aspect < wide) half *= wide / aspect; // narrow windows still show the whole camp
        half /= zoom;
        Matrix4f projection = new Matrix4f().setPerspective(2 * (float) Math.atan(half), aspect, 0.1f, 120f);
        Vector3f eye = new Vector3f(scene.eye), look = new Vector3f(scene.look), aside = new Vector3f(look).sub(eye).cross(0, 1, 0).normalize();
        eye.add(aside.mul(swayX * 0.35f)).add(0, -swayY * 0.18f + 0.03f * (float) Math.sin(now * 0.5f), 0);
        Matrix4f view = new Matrix4f().setLookAt(eye.x, eye.y, eye.z, look.x, look.y, look.z, 0, 1, 0);
        right.set(view.m00(), view.m10(), view.m20());
        up.set(view.m01(), view.m11(), view.m21());

        PoseStack stack = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        stack.pushPose();
        try {
            stack.setIdentity();
            stack.mulPoseMatrix(view);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            sky(eye, now);
            camp(flicker);
            camper(pose, flicker);
            flames(now);
            airborne(now, flicker);
        } finally {
            VertexBuffer.unbind();
            stack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            // the buttons come after this and must not end up behind the camp
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }

    private void sky(Vector3f eye, float now) {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        PoseStack stack = RenderSystem.getModelViewStack();
        stack.pushPose();
        stack.translate(eye.x, eye.y, eye.z);
        RenderSystem.applyModelViewMatrix();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float[][] bands = {{-1, 0.012f, 0.018f, 0.035f}, {-0.02f, 0.035f, 0.055f, 0.105f}, {0.2f, 0.025f, 0.04f, 0.09f}, {0.55f, 0.013f, 0.02f, 0.052f}, {1, 0.008f, 0.012f, 0.035f}};
        int around = 16;
        for (int i = 0; i + 1 < bands.length; i++) {
            for (int s = 0; s < around; s++) {
                dome(b, bands[i], s, around);
                dome(b, bands[i], s + 1, around);
                dome(b, bands[i + 1], s + 1, around);
                dome(b, bands[i + 1], s, around);
            }
        }
        BufferUploader.drawWithShader(b.end());

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        stars.bind();
        stars.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();

        // a full moon, up and to the left of the view
        Vector3f moon = new Vector3f(scene.look).sub(eye).normalize().mul(50).add(new Vector3f(right).mul(-21)).add(0, 14, 0);
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, MOON);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        billboard(b, moon.x, moon.y, moon.z, 4.2f, 0.75f, 0.82f, 0.95f, 1, 0, 0, 0.25f, 0.5f);
        BufferUploader.drawWithShader(b.end());

        stack.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static void dome(BufferBuilder b, float[] band, int step, int around) {
        double a = Math.PI * 2 * step / around;
        float flat = (float) Math.sqrt(Math.max(0, 1 - band[0] * band[0])) * 80;
        b.vertex(Math.sin(a) * flat, band[0] * 80, Math.cos(a) * flat).color(band[1], band[2], band[3], 1f).endVertex();
    }

    private void camp(float flicker) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        mesh.still().bind();
        mesh.still().drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        // the same faces again, adding the fire's light at its strength right now
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        float strength = CampLight.FIRE_RANGE * flicker;
        RenderSystem.setShaderColor(strength, strength, strength, 1);
        mesh.fire().bind();
        mesh.fire().drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    private void camper(Pose pose, float flicker) {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, CamperSkin.texture());
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        Vector3f n = new Vector3f(), c = new Vector3f(), f = new Vector3f();
        body.draw(pose, camper.hand, camper.grip, 1, CamperSkin.slim(), (x, y, z, nx, ny, nz, u, v) -> {
            shade(x, y, z, n.set(nx, ny, nz), flicker, c, f);
            b.vertex(x, y, z).color(c.x, c.y, c.z, 1f).uv(u, v).endVertex();
        });
        BufferUploader.drawWithShader(b.end());

        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        RenderSystem.disableCull();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        item(b, stick, MenuItems.at(scene, camper.stick, 0.85f), flicker);
        item(b, blade, MenuItems.at(scene, camper.blade, 0.85f), flicker);
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    private void item(BufferBuilder b, List<float[]> quads, Matrix4f at, float flicker) {
        Vector3f p = new Vector3f(), n = new Vector3f(), c = new Vector3f(), f = new Vector3f();
        for (float[] quad : quads) {
            at.transformDirection(SceneMesh.normal(quad, 0, 5, n)).normalize();
            for (int i = 0; i < 4; i++) {
                at.transformPosition(quad[i * 5], quad[i * 5 + 1], quad[i * 5 + 2], p);
                shade(p.x, p.y, p.z, n, flicker, c, f);
                b.vertex(p.x, p.y, p.z).color(c.x, c.y, c.z, 1f).uv(quad[i * 5 + 3], quad[i * 5 + 4]).endVertex();
            }
        }
    }

    /** Light on something that moves: no shadows, but the flicker is included. */
    private void shade(float x, float y, float z, Vector3f n, float flicker, Vector3f c, Vector3f f) {
        mesh.light.still(x, y, z, n, false, c);
        mesh.light.fire(x, y, z, n, false, f);
        c.add(f.mul(flicker));
        c.set(Math.min(1, c.x), Math.min(1, c.y), Math.min(1, c.z));
    }

    private void flames(float now) {
        if (mesh.flames.isEmpty()) return;
        RenderSystem.setShaderTexture(0, FLAME);
        int frame = (int) (now * 10) % flameFrames;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        for (float[] quad : mesh.flames) {
            for (int i = 0; i < 4; i++) {
                b.vertex(quad[i * 5], quad[i * 5 + 1], quad[i * 5 + 2]).color(1f, 1f, 1f, 1f).uv(quad[i * 5 + 3], (quad[i * 5 + 4] + frame) / flameFrames).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    /** The glow around the fire, sparks and smoke. */
    private void airborne(float now, float flicker) {
        float x = scene.fire[0], y = scene.fire[1], z = scene.fire[2];
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        RenderSystem.disableDepthTest();
        b.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        b.vertex(x, y + 0.6f, z).color(1f, 0.5f, 0.15f, 0.2f * flicker).endVertex();
        for (int i = 0; i <= GLOW_EDGES; i++) {
            double a = Math.PI * 2 * i / GLOW_EDGES;
            float s = (float) Math.cos(a) * 2.1f, o = (float) Math.sin(a) * 2.1f;
            b.vertex(x + right.x * s + up.x * o, y + 0.6f + right.y * s + up.y * o, z + right.z * s + up.z * o).color(1f, 0.35f, 0.05f, 0f).endVertex();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableDepthTest();

        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int sparks = SPARKS + (int) (camper.stirring * 16);
        for (int i = 0; i < sparks; i++) {
            float life = 1.3f + noise(i, 0) * 1.6f, turns = now / life + noise(i, 1), age = turns - (float) Math.floor(turns);
            int go = (int) Math.floor(turns);
            float sx = x + (noise(i, go + 2) - 0.5f) * (0.4f + age) + 0.12f * (float) Math.sin(now * 3 + i), sz = z + (noise(i, go + 9) - 0.5f) * (0.4f + age);
            spark(b, sx, y + 0.45f + age * (1.2f + noise(i, 5) * 1.6f), sz, 0.014f, (1 - age) * (i < SPARKS ? 0.8f : camper.stirring));
        }
        BufferUploader.drawWithShader(b.end());

        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        for (int i = 0; i < SMOKE; i++) {
            float turns = now / 5.5f + (float) i / SMOKE, age = turns - (float) Math.floor(turns);
            float warm = Math.max(0, 1 - age * 2.2f), alpha = 0.3f * Math.min(1, age * 6) * (1 - age);
            // not in the corners' colours: the shader throws away anything that starts out nearly clear
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            RenderSystem.setShaderTexture(0, SmokeTextures.ALL[Math.min(11, (int) (age * 12))]);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            billboard(b, x + 0.35f * age * (float) Math.sin(i * 2.4 + now * 0.4) + age * age * 0.7f, y + 0.9f + age * 4.6f, z + 0.3f * age * (float) Math.cos(i * 1.7), 0.2f + age * 0.42f,
                    0.13f + 0.3f * warm, 0.14f + 0.15f * warm, 0.18f + 0.05f * warm, 1, 0, 0, 1, 1);
            BufferUploader.drawWithShader(b.end());
        }
    }

    private static final class SmokeTextures {
        static final ResourceLocation[] ALL = new ResourceLocation[12];

        static {
            for (int i = 0; i < 12; i++) ALL[i] = new ResourceLocation("textures/particle/big_smoke_" + i + ".png");
        }
    }

    private static float noise(int a, int b) {
        double r = Math.sin(a * 12.9898 + b * 78.233) * 43758.5453;
        return (float) (r - Math.floor(r));
    }

    private void spark(BufferBuilder b, float x, float y, float z, float size, float alpha) {
        for (int c = 0; c < 4; c++) {
            float s = c == 0 || c == 3 ? -size : size, o = c < 2 ? -size : size;
            b.vertex(x + right.x * s + up.x * o, y + right.y * s + up.y * o, z + right.z * s + up.z * o).color(1f, 0.6f, 0.2f, alpha).endVertex();
        }
    }

    /** A square that always faces the viewer. */
    private void billboard(BufferBuilder b, float x, float y, float z, float size, float red, float green, float blue, float alpha, float u0, float v0, float u1, float v1) {
        for (int c = 0; c < 4; c++) {
            float s = c == 0 || c == 3 ? -size : size, o = c < 2 ? -size : size;
            b.vertex(x + right.x * s + up.x * o, y + right.y * s + up.y * o, z + right.z * s + up.z * o).color(red, green, blue, alpha)
                    .uv(s < 0 ? u0 : u1, o < 0 ? v1 : v0).endVertex();
        }
    }
}
