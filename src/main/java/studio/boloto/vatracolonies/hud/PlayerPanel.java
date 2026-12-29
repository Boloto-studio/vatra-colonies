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
    private static final ResourceLocation FRAME = new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/hud/frame_common.png");
    /** Rows of the piece. Below the health bar every line stops at 132, less one pixel per row. */
    private static final int HEIGHT = 57, NORMAL = 132, GROOVE = 16;
    private static final int[][] SHAKE = {{-2, 1}, {2, -1}, {-1, 0}, {0, 0}};
    private static final String[] AIR = {"icy", "cold", "cold", "fine", "fine", "fine", "warm", "warm", "hot"};
    private static final int[] PLAIN = {0xC9B8A0, 0x93816C, 0x5C4C3E}, CHILLED = {0xCFF3FF, 0x62B4EE, 0x2C62B0}, HEATED = {0xFFE09A, 0xF2873A, 0xA83A1C};
    /** Lengths of the icicles and flames, one digit per pixel. */
    private static final String ICE = "0214123152131241213214121312", FLAME = "2314253124213523142352134231";
    private static final String[] FIRE = {".....e.....", ".....E.....", "....eEe....", "....EFE....", "...eEFE....", "...EFGFe.e.", ".e.EFGGE.E.", ".EeFGHGFeE.",
            ".EEFGHGFEE.", "eEFGHHHGFEe", "EFFGHWHGFFE", "EFGHWWWHGFE", "eFGHWWWHGFe", ".eFGHWHGFe.", "..eEFGFEe.."};

    private static final int[] DIGITS = {0b111101101101111, 0b010110010010111, 0b111001111100111, 0b111001011001111, 0b101101111001001, 0b111100111001111, 0b111100111101111,
            0b111001001010010, 0b111101111101111, 0b111101111001111, 0b001001010100100};

    private PlayerPanel() {}

    static void draw(GuiGraphics g, LocalPlayer player, Vitals v, double now) {
        HudLook look = HudLook.now();
        int x = look.x(), y = look.y();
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
        if (look.plain()) g.blit(FRAME, x, y, 0, 0, 64, 84, 64, 84);
        int px = x + 64, py = y + 14, fx = x + 33, fy = y + 2;
        g.drawManaged(() -> {
            Paint p = new Paint(g);
            fire(p.at(fx, fy), HudConfig.calm() ? 3 : (int) (now * 7));
            bars(p.at(px, py), player, v, now);
        });
        if (look.plain()) return;
        RenderSystem.enableBlend();
        g.blit(look.picture("block"), x - 8, y - 8, 0, 0, 212, 100, 212, 100);
        g.blit(look.picture("tip"), x + 64 + top(v) - 20, y + 2, 0, 0, 32, 28, 32, 28);
    }

    /** The health bar gets longer with more health, up to a limit. */
    private static int length(float max) {
        return Mth.clamp(Math.round(NORMAL + (max - 20) * 2.2F), NORMAL, 196);
    }

    private static int gold(Vitals v) {
        return Math.round(Math.min(44, v.gold * 3));
    }

    private static int top(Vitals v) {
        return length(v.max) + gold(v);
    }

    private static void bars(Paint p, LocalPlayer player, Vitals v, double now) {
        int goldWidth = gold(v), top = top(v);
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
            int air = ColdBody.air();
            weather(p, air, end, now, calm);
            face(p, 38, 45, ColdBody.core(), now, calm);
            String degrees = ColdBody.degrees();
            p.text(degrees != null ? degrees : Component.translatable("vatracolonies.hud.body." + AIR[air + 4]).getString(), 50, 45, Paint.TEXT, 1);
        }

        String health = v.shownHealth() + (v.shownGold() > 0 ? "+" + v.shownGold() : "") + " / " + v.shownMax();
        p.text(health, GROOVE + (width - 6 - goldWidth - Paint.width(health)) / 2, 5, Paint.TEXT, 1);
    }

    private static void bar(Paint p, Vitals v, Vitals.Bar which, int y, IntUnaryOperator end, float full, int[] colours, double now) {
        int by = Math.max(0, v.shake(which, now)), width = end.applyAsInt(y) - GROOVE;
        p.groove(GROOVE, y, 7, end);
        p.fill(GROOVE + by, y, 7, end, 0, full * width, colours);
        p.glow(GROOVE, y, 7, end, 0xFFF0D2, .45F * v.glow(which, now));
        int[] numbers = HudConfig.barNumbers() ? v.numbers(which) : null;
        if (numbers != null) {
            String text = numbers[0] + "/" + numbers[1];
            small(p, text, GROOVE + (NORMAL - 24 - GROOVE - text.length() * 4) / 2, y + 1);
        }
    }

    /** Digits of 3 by 5 pixels, which fit inside a thin bar, with a dark edge. */
    private static void small(Paint p, String text, int x, int y) {
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < text.length(); i++) {
                int bits = DIGITS["0123456789/".indexOf(text.charAt(i))];
                for (int k = 0; k < 15; k++) {
                    if ((bits >> 14 - k & 1) == 0) continue;
                    int px = x + i * 4 + k % 3, py = y + k / 3;
                    if (pass == 1) p.rect(px, py, 1, 1, Paint.TEXT);
                    else p.rect(px - 1, py - 1, 3, 3, 0x1A0D08);
                }
            }
        }
    }

    /** The sunken box an icon sits in, left of its bar. */
    private static void well(Paint p, HudIcons.Icon icon, int y, int height, int iconX, int iconY) {
        p.rect(1, y, 13, height, 0x120A07);
        p.rect(1, y, 13, 1, 0x080403);
        p.rect(14, y, 1, height, Paint.Z[4]);
        p.rect(15, y, 1, height, Paint.Z[1]);
        p.icon(icon, iconX, iconY);
    }

    /** The air around, behind the text: ice hanging from the top of the cell, or flames along its bottom. More of it the worse it gets. */
    private static void weather(Paint p, int air, IntUnaryOperator end, double now, boolean calm) {
        int much = Math.abs(air);
        if (much < 2) return;
        for (int i = 0; i < 50; i++) {
            int x = 35 + i;
            if (air < 0) {
                int long_ = Mth.clamp(ICE.charAt(i % 28) - '0' + much - 3, 0, 6);
                for (int k = 0; k < long_ && x < end.applyAsInt(44 + k); k++) p.rect(x, 44 + k, 1, 1, k == long_ - 1 && long_ > 1 ? 0x4F93C4 : k == 0 ? 0xC4E6F6 : 0x8CC4E4);
            } else {
                int tall = Mth.clamp(FLAME.charAt((i + (calm ? 0 : (int) (now * 5)) * (i % 2 == 1 ? 3 : 5)) % 28) - '0' + much - 3, 0, 7);
                for (int k = 0; k < tall && x < end.applyAsInt(53 - k); k++) p.rect(x, 53 - k, 1, 1, k == 0 ? 0xFFD27A : k < tall / 2F ? 0xEE8A35 : k < tall - 1 ? 0xD4552A : 0x8E2418);
            }
        }
    }

    /** The body's core: the face fills from the bottom, blue for cold and orange for heat. Once it is full, and hurts, it flashes. */
    private static void face(Paint p, int x0, int y, double core, double now, boolean calm) {
        double much = Math.abs(core);
        boolean full = much >= 100, flash = full && (calm || Math.sin(now * 9) > 0);
        int x = x0 + (full && !calm ? (int) Math.round(Math.sin(now * 24) * .6) : 0), top = full ? -1 : 9 - (int) Math.round(much / 100 * 9);
        for (int r = 0; r < 9; r++) {
            int[] c = r < top ? PLAIN : core < 0 ? CHILLED : HEATED;
            int a = r == 0 || r == 8 ? 1 : 0, width = 9 - 2 * a;
            p.rect(x + a, y + r, width, 1, r == 0 ? c[0] : r == 8 ? c[2] : flash ? 0xFFFFFF : c[1]);
            if (a == 0) {
                p.rect(x, y + r, 1, 1, c[0]);
                p.rect(x + 8, y + r, 1, 1, c[2]);
            }
            if (r == top && r > 0) p.rect(x + a, y + r, width, 1, c[0]);
        }
        int ink = 0x150B07;
        p.rect(x + (full ? 1 : 2), y + 3, full ? 3 : 1, full ? 1 : 2, ink);
        p.rect(x + (full ? 5 : 6), y + 3, full ? 3 : 1, full ? 1 : 2, ink);
        if (much < 35) p.rect(x + 3, y + 6, 3, 1, ink);
        else if (core < 0) for (int i = 0; i < 5; i++) p.rect(x + 2 + i, y + 6 + i % 2, 1, 1, ink);
        else p.rect(x + 3, y + 6, 3, full ? 2 : 1, ink);
    }

    private static void fire(Paint p, int f) {
        for (int j = 0; j < FIRE.length; j++) {
            if (j < 2 && Math.floorMod(f * 7 + j * 3, 5) < 2) continue; // the tip comes and goes
            int by = j < 9 ? (int) Math.round(Math.sin(f * 1.9 + j * .55) * 1.15 * (14 - j) / 14) : 0;
            for (int i = 0; i < 11; i++) {
                char c = FIRE[j].charAt(i);
                if (c == '.') continue;
                if (c != 'W' && Math.floorMod(f * 13 + i * 7 + j * 5, 23) == 0) c = 'E';
                p.rect(i + by, j + 1, 1, 1, HudLook.now().flame(c));
            }
        }
    }
}
