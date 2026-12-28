package studio.boloto.vatracolonies.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.client.extensions.common.IClientMobEffectExtensions;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Potion effects in a column under the minimap, good ones first. */
final class Effects {
    private static final int SIZE = 20, STEP = 22, RIGHT = 8, NEXT_COLUMN = 54;

    private Effects() {}

    static void draw(ForgeGui gui, GuiGraphics g, LocalPlayer player, int width, int height, double now) {
        List<MobEffectInstance> all = player.getActiveEffects().stream()
                .filter(e -> e.showIcon() && IClientMobEffectExtensions.of(e).isVisibleInGui(e))
                .sorted(Comparator.comparing(Effects::bad).thenComparing(e -> String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(e.getEffect())))).toList();
        if (all.isEmpty()) return;
        int top = Math.min(HudConfig.effectsTop(), Math.max(0, height - 30 - STEP)), rows = Math.max(1, (height - 30 - top) / STEP);
        g.drawManaged(() -> {
            for (int i = 0; i < all.size(); i++) {
                MobEffectInstance e = all.get(i);
                Paint p = new Paint(g).at(x(width, i, rows), top + i % rows * STEP);
                tile(p, bad(e));
                if (e.isInfiniteDuration()) continue;
                int seconds = Mth.ceil(e.getDuration() / 20F);
                String time = seconds >= 3600 ? seconds / 3600 + "h" : seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
                p.text(time, -4 - Paint.width(time), 6, Paint.TEXT, seconds < 10 && !HudConfig.calm() && now % .5 > .25 ? .35F : 1);
            }
        });
        RenderSystem.enableBlend();
        for (int i = 0; i < all.size(); i++) {
            MobEffectInstance e = all.get(i);
            int x = x(width, i, rows) + 1, y = top + i % rows * STEP + 1;
            // other mods may draw their own icon. They expect the corner of vanilla's 24x24 box, three pixels further out
            if (IClientMobEffectExtensions.of(e).renderGuiIcon(e, gui, g, x - 3, y - 3, 0, 1)) continue;
            g.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(e.getEffect()));
        }
    }

    private static int x(int width, int i, int rows) {
        return width - RIGHT - SIZE - i / rows * NEXT_COLUMN;
    }

    private static boolean bad(MobEffectInstance e) {
        return e.getEffect().getCategory() == MobEffectCategory.HARMFUL;
    }

    private static void tile(Paint p, boolean bad) {
        int[] z = Paint.Z;
        p.rect(0, 0, SIZE, SIZE, z[0]);
        p.rect(1, 1, 18, 18, z[3]);
        p.rect(1, 1, 18, 1, z[5]);
        p.rect(1, 18, 18, 1, z[2]);
        p.rect(1, 1, 1, 18, z[5]);
        p.rect(18, 1, 1, 18, z[2]);
        p.rect(2, 2, 16, 16, bad ? 0x2A1012 : 0x1C110C);
        if (!bad) p.rect(2, 2, 16, 1, 0x080403);
    }
}
