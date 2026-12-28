package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.PlayerModelPart;
import studio.boloto.vatracolonies.VatraColonies;

/** Top left: the portrait in its frame with a fire on top, and everything about the player as one piece attached to its right side. */
final class PlayerPanel {
    /** Which frame to draw: textures/gui/hud/frame_NAME.png, 64x84, flat on the right, with a 40x40 window at 18, 22. */
    static String frame = "common";

    private static final int X = 4, Y = 2;
    /** Rows of the piece. Below the health bar every line stops at 132, less one pixel per row. */
    private static final int HEIGHT = 57, NORMAL = 132, GROOVE = 16;
    private static final int[][] SHAKE = {{-2, 1}, {2, -1}, {-1, 0}, {0, 0}};
    private static final String[] FEELS = {"icy", "cold", "fine", "warm", "hot"};
    private static final int[][] FACES = {{0xA9D6EE, 0x6FA6D0, 0x3E6A98}, {0xC6D8DC, 0x92AEBC, 0x5E7C90}, {0xD9AE82, 0xB9875C, 0x7E5736}, {0xEDA873, 0xCC7444, 0x8A4426}, {0xF08A5A, 0xCC4530, 0x7E1C1E}};
    private static final String[] FIRE = {".....e.....", ".....E.....", "....eEe....", "....EFE....", "...eEFE....", "...EFGFe.e.", ".e.EFGGE.E.", ".EeFGHGFeE.",
            ".EEFGHGFEE.", "eEFGHHHGFEe", "EFFGHWHGFFE", "EFGHWWWHGFE", "eFGHWWWHGFe", ".eFGHWHGFe.", "..eEFGFEe.."};

    private PlayerPanel() {}

    static void draw(GuiGraphics g, LocalPlayer player, Vitals v, double now) {
        int x = X, y = Y;
        if (now - v.hitAt < .24 && !HudConfig.calm()) {
            int[] by = SHAKE[Mth.clamp((int) ((now - v.hitAt) / .06), 0, 3)];
            x += by[0];
            y += by[1];
        }
        RenderSystem.enableBlend();
        PlayerFaceRenderer.draw(g, player.getSkinTextureLocation(), x + 18, y + 22, 40, player.isModelPartShown(PlayerModelPart.HAT), false);
        float hurt = v.hurt(now, .35);
        if (hurt > 0) g.fill(x + 18, y + 22, x + 58, y + 62, (int) (128 * hurt) << 24 | 0xC01810);
        RenderSystem.enableBlend();
        g.blit(new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/hud/frame_" + frame + ".png"), x, y, 0, 0, 64, 84, 64, 84);
        int px = x + 64, py = y + 14, fx = x + 33, fy = y + 2;
        g.drawManaged(() -> {
            Paint p = new Paint(g);
            fire(p.at(fx, fy), HudConfig.calm() ? 3 : (int) (now * 7));
            bars(p.at(px, py), player, v, now);
        });
    }

    /** The health bar gets longer with more health, up to a limit. */
    private static int length(float max) {
        return Mth.clamp(Math.round(NORMAL + (max - 20) * 2.2F), NORMAL, 196);
    }

    private static void bars(Paint p, LocalPlayer player, Vitals v, double now) {
        int goldWidth = Math.round(Math.min(44, v.gold * 3)), top = length(v.max) + goldWidth;
        IntUnaryOperator edge = y -> (y <= 16 ? top : NORMAL) - y, end = y -> edge.applyAsInt(y) - 4;
        int[] z = Paint.Z;
        for (int y = 0; y < HEIGHT; y++) {
            int e = edge.applyAsInt(y);
            p.row(y, -1, e, z[0]);
            if (y == 0 || y == HEIGHT - 1) continue;
            p.row(y, -1, 0, y < 3 ? z[5] : z[4]);
            p.row(y, 0, e - 3, y == 1 ? z[5] : y == 55 ? z[2] : z[3]);
            p.row(y, e - 3, e - 2, z[4]);
            p.row(y, e - 2, e - 1, z[2]);
        }
        if (top > NORMAL) {
            p.row(16, NORMAL - 17, top - 17, z[2]);
            p.row(17, NORMAL - 18, top - 18, z[0]);
        }
        for (int y = 15; y <= 42; y += 9) {
            p.row(y, 0, edge.applyAsInt(y) - 3, z[5]);
            p.row(y + 1, 0, edge.applyAsInt(y + 1) - 3, z[2]);
        }

        boolean calm = HudConfig.calm();
        int width = end.applyAsInt(3) - GROOVE, room = width - goldWidth;
        float full = room * Mth.clamp(v.health / v.max, 0, 1);
        int[] red = player.hasEffect(MobEffects.POISON) ? Paint.POISON : player.hasEffect(MobEffects.WITHER) ? Paint.WITHER : Paint.HEALTH;
        p.groove(GROOVE, 3, 12, end);
        p.fill(GROOVE, 3, 12, end, 0, room * Mth.clamp(v.trail / v.max, 0, 1), 0xF1DDBE);
        p.fill(GROOVE, 3, 12, end, 0, full, red);
        if (goldWidth > 0) p.fill(GROOVE, 3, 12, end, room, width + 12, Paint.GOLD);
        if (!calm) p.sheen(GROOVE, 3, 12, end, full, (int) (now * 46 % 330) - 30);
        bar(p, v, Vitals.Bar.STAMINA, 17, end, v.stamina, v.tired ? Paint.TIRED : Paint.STAMINA, now);
        bar(p, v, Vitals.Bar.MANA, 26, end, v.mana, Paint.MANA, now);
        bar(p, v, Vitals.Bar.FOOD, 35, end, v.food / 20, Paint.FOOD, now);
        p.glow(GROOVE, 3, 12, end, 0xFFF0D2, .45F * v.glow(Vitals.Bar.HEALTH, now));
        if (v.low()) p.glow(GROOVE, 3, 12, end, 0xFF5A3C, calm ? .1F : (float) Math.max(0, Math.sin(now * 7)) * .22F);

        well(p, HudIcons.HEART, 3, 12, 4, 5);
        well(p, HudIcons.BOLT, 17, 7, 5, 17);
        well(p, HudIcons.GEM, 26, 7, 5, 26);
        well(p, HudIcons.MEAT, 35, 7, 5, 35);

        for (int y = 44; y < 54; y++) p.row(y, 1, end.applyAsInt(y) + 1, y == 44 ? 0x080403 : 0x1C110C);
        p.icon(HudIcons.SHIELD, 4, 45);
        p.text(Integer.toString(player.getArmorValue()), 16, 45, Paint.TEXT, 1);
        if (ColdBody.known()) {
            p.rect(33, 44, 1, 10, z[4]);
            p.rect(34, 44, 1, 10, z[1]);
            int feeling = ColdBody.feeling();
            face(p, 37, 45, feeling, now, calm);
            String degrees = ColdBody.degrees();
            p.text(degrees != null ? degrees : Component.translatable("vatracolonies.hud.body." + FEELS[feeling]).getString(), 49, 45, Paint.TEXT, 1);
        }

        String health = v.shownHealth() + (v.shownGold() > 0 ? "+" + v.shownGold() : "") + " / " + v.shownMax();
        p.text(health, GROOVE + (width - 6 - goldWidth - Paint.width(health)) / 2, 5, Paint.TEXT, 1);
    }

    private static void bar(Paint p, Vitals v, Vitals.Bar which, int y, IntUnaryOperator end, float full, int[] colours, double now) {
        int by = Math.max(0, v.shake(which, now)), width = end.applyAsInt(y) - GROOVE;
        p.groove(GROOVE, y, 7, end);
        p.fill(GROOVE + by, y, 7, end, 0, full * width, colours);
        p.glow(GROOVE, y, 7, end, 0xFFF0D2, .45F * v.glow(which, now));
    }

    /** The sunken box an icon sits in, left of its bar. */
    private static void well(Paint p, HudIcons.Icon icon, int y, int height, int iconX, int iconY) {
        p.rect(1, y, 13, height, 0x120A07);
        p.rect(1, y, 13, 1, 0x080403);
        p.rect(14, y, 1, height, Paint.Z[4]);
        p.rect(15, y, 1, height, Paint.Z[1]);
        p.icon(icon, iconX, iconY);
    }

    /** How the body feels, as a small face: shivering, cold, fine, sweating, burning. */
    private static void face(Paint p, int x0, int y, int feeling, double now, boolean calm) {
        int[] c = FACES[feeling];
        boolean bad = feeling == 0 || feeling == 4;
        int x = x0 + (bad && !calm ? (int) Math.round(Math.sin(now * 24) * .5) : 0);
        p.rect(x + 1, y, 7, 9, c[1]);
        p.rect(x, y + 1, 9, 7, c[1]);
        p.rect(x + 1, y + 1, 6, 1, c[0]);
        p.rect(x + 1, y + 1, 1, 5, c[0]);
        p.rect(x + 1, y + 8, 7, 1, c[2]);
        p.rect(x + 8, y + 2, 1, 6, c[2]);
        int ink = Paint.Z[0];
        p.rect(x + (bad ? 1 : 2), y + 3, bad ? 3 : 1, bad ? 1 : 2, ink);
        p.rect(x + (bad ? 5 : 6), y + 3, bad ? 3 : 1, bad ? 1 : 2, ink);
        if (feeling == 2) p.rect(x + 3, y + 6, 3, 1, ink);
        else if (feeling < 2) for (int i = 0; i < 5; i++) p.rect(x + 2 + i, y + 6 + i % 2, 1, 1, ink);
        else {
            p.rect(x + 3, y + 6, 3, feeling == 4 ? 2 : 1, ink);
            p.rect(x0 + 8, y + 1 + (calm ? 1 : (int) (now * 4 % 5)), 1, 2, 0xC6ECF6);
        }
    }

    private static void fire(Paint p, int f) {
        for (int j = 0; j < FIRE.length; j++) {
            if (j < 2 && Math.floorMod(f * 7 + j * 3, 5) < 2) continue; // the tip comes and goes
            int by = j < 9 ? (int) Math.round(Math.sin(f * 1.9 + j * .55) * 1.15 * (14 - j) / 14) : 0;
            for (int i = 0; i < 11; i++) {
                char c = FIRE[j].charAt(i);
                if (c == '.') continue;
                if (c != 'W' && Math.floorMod(f * 13 + i * 7 + j * 5, 23) == 0) c = 'E';
                p.rect(i + by, j + 1, 1, 1, switch (c) {
                    case 'e' -> 0x5C1710;
                    case 'E' -> 0xA3341C;
                    case 'F' -> 0xD4662C;
                    case 'G' -> 0xEE9E48;
                    case 'H' -> 0xFFD488;
                    default -> 0xFFF3D4;
                });
            }
        }
    }
}
