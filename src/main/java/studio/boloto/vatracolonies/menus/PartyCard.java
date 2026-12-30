package studio.boloto.vatracolonies.menus;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.party.ClientParty;

/** An invitation to a party, at the top of the screen while playing. */
public final class PartyCard {
    private static final int WIDE = 228, TALL = 80;
    @Nullable
    private static ClientParty.Card last;

    private PartyCard() {}

    public static void draw(GuiGraphics g, int width) {
        ClientParty.Card card = ClientParty.card();
        if (card == null || Minecraft.getInstance().screen != null) return;
        long now = Util.getMillis();
        if (card != last) {
            last = card;
            Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1));
        }
        float in = Motion.still() ? 1 : Math.min(1, (now - card.since()) / 350F), over = 1 - in;
        Font font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate((width - WIDE) / 2, 6 - Math.round((TALL + 10) * over * over * over), 200);
        Art.panel(g, Book.LEATHER, 0, 0, WIDE, TALL);
        Art.panel(g, Art.PAPER, 10, 8, WIDE - 20, TALL - 16);
        g.flush();
        PartyBook.face(g, card.call().from(), 24, 20, 32);
        String name = Art.shorten(card.call().name(), 60);
        Art.text(g, name, 68, 17, Book.RED, 0);
        Art.text(g, Art.shorten(PartyBook.say("card").getString(), WIDE - 88 - font.width(name)), 73 + font.width(name), 17, Book.INK, 0);
        String others = String.join(", ", card.call().others());
        Art.text(g, Art.shorten((others.isEmpty() ? PartyBook.say("card.new") : PartyBook.say("card.with", others)).getString(), WIDE - 88), 68, 29, Book.SOFT, 0);
        int x = key(g, font, "Y", PartyBook.say("card.join"), 68);
        key(g, font, "N", PartyBook.say("card.no"), x + 14);
        int long_ = WIDE - 56;
        g.fill(27, 60, 29 + long_, 67, Art.DARK);
        g.fill(28, 61, 28 + Math.round(long_ * Math.max(0, (card.until() - now) / (float) (card.until() - card.since()))), 66, 0xFFC98F3C);
        g.pose().popPose();
    }

    private static int key(GuiGraphics g, Font font, String key, Component what, int x) {
        g.fill(x - 1, 41, x + 14, 55, Art.DARK);
        g.fill(x, 42, x + 13, 52, 0xFF45230F);
        Art.text(g, key, x + (14 - font.width(key)) / 2, 43, Art.PALE_GOLD, 0);
        Art.text(g, what.getString(), x + 18, 44, Book.INK, 0);
        return x + 18 + font.width(what);
    }
}
