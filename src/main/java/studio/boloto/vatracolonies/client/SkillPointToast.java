package studio.boloto.vatracolonies.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.puffish.skillsmod.client.config.ClientIconConfig;
import net.puffish.skillsmod.client.data.ClientCategoryData;

/** "New skill point" in the corner instead of a line in the chat. Several points in the same tree share one. */
public final class SkillPointToast implements Toast {
    private static final long SHOWN = 5000;

    private final ResourceLocation tree;
    private final Component name;
    private final ClientIconConfig icon;
    private final ClientCategoryData category;
    private boolean changed = true;
    private long since;

    private SkillPointToast(ClientCategoryData category) {
        this.category = category;
        tree = category.getConfig().id();
        name = category.getConfig().title();
        icon = category.getConfig().icon();
    }

    public static void show(ClientCategoryData category) {
        ToastComponent toasts = Minecraft.getInstance().getToasts();
        SkillPointToast shown = toasts.getToast(SkillPointToast.class, category.getConfig().id());
        if (shown == null) {
            toasts.addToast(new SkillPointToast(category));
        } else {
            shown.changed = true;
        }
    }

    @Override
    public Object getToken() {
        return tree;
    }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
        if (changed) {
            since = time;
            changed = false;
        }
        int w = width(), h = height();
        // a wooden board with a dark edge, a lit top and golden corners
        g.fill(1, 0, w - 1, h, 0xFF1C0400);
        g.fill(0, 1, w, h - 1, 0xFF1C0400);
        g.fill(1, 1, w - 1, h - 1, 0xFF6D4327);
        g.fill(1, 1, w - 1, 2, 0xFFAD8854);
        g.fill(1, h - 2, w - 1, h - 1, 0xFF45230F);
        g.fill(2, 11, w - 2, 12, 0xFF633B21);
        g.fill(2, 21, w - 2, 22, 0xFF633B21);
        for (int x : new int[]{2, w - 4}) {
            for (int y : new int[]{2, h - 4}) {
                g.fill(x, y, x + 2, y + 2, 0xFFE0AC48);
                g.fill(x, y, x + 1, y + 1, 0xFFFFE9A8);
            }
        }
        g.fill(6, 6, 26, 26, 0xFF280902);
        g.fill(7, 7, 25, 25, 0xFF45230F);
        drawIcon(g, 8, 8);

        var font = toasts.getMinecraft().font;
        int points = category.getPointsLeft(); // all that wait to be spent: one message can bring several
        Component title = points <= 1 ? Component.translatable("vatracolonies.skill_point") : Component.translatable("vatracolonies.skill_points", points);
        Component text = Component.translatable("vatracolonies.skill_point.where", name, Component.keybind("key.puffish_skills.open"));
        g.drawString(font, title, 32, 7, 0xFFF0C25A);
        g.drawString(font, font.plainSubstrByWidth(text.getString(), w - 38), 32, 18, 0xFFFFDCC1);
        return time - since < SHOWN * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
    }

    private void drawIcon(GuiGraphics g, int x, int y) {
        if (icon instanceof ClientIconConfig.ItemIconConfig itemIcon) {
            g.renderFakeItem(itemIcon.item(), x, y);
        } else if (icon instanceof ClientIconConfig.EffectIconConfig effect) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(effect.effect());
            g.blit(x, y, 0, 16, 16, sprite);
        } else if (icon instanceof ClientIconConfig.TextureIconConfig texture) {
            g.blit(texture.texture(), x, y, 0, 0, 16, 16, 16, 16);
        }
    }
}
