package studio.boloto.vatracolonies.hud;

import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import com.jusipat.astikorcartsredux.entity.HandCartEntity;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/** "O  Hitch the cart" under the crosshair, for a rider next to a cart. Only loaded when the cart mod is there. */
final class CartHint {
    private static final double REACH = 2; // the cart mod's own
    /** From here on a rider is told to come closer. */
    private static final double SEEN = 6;
    private static final int LOOK_EVERY = 5, UNHITCH_FOR = 100;

    private static int lookedAt, hitchedAt;
    private static Component text;
    private static boolean pulled, far;
    private static float shown;

    private CartHint() {}

    static void draw(GuiGraphics g, LocalPlayer player, int width, int height, float passed) {
        if (player.tickCount < lookedAt || player.tickCount - lookedAt >= LOOK_EVERY) {
            lookedAt = player.tickCount;
            look(player);
        }
        KeyMapping key = key();
        boolean show = text != null && key != null && !key.isUnbound() && Minecraft.getInstance().screen == null;
        shown = Mth.clamp(shown + (show ? passed : -passed) * 6, 0, 1);
        if (text == null || key == null || shown < .05F) return;
        Font font = Minecraft.getInstance().font;
        String name = key.getTranslatedKeyMessage().getString();
        int button = studio.boloto.vatracolonies.deck.DeckGlyphs.draw(g, key, 0, 0, true), cap = far ? -5 : button > 0 ? button : Math.max(13, font.width(name) + 8), all = cap + 5 + font.width(text), x = (width - all) / 2, y = height / 2 + 26;
        int a = Math.round(shown * 255) << 24;
        g.fill(x - 5, y - 4, x + all + 6, y + 13, Math.round(shown * 150) << 24 | 0x120805);
        if (!far && button > 0) studio.boloto.vatracolonies.deck.DeckGlyphs.draw(g, key, x, y - 2, false);
        else if (!far) {
            g.fill(x, y - 2, x + cap, y + 11, a | 0x1C0400);
            g.fill(x + 1, y - 1, x + cap - 1, y + 9, a | 0xF0CAB0);
            g.fill(x + 1, y + 8, x + cap - 1, y + 10, a | 0xCFA186);
            g.drawString(font, name, x + (cap - font.width(name) + 1) / 2, y, a | 0x351406, false);
        }
        g.drawString(font, text, x + cap + 5, y, a | 0xFFE2D8, false);
    }

    private static void look(LocalPlayer player) {
        Entity puller = player.getVehicle() == null ? player : player.getVehicle();
        boolean riding = puller instanceof AbstractHorse, now = false;
        AbstractDrawnEntity near = null, further = null;
        if (riding || puller == player) {
            for (AbstractDrawnEntity cart : player.level().getEntitiesOfClass(AbstractDrawnEntity.class, puller.getBoundingBox().inflate(SEEN))) {
                if (cart.getPulling() == puller) now = true;
                else if (cart.getPulling() == null && (riding ? !(cart instanceof HandCartEntity) : cart instanceof HandCartEntity)) {
                    if (cart.getBoundingBox().intersects(puller.getBoundingBox().inflate(REACH))) near = cart;
                    else if (riding) further = cart;
                }
            }
        }
        if (now && !pulled) hitchedAt = player.tickCount;
        pulled = now;
        if (now) text = player.tickCount - hitchedAt < UNHITCH_FOR && player.tickCount >= hitchedAt ? say("unhitch") : null;
        else if (near != null) text = say(riding ? "hitch" : "pull");
        else text = further == null ? null : say("closer");
        if (text != null) far = !now && near == null; // a hint that fades out keeps its look
    }

    private static Component say(String what) {
        return Component.translatable("vatracolonies.hud.cart." + what);
    }

    private static KeyMapping key() {
        for (KeyMapping each : Minecraft.getInstance().options.keyMappings) if (each.getName().equals("key.astikorcartsredux.action")) return each;
        return null;
    }
}
