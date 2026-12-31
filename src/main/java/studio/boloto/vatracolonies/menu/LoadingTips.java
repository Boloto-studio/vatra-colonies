package studio.boloto.vatracolonies.menu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * The loading screens: a clean picture that fills the window, a shade on the left and the tip's writing on top. The writing is sized by the
 * window's height and stays in the bottom left corner, so nothing is cut off on square-ish or very wide screens.
 * The pack (vatra-loading-screens.zip) is made by drafts/loading-screens/build.py.
 */
public final class LoadingTips {
    private static final ResourceLocation PICTURES = new ResourceLocation("vatracolonies", "loading/pictures.json");
    private static final int PHOTO_W = 1920, PHOTO_H = 1080;
    /** The design is for a 1080 high window: writing 72 from the edges (24 of its 96 are in the image itself), 808 wide. */
    private static final float EDGE = 72, WIDTH = 808;
    /** Where the shade changes, and how dark it is there. */
    private static final float[] STOPS = {0, 614, 883, 1152};
    private static final int[] SHADE = {0xE8, 0xB8, 0x50, 0};
    private static JsonObject pictures;
    private static boolean broken;

    private LoadingTips() {}

    /**
     * @param tip the writing, .../backgrounds/NN.png, at twice the design's size
     * @return false if this isn't one of ours, so the mod draws it the usual way
     */
    public static boolean draw(GuiGraphics g, ResourceLocation tip, int tipW, int tipH, int w, int h, float brightness, float opacity) {
        if (broken) return false;
        try {
            if (pictures == null) {
                try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(PICTURES)) {
                    pictures = JsonParser.parseReader(in).getAsJsonObject();
                }
            }
            String path = tip.getPath(), number = path.substring(path.lastIndexOf('/') + 1, path.length() - 4);
            if (!pictures.has(number)) return false;
            ResourceLocation photo = new ResourceLocation("vatracolonies", "textures/loading/" + pictures.get(number).getAsString() + ".jpg");

            g.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(brightness, brightness, brightness, opacity);
            PoseStack pose = g.pose();

            // Fills the window. On a narrow one more is cut off the left, where the shade hides the picture anyway.
            float fill = Math.max((float) w / PHOTO_W, (float) h / PHOTO_H);
            pose.pushPose();
            pose.translate((w - PHOTO_W * fill) * 0.65f, (h - PHOTO_H * fill) * 0.5f, 0);
            pose.scale(fill, fill, 1);
            smooth(photo);
            g.blit(photo, 0, 0, 0, 0, PHOTO_W, PHOTO_H, PHOTO_W, PHOTO_H);
            pose.popPose();

            float s = Math.min(h / 1080f, w / (WIDTH + EDGE));
            shade(g, s, h);
            pose.pushPose();
            pose.translate(EDGE * s, h - EDGE * s - tipH * s / 2, 0);
            pose.scale(s / 2, s / 2, 1);
            smooth(tip);
            g.blit(tip, 0, 0, 0, 0, tipW, tipH, tipW, tipH);
            pose.popPose();
            return true;
        } catch (Exception e) {
            broken = true;
            LogUtils.getLogger().warn("Vatra's loading screens didn't work", e);
            return false;
        } finally {
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }

    private static void smooth(ResourceLocation texture) {
        Minecraft.getInstance().getTextureManager().getTexture(texture).setFilter(true, false);
    }

    private static void shade(GuiGraphics g, float s, int h) {
        Matrix4f at = g.pose().last().pose();
        VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        for (int i = 0; i < 3; i++) {
            float x0 = STOPS[i] * s, x1 = STOPS[i + 1] * s;
            out.vertex(at, x0, 0, 0).color(18, 11, 7, SHADE[i]).endVertex();
            out.vertex(at, x0, h, 0).color(18, 11, 7, SHADE[i]).endVertex();
            out.vertex(at, x1, h, 0).color(18, 11, 7, SHADE[i + 1]).endVertex();
            out.vertex(at, x1, 0, 0).color(18, 11, 7, SHADE[i + 1]).endVertex();
        }
        g.flush();
        RenderSystem.enableBlend(); // drawing the shade turned it off
    }
}
