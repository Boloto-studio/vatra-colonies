package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.client.model.AnimatedMesh;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.model.armature.HumanoidArmature;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** The player's own character doing one of Epic Fight's moves over and over, on a wooden floor. Only loaded when Epic Fight is there. */
final class MoveFilm {
    private static final ResourceLocation FLOOR = new ResourceLocation("textures/block/spruce_planks.png");
    private static final float BLEND = .14f, REST = .55f, RAD = (float) (Math.PI / 180);

    /** One animation: how long it plays, and how far the character had come before it. */
    private record Clip(StaticAnimation animation, float length, float x, float z) {}

    private final List<Clip> clips = new ArrayList<>();
    private final HumanoidArmature armature = Armatures.BIPED;
    private final ItemStack main, off;
    private final long born = Motion.now();
    private float whole;

    MoveFilm(ItemStack main, ItemStack off, List<ResourceLocation> play) {
        this.main = main;
        this.off = off;
        float x = 0, z = 0;
        for (int k = 0; k < play.size(); k++) {
            StaticAnimation animation = AnimationManager.getInstance().byKey(play.get(k));
            if (animation == null) continue;
            float length = Math.max(.7f, animation.getTotalTime());
            // in a combo the next strike starts before the last one has fully ended
            if (animation instanceof AttackAnimation attack && attack.phases.length > 0) length = Math.min(length, Math.max(.25f, attack.phases[attack.phases.length - 1].recovery + (k < play.size() - 1 ? 0 : .35f)));
            float[] from = root(animation.getRawPose(0)), to = root(animation.getRawPose(Math.min(length, animation.getTotalTime())));
            clips.add(new Clip(animation, length, x - from[0], z - from[1]));
            x += to[0] - from[0];
            z += to[1] - from[1];
            whole += length;
        }
        whole += REST;
    }

    boolean empty() {
        return clips.isEmpty();
    }

    /** Which page the held weapon is on, or nothing. */
    static String inHand() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player.getMainHandItem().isEmpty()) return "";
        String category = EpicFightCapabilities.getItemStackCapability(player.getMainHandItem()).getWeaponCategory().toString().toLowerCase(Locale.ROOT);
        return switch (category) {
            case "sword", "longsword", "greatsword", "tachi", "spear", "axe", "dagger", "uchigatana", "trident", "ranged" -> category;
            case "fist" -> player.getMainHandItem().getItem().getClass().getSimpleName().contains("Glove") ? "fists" : "";
            case "pickaxe", "shovel", "hoe" -> "tools";
            default -> "";
        };
    }

    private float[] root(Pose pose) {
        OpenMatrix4f at = armature.getPoseAsTransformMatrix(pose, false)[armature.rootJoint.getId()];
        return new float[]{at.m30, at.m32};
    }

    /** @param x the left edge of the picture in interface units, and so on; @param turn how far the character is turned, in degrees */
    void draw(GuiGraphics g, float x, float y, float w, float h, float turn, boolean still) {
        LocalPlayer player = Minecraft.getInstance().player;
        Window window = Minecraft.getInstance().getWindow();
        LocalPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, LocalPlayerPatch.class);
        if (patch == null || window.getWidth() == 0 || window.getHeight() == 0) return;
        g.flush();
        float t = still ? clips.get(0).length * .45f : (Motion.now() - born) / 1000f % whole;
        int k = 0;
        while (k < clips.size() - 1 && t > clips.get(k).length) t -= clips.get(k++).length;
        Clip clip = clips.get(k);
        Pose pose = clip.animation.getRawPose(Math.min(t, clip.animation.getTotalTime()));
        float[] now = root(pose);
        if (t < BLEND && !still) {
            Clip last = clips.get(Math.floorMod(k - 1, clips.size()));
            pose = Pose.interpolatePose(last.animation.getRawPose(Math.min(last.length, last.animation.getTotalTime())), pose, t / BLEND);
        }
        OpenMatrix4f[] poses = armature.getPoseAsTransformMatrix(pose, false);
        OpenMatrix4f at = poses[armature.rootJoint.getId()];

        float wide = window.getGuiScaledWidth(), tall = window.getGuiScaledHeight();
        Matrix4f projection = new Matrix4f().translation((x + w / 2) / wide * 2 - 1, 1 - (y + h / 2) / tall * 2, 0).scale(w / wide, h / tall, 1)
                .mul(new Matrix4f().setPerspective(30 * RAD, w / h, .5f, 40));
        PoseStack stack = new PoseStack();
        stack.translate(0, -.98, -4.5);
        stack.mulPose(Axis.XP.rotationDegrees(12));
        stack.mulPose(Axis.YP.rotationDegrees(turn + 180));

        PoseStack view = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        view.pushPose();
        try {
            view.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            floor(stack.last().pose(), clip.x + now[0], clip.z + now[1]);
            stack.translate(-at.m30, 0, -at.m32); // the camera walks along
            body(stack, player, poses);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            Lighting.setupForEntityInInventory();
            MultiBufferSource.BufferSource out = Minecraft.getInstance().renderBuffers().bufferSource();
            if (!main.isEmpty()) hold(main, patch, InteractionHand.MAIN_HAND, poses, out, stack);
            if (!off.isEmpty()) hold(off, patch, InteractionHand.OFF_HAND, poses, out, stack);
            out.endBatch();
        } finally {
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            Lighting.setupFor3DItems();
            RenderSystem.enableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }

    private void hold(ItemStack stack, LocalPlayerPatch patch, InteractionHand hand, OpenMatrix4f[] poses, MultiBufferSource out, PoseStack at) {
        ClientEngine.getInstance().renderEngine.getItemRenderer(stack).renderItemInHand(stack, patch, hand, armature, poses, out, at, LightTexture.FULL_BRIGHT, 1);
    }

    /** The skin, lit from the upper left. */
    private void body(PoseStack stack, LocalPlayer player, OpenMatrix4f[] poses) {
        AnimatedMesh mesh = "slim".equals(player.getModelName()) ? Meshes.ALEX : Meshes.BIPED;
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, player.getSkinTextureLocation());
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_TEX);
        mesh.drawToBuffer(stack, out, (to, px, py, pz, nx, ny, nz, light, r, green, b, a, u, v, overlay) -> {
            float size = (float) Math.sqrt(nx * nx + ny * ny + nz * nz), lit = .62f + .38f * Math.max(0, (-.45f * nx + .75f * ny + .5f * nz) / Math.max(.001f, size));
            to.vertex(px, py, pz).color(lit, lit * .97f, lit * .92f, 1).uv(u, v).endVertex();
        }, LightTexture.FULL_BRIGHT, 1, 1, 1, 1, OverlayTexture.NO_OVERLAY, armature, poses);
        BufferUploader.drawWithShader(out.end());
    }

    /** Planks that slide by under the character and fade into the dark. */
    private static void floor(Matrix4f at, float x, float z) {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, FLOOR);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        int middleX = (int) Math.floor(x), middleZ = (int) Math.floor(z);
        for (int i = middleX - 6; i <= middleX + 6; i++) for (int j = middleZ - 6; j <= middleZ + 6; j++) {
            float[][] corners = {{i, j, 0, 0}, {i, j + 1, 0, 1}, {i + 1, j + 1, 1, 1}, {i + 1, j, 1, 0}};
            if (Math.hypot(i + .5 - x, j + .5 - z) > 5) continue;
            for (float[] c : corners) {
                float far = (float) Math.hypot(c[0] - x, c[1] - z), lit = Math.max(.12f, .62f - far * .13f);
                out.vertex(at, c[0] - x, 0, c[1] - z).color(lit, lit * .92f, lit * .82f, 1).uv(c[2], c[3]).endVertex();
            }
        }
        BufferUploader.drawWithShader(out.end());
    }
}
