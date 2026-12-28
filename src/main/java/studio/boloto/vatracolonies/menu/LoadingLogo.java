package studio.boloto.vatracolonies.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Vatra's logo and one progress bar, drawn over Forge's start-up screen. Black, to match Forge's dark screen before it. */
public final class LoadingLogo {
    private static final ResourceLocation LOGO = new ResourceLocation("vatracolonies", "loading_logo");
    private static int imageWidth, imageHeight;
    private static float shown;
    private static boolean ready, broken;

    private LoadingLogo() {}

    public static void draw(GuiGraphics graphics, float progress, float alpha) {
        if (broken || alpha <= 0.01f) return;
        PoseStack view = RenderSystem.getModelViewStack();
        // Forge leaves the screen upside down and in real pixels, so set up the normal menu view for this
        RenderSystem.backupProjectionMatrix();
        view.pushPose();
        try {
            if (!ready) load();
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, graphics.guiWidth(), graphics.guiHeight(), 0, -3000, 3000), VertexSorting.ORTHOGRAPHIC_Z);
            view.setIdentity();
            RenderSystem.applyModelViewMatrix();
            int w = graphics.guiWidth(), h = graphics.guiHeight(), a = Mth.clamp((int) (alpha * 255), 4, 255) << 24;
            shown = Mth.clamp(shown * 0.95f + progress * 0.05f, 0, 1);
            graphics.fill(RenderType.guiOverlay(), 0, 0, w, h, a);

            int lw = Math.min(w * 6 / 10, h * 11 / 10), lh = lw * imageHeight / imageWidth, x = (w - lw) / 2, y = h * 42 / 100 - lh / 2;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            graphics.setColor(1, 1, 1, alpha);
            graphics.blit(LOGO, x, y, lw, lh, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
            graphics.setColor(1, 1, 1, 1);

            int bw = lw * 7 / 10, bx = (w - bw) / 2, by = h * 64 / 100, bh = Math.max(6, h / 50);
            graphics.fill(RenderType.guiOverlay(), bx, by, bx + bw, by + bh, a | 0xC26A35);
            graphics.fill(RenderType.guiOverlay(), bx + 1, by + 1, bx + bw - 1, by + bh - 1, a | 0x121217);
            graphics.fill(RenderType.guiOverlay(), bx + 2, by + 2, bx + 2 + Math.round((bw - 4) * shown), by + bh - 2, a | 0x9B2226);
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
        } catch (Exception e) {
            broken = true; // Forge's own screen shows again
            LogUtils.getLogger().warn("Vatra's loading screen didn't work, using Forge's", e);
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
    }

    /** Read straight from the jar: the game's textures aren't loaded yet. */
    private static void load() throws java.io.IOException {
        try (InputStream in = LoadingLogo.class.getResourceAsStream("/assets/vatracolonies/textures/gui/loading_logo.png")) {
            NativeImage image = NativeImage.read(in);
            imageWidth = image.getWidth();
            imageHeight = image.getHeight();
            DynamicTexture texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            Minecraft.getInstance().getTextureManager().register(LOGO, texture);
            ready = true;
        }
    }
}
