package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeMod;
import studio.boloto.vatracolonies.VatraColonies;

/** Bottom middle: items, experience or the horse's jump, and air under water. */
final class Hotbar {
    private static final ResourceLocation BAR = texture("hotbar"), SELECTED = texture("sel"), SLOT = texture("slot");
    private static final ResourceLocation VANILLA_ICONS = new ResourceLocation("textures/gui/icons.png");
    private static final int[] XP = {0xFFE2A0, 0xC98F3C, 0x8A5A22}, JUMP = {0xB4D6F2, 0x4C82C4, 0x2C4F86}, JUMP_WAITS = {0xA4A290, 0x66644F, 0x403E30};

    /** Fades the air bar in and out. */
    private static float air;

    private Hotbar() {}

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/hud/" + name + ".png");
    }

    static void items(GuiGraphics g, LocalPlayer player, Vitals v, float partial, int width, int height) {
        Minecraft game = Minecraft.getInstance();
        int x = width / 2 - 91, y = height - 25;
        boolean rightHanded = player.getMainArm() == HumanoidArm.RIGHT;
        ItemStack off = player.getOffhandItem();
        HudLook look = HudLook.now();
        int away = look.plain() ? 0 : 32; // room for the ornaments on both ends
        int offX = rightHanded ? x - 28 - away : x + 182 + 6 + away;
        RenderSystem.enableBlend();
        g.blit(BAR, x, y, 0, 0, 182, 22, 182, 22);
        if (!off.isEmpty()) {
            Paint p = new Paint(g).at(offX, y);
            p.rect(0, 0, 22, 22, 0x1C0400);
            p.rect(1, 1, 20, 20, Paint.Z[3]);
            RenderSystem.enableBlend();
            g.blit(SLOT, offX + 2, y + 2, 0, 0, 18, 18, 18, 18);
        }
        if (!look.plain()) g.blit(look.picture("bar"), x - 34, y - 10, 0, 0, 250, 40, 250, 40);
        g.blit(SELECTED, x - 1 + Math.round(v.selected * 20), y - 1, 0, 0, 24, 24, 24, 24);
        for (int i = 0; i < 9; i++) item(g, player, player.getInventory().items.get(i), x + 3 + i * 20, y + 3, partial, i + 1);
        if (!off.isEmpty()) item(g, player, off, offX + 3, y + 3, partial, 10);

        if (game.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            float ready = player.getAttackStrengthScale(0);
            if (ready < 1) {
                int ix = rightHanded ? x + 182 + 6 + away : x - 22 - away, iy = height - 20, part = (int) (ready * 19);
                RenderSystem.enableBlend();
                g.blit(VANILLA_ICONS, ix, iy, 0, 94, 18, 18);
                g.blit(VANILLA_ICONS, ix, iy + 18 - part, 18, 112 - part, 18, part);
            }
        }
    }

    /** An item, squashed for a moment after it was picked up, with its count and wear. */
    private static void item(GuiGraphics g, LocalPlayer player, ItemStack stack, int x, int y, float partial, int seed) {
        if (stack.isEmpty()) return;
        float pop = stack.getPopTime() - partial;
        if (pop > 0) {
            float by = 1 + pop / 5;
            g.pose().pushPose();
            g.pose().translate(x + 8, y + 12, 0);
            g.pose().scale(1 / by, (by + 1) / 2, 1);
            g.pose().translate(-(x + 8), -(y + 12), 0);
        }
        g.renderItem(player, stack, x, y, seed);
        if (pop > 0) g.pose().popPose();
        g.renderItemDecorations(Minecraft.getInstance().font, stack, x, y);
    }

    /** Experience, or how high the horse will jump. */
    static void progress(GuiGraphics g, LocalPlayer player, int width, int height) {
        boolean jump = player.jumpableVehicle() != null, experience = Minecraft.getInstance().gameMode.hasExperience();
        if (!jump && !experience) return;
        float full = jump ? player.getJumpRidingScale() : player.experienceProgress;
        int[] colours = !jump ? XP : player.jumpableVehicle().getJumpCooldown() > 0 ? JUMP_WAITS : JUMP;
        if (colours == JUMP_WAITS) full = 1;
        int filled = Math.round(Math.min(1, full) * 180);
        g.drawManaged(() -> {
            Paint p = new Paint(g).at(width / 2 - 91, height - 33);
            p.rect(0, 0, 182, 5, 0x46311B);
            p.rect(1, 1, 180, 3, 0x120805);
            for (int i = 0; i < 3; i++) p.rect(1, 1 + i, filled, 1, colours[i]);
            if (experience && player.experienceLevel > 0) {
                String level = Integer.toString(player.experienceLevel);
                p.text(level, 91 - Paint.width(level) / 2, -8, Paint.TITLE, 1);
            }
        });
    }

    /** @return whether it shows, so that text above the hotbar can move up */
    static boolean air(GuiGraphics g, LocalPlayer player, Vitals v, int width, int height, float passed) {
        boolean needed = player.isEyeInFluidType(ForgeMod.WATER_TYPE.get()) || player.getAirSupply() < player.getMaxAirSupply();
        air = Math.max(0, Math.min(1, air + (needed ? passed : -passed) * 4));
        if (air <= 0) return false;
        g.drawManaged(() -> {
            g.setColor(1, 1, 1, air);
            Paint p = new Paint(g).at(width / 2 - 57, height - 57 + (HudConfig.calm() ? 0 : Math.round(6 * (1 - air))));
            IntUnaryOperator end = y -> 110 - y;
            int[] z = Paint.Z;
            for (int y = 0; y < 13; y++) {
                p.row(y, 12 - y, 114 - y, z[0]);
                if (y > 0 && y < 12) p.row(y, 13 - y, 113 - y, y == 1 ? z[5] : y == 11 ? z[2] : z[3]);
            }
            p.groove(26, 3, 7, end);
            p.fill(26, 3, 7, end, 0, v.air * (end.applyAsInt(3) - 26), Paint.AIR);
            for (int j = 0; j < 7; j++) p.row(3 + j, 13 - j, 25, 0x1C110C);
            p.icon(HudIcons.BUBBLE, 14, 3);
            g.setColor(1, 1, 1, 1);
        });
        return true;
    }
}
