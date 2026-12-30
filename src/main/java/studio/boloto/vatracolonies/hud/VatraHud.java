package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.PartyCard;

/** Vatra's own HUD. One layer instead of the pieces from Minecraft, Epic Fight, Iron's Spells and Cold Sweat, which it hides. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class VatraHud {
    private static final Set<String> REPLACED = Set.of("minecraft:hotbar", "minecraft:player_health", "minecraft:armor_level", "minecraft:food_level",
            "minecraft:air_level", "minecraft:mount_health", "minecraft:jump_bar", "minecraft:experience_bar", "minecraft:potion_icons",
            "irons_spellbooks:mana_overlay", "cold_sweat:world_temp", "cold_sweat:body_temp", "cold_sweat:vague_temp");
    private static final ResourceLocation VIGNETTE = new ResourceLocation("textures/misc/vignette.png");
    private static final Vitals VITALS = new Vitals();
    private static final boolean CARTS = ModList.get().isLoaded("astikorcartsredux");
    private static double last;

    private VatraHud() {}

    /** Whether this HUD takes over now. Spectators keep Minecraft's own menu in place of the hotbar. */
    public static boolean on() {
        LocalPlayer player = Minecraft.getInstance().player;
        return HudConfig.on() && player != null && !player.isSpectator();
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (REPLACED.contains(event.getOverlay().id().toString()) && on()) event.setCanceled(true);
    }

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void onRegister(RegisterGuiOverlaysEvent event) {
            // where the hotbar was, so that chat, the player list and titles still cover it
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "hud", VatraHud::draw);
        }
    }

    private static void draw(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (!on() || game.options.hideGui || game.gameMode == null || game.getCameraEntity() != player) return;
        double now = Util.getMillis() / 1000.0;
        float passed = (float) Math.min(.1, now - last);
        last = now;
        gui.setupOverlayRenderState(true, false);
        VITALS.update(player, now, passed);
        boolean survival = gui.shouldDrawSurvivalElements(), debug = game.options.renderDebug;
        if (survival && !HudConfig.calm()) redEdge(g, VITALS.hurt(now, .45), width, height);
        Hotbar.items(g, player, VITALS, partial, width, height);
        Hotbar.progress(g, player, width, height);
        if (survival && Hotbar.air(g, player, VITALS, width, height, passed)) gui.leftHeight = Math.max(gui.leftHeight, 70);
        if (CARTS) CartHint.draw(g, player, width, height, passed);
        if (!debug) { // the F3 text needs both corners
            if (survival) {
                float size = HudConfig.panelScale();
                g.pose().pushPose();
                g.pose().scale(size, size, 1);
                PlayerPanel.draw(g, player, VITALS, now);
                SmallPanels.draw(g, SmallPanels.all(player), now);
                g.pose().popPose();
            }
            Effects.draw(gui, g, player, width, height, now);
        }
        PartyCard.draw(g, width);
        g.setColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    /** Darkens green and blue towards the edges of the screen, which leaves them red. */
    private static void redEdge(GuiGraphics g, float strength, int width, int height) {
        if (strength <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        g.setColor(.1F * strength, .7F * strength, .7F * strength, 1);
        g.blit(VIGNETTE, 0, 0, 0, 0, 0, width, height, width, height);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
    }
}
